package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.FollowCard
import com.ayan.keepup.domain.model.FollowNumbers
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.People
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.FollowRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/**
 * Follow links (Tier 2 S1): https://stoic-9a515.web.app/follow/K7P2QM opens Stoic on People with
 * the code (the same App Link domain as invite links); without Stoic the page says how to get it.
 */
object FollowLinks {
    const val PATH_PREFIX = "/follow/"

    fun link(code: String): String = "https://${InviteLinks.HOST}$PATH_PREFIX$code"

    /** The code in a link's path ("/follow/K7P2QM", any case, an ending "/" allowed), or null. */
    fun codeIn(host: String?, path: String?): String? {
        if (!host.equals(InviteLinks.HOST, ignoreCase = true) || path == null || !path.startsWith(PATH_PREFIX)) return null
        val code = path.removePrefix(PATH_PREFIX).trimEnd('/').uppercase(Locale.ROOT)
        return code.takeIf { InviteCodes.isValid(it) }
    }

    fun message(code: String): String =
        "Follow me on Stoic to see how much I focus each week: ${link(code)}"
}

/** A follow link the app was opened with, waiting until People can show it (after sign-in, if needed). */
@Singleton
class PendingFollow @Inject constructor() {
    private val pending = MutableStateFlow<String?>(null)
    val code: StateFlow<String?> = pending.asStateFlow()

    fun offer(code: String) {
        pending.value = code
    }

    /** The waiting code, once: null afterwards. */
    fun take(): String? = pending.getAndUpdate { null }
}

/** People's "See their sessions" (S2): Ranks opens on the Friends chip. */
@Singleton
class PendingFriendsOpen @Inject constructor() {
    private val pending = MutableStateFlow(false)
    val requests: StateFlow<Boolean> = pending.asStateFlow()

    fun offer() {
        pending.value = true
    }

    fun take() {
        pending.value = false
    }
}

/**
 * What followers see, worked out on the user's phone and read on their followers' phones. The
 * numbers are as fresh as the person's last visit to Stoic, so a reader counts a week that has
 * ended as 0 and a streak whose last day is before yesterday as over.
 */
object FollowNumbersRules {
    /** The user's numbers today: this week's time, the daily streak (Profile's) and the total. */
    fun of(today: LocalDate, weekSeconds: Long, streakDays: Int, studiedToday: Boolean, totalSeconds: Long): FollowNumbers {
        val streakEnd = if (studiedToday) today else today.minusDays(1)
        return FollowNumbers(
            weekStart = GroupWeeks.number(GroupWeeks.monday(today)),
            weekSeconds = weekSeconds.coerceIn(0, MAX_WEEK_SECONDS),
            streakDays = streakDays.coerceIn(0, MAX_STREAK_DAYS),
            streakDay = if (streakDays > 0) GroupWeeks.number(streakEnd) else 0,
            totalSeconds = totalSeconds.coerceIn(0, MAX_TOTAL_SECONDS),
        )
    }

    fun weekSeconds(numbers: FollowNumbers, today: LocalDate): Long =
        if (numbers.weekStart == GroupWeeks.number(GroupWeeks.monday(today))) numbers.weekSeconds else 0L

    /** A day of leeway: the other person may live a few time zones away. */
    fun streakDays(numbers: FollowNumbers, today: LocalDate): Int =
        if (numbers.streakDay >= GroupWeeks.number(today.minusDays(1))) numbers.streakDays else 0

    /** The rules' bounds. */
    const val MAX_WEEK_SECONDS = 7L * 86_400
    const val MAX_STREAK_DAYS = 36_600
    const val MAX_TOTAL_SECONDS = 3_162_240_000L
}

/**
 * Following for the signed-in user (Tier 2 S1): their follows live, following and asking to follow,
 * accepting and declining requests, unfollowing and removing followers, and the user's own card
 * (the name followers see, Settings → Privacy → Approve followers, the follow link's code).
 * Shared by People, a person's page, Profile, Ranks' member card and the publisher.
 */
@Singleton
class Following @Inject constructor(
    private val repo: FollowRepository,
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    val available: Boolean get() = repo.available

    /** The signed-in user's followers, following and requests; null while signed out. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val people: SharedFlow<Live<People>?> = accounts.account
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null || !repo.available) {
                flowOf(null)
            } else {
                repo.follows(uid).map { live ->
                    when (live) {
                        is Live.Ready -> Live.Ready(People.of(uid, live.value))
                        is Live.Failed -> live
                        Live.Loading -> Live.Loading
                    }
                }
            }
        }
        // One listener for every screen that shows them; closed 5 s after the last one leaves.
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** The card last written by this run of the app ("uid|name|approve" → card). */
    private var written: Pair<String, FollowCard>? = null

    /** Writes the user's card when its name or approve setting changed since this run last wrote it. */
    suspend fun publishCard(account: Account): GroupResult<FollowCard> {
        val current = settings.settings.first()
        val name = GroupNames.shown(current.displayName, account)
        val stamp = "${account.uid}|$name|${current.approveFollowers}"
        written?.let { (was, card) -> if (was == stamp) return GroupResult.Ok(card) }
        val result = repo.saveCard(account.uid, name, current.approveFollowers)
        if (result is GroupResult.Ok) written = stamp to result.value
        return result
    }

    /** The user's own card (made if needed), for sharing their follow link. */
    suspend fun myCard(): GroupResult<FollowCard> {
        val account = accounts.account.value ?: return GroupResult.Problem(GroupProblem.FAILED)
        return publishCard(account)
    }

    suspend fun card(uid: String): GroupResult<FollowCard?> = repo.card(uid)

    suspend fun numbers(uid: String): GroupResult<FollowNumbers?> = repo.numbers(uid)

    /** Whose follow link [code] is (NO_SUCH_CODE when nobody's). */
    suspend fun findByCode(code: String): GroupResult<FollowCard> = when (val found = repo.findByCode(code)) {
        is GroupResult.Ok -> found.value?.let { GroupResult.Ok(it) } ?: GroupResult.Problem(GroupProblem.NO_SUCH_CODE)
        is GroupResult.Problem -> found
    }

    /**
     * Follows [uid] (or asks to, when they approve followers). The user's own card comes first: the
     * rules want both people to have one. NO_SUCH_CODE: [uid] has no card (an older Stoic).
     */
    suspend fun follow(uid: String): GroupResult<FollowStatus> {
        val account = accounts.account.value ?: return GroupResult.Problem(GroupProblem.FAILED)
        if (uid == account.uid) return GroupResult.Problem(GroupProblem.FAILED)
        val mine = publishCard(account)
        if (mine is GroupResult.Problem) return mine
        return repo.follow(account.uid, uid)
    }

    suspend fun accept(from: String): GroupResult<Unit> = withMe { me -> repo.accept(from, me) }

    /** Declines a request, or removes a follower. */
    suspend fun removeFollower(from: String): GroupResult<Unit> = withMe { me -> repo.remove(from, me) }

    /** Unfollows, or takes a request back. */
    suspend fun unfollow(to: String): GroupResult<Unit> = withMe { me -> repo.remove(me, to) }

    private suspend fun withMe(block: suspend (String) -> GroupResult<Unit>): GroupResult<Unit> {
        val me = accounts.account.value?.uid ?: return GroupResult.Problem(GroupProblem.FAILED)
        return block(me)
    }

    /** Delete account (S1's part): everything, then this run forgets its card. */
    suspend fun deleteAll(uid: String): GroupResult<Unit> {
        val result = repo.deleteAll(uid)
        if (result is GroupResult.Ok) written = null
        return result
    }
}
