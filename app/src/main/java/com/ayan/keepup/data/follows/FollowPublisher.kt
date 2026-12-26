package com.ayan.keepup.data.follows

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.AppVisibility
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.FollowNumbers
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.FollowRepository
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import com.ayan.keepup.domain.usecase.FeedRules
import com.ayan.keepup.domain.usecase.FollowNumbersRules
import com.ayan.keepup.domain.usecase.Following
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.StreakCalculator
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the user's following data current (Tier 2 S1) while Stoic is on screen (not in the
 * background check's short runs, which shouldn't cost reads or writes): their card (the name
 * followers see, Approve followers) whenever it changes, and, while someone follows them, the
 * numbers followers see (this week's focus time, the daily streak, the total), whenever a session
 * or a new day changes them. A failed write (offline) waits for the next change.
 */
@Singleton
class FollowPublisher @Inject constructor(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val following: Following,
    private val repo: FollowRepository,
    private val sessions: SessionRepository,
    private val freezes: StreakFreezeRepository,
    private val calculator: ProductivityCalculator,
    private val visibility: AppVisibility,
    private val time: TimeSource,
    private val log: AppLogger,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    /** "uid" → the numbers this run last wrote. */
    private val published = mutableMapOf<String, FollowNumbers>()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        if (!repo.available) return
        // The card: the account, the name and Approve followers.
        scope.launch(io) {
            combine(visibility.visible, accounts.account, settings.settings.map { it.displayName to it.approveFollowers }.distinctUntilChanged()) { shown, account, _ ->
                account?.takeIf { shown }
            }.collectLatest { account ->
                if (account == null) return@collectLatest
                delay(SETTLE_MS)
                following.publishCard(account)
            }
        }
        // The numbers, only while someone follows the user.
        scope.launch(io) {
            visibility.visible
                .flatMapLatest { shown -> if (shown) following.people else flowOf(null) }
                .map { live -> (live as? Live.Ready)?.value?.let { it.me to it.followers.isNotEmpty() } }
                .distinctUntilChanged()
                .flatMapLatest { mine ->
                    val account = accounts.account.value
                    if (mine == null || !mine.second || account == null || account.uid != mine.first) flowOf(null) else numbers(account)
                }
                .collectLatest { pair ->
                    if (pair == null) return@collectLatest
                    val (account, numbers) = pair
                    if (published[account.uid] == numbers) return@collectLatest
                    delay(SETTLE_MS)
                    if (repo.publishNumbers(account.uid, numbers) is GroupResult.Ok) {
                        published[account.uid] = numbers
                        log.info(TAG, "numbers sent for followers")
                    }
                }
        }
    }

    /**
     * The user's numbers from the sessions on this phone, as Profile works them out, but only from
     * sessions whose part of the day is over (S2, the owner: like the feed's cards, so the numbers'
     * write time never tells followers when a session ended).
     */
    private fun numbers(account: Account): Flow<Pair<Account, FollowNumbers>> = combine(
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        freezes.observeFrozenDays(),
        minutes(),
    ) { every, frozen, now ->
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val list = every.filter { FeedRules.released(it, now, zone) }
        val all = calculator.summarize(list, ProductivityRange.ALL_TIME, today, zone, frozen)
        val week = calculator.summarize(list, ProductivityRange.WEEK, today, zone, frozen)
        account to FollowNumbersRules.of(
            today = today,
            weekSeconds = week.totalSeconds,
            streakDays = all.currentStreak,
            studiedToday = all.todaySeconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY,
            totalSeconds = all.totalSeconds,
        )
    }.distinctUntilChanged()

    /** The time, every minute (a part of the day ending, a new day or week changes the numbers). */
    private fun minutes(): Flow<Long> = flow {
        while (true) {
            emit(time.currentTimeMillis())
            delay(60_000)
        }
    }

    private companion object {
        const val TAG = "KeepupFollows"
        const val SETTLE_MS = 2_000L
    }
}
