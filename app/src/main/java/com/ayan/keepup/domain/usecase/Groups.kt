package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.GroupRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.SyncRecordRepository
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/** Invite codes (Part C step 15a): six characters without look-alikes (no I, O, 0, 1). */
object InviteCodes {
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val LENGTH = 6
    private val TOKEN = Regex("(?<![A-Z0-9])[A-HJ-NP-Z2-9]{6}(?![A-Z0-9])")

    fun generate(random: Random = Random.Default): String = String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })

    /**
     * The code in what the user typed or pasted: "k7p2qm", "K7P 2QM", "K7P-2QM", or the whole
     * invite message (its last six-character word made of code characters). Null if there is none.
     */
    fun read(input: String): String? {
        val upper = input.uppercase(Locale.ROOT)
        val squeezed = upper.filterNot { it == ' ' || it == '-' }
        if (squeezed.length == LENGTH && squeezed.all { it in ALPHABET }) return squeezed
        return TOKEN.findAll(upper).lastOrNull()?.value
    }
}

/** Weeks for the leaderboard: Monday to Sunday, in the phone's time zone (as Productivity). */
object GroupWeeks {
    fun monday(today: LocalDate): LocalDate = today.minusDays((today.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

    /** yyyymmdd, the form the day documents and member lines use. */
    fun number(day: LocalDate): Int = day.year * 10_000 + day.monthValue * 100 + day.dayOfMonth

    /**
     * This week's focus time as the account has it: the synced sessions that started on Monday …
     * Sunday (a session belongs to the day it started on, as in the day documents).
     */
    fun weekSeconds(records: List<SyncRecord>, monday: LocalDate): Long {
        val first = number(monday)
        val last = number(monday.plusDays(6))
        return records.filter { it.refused == null && it.day in first..last }.sumOf { it.credited }
    }

    /** "Dec 21–27", or "Dec 28 – Jan 3" across a month (Figma: "May 18–24"). */
    fun rangeLabel(monday: LocalDate): String {
        val sunday = monday.plusDays(6)
        val month = { d: LocalDate -> d.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) }
        return if (monday.month == sunday.month) {
            "${month(monday)} ${monday.dayOfMonth}–${sunday.dayOfMonth}"
        } else {
            "${month(monday)} ${monday.dayOfMonth} – ${month(sunday)} ${sunday.dayOfMonth}"
        }
    }
}

/** A line of the weekly ranking. [rank] counts from 1. */
data class LeaderRow(val rank: Int, val uid: String, val name: String, val seconds: Long, val isMe: Boolean)

object GroupLeaderboard {
    /**
     * Most focus first; equal times by name. A member whose line is from an earlier week (they
     * haven't opened Stoic since Monday) has 0 this week.
     */
    fun rows(members: List<GroupMember>, myUid: String, monday: LocalDate): List<LeaderRow> {
        val week = GroupWeeks.number(monday)
        return members
            .map { it to if (it.weekStart == week) it.weekSeconds else 0L }
            .sortedWith(compareByDescending<Pair<GroupMember, Long>> { it.second }.thenBy { it.first.name.lowercase(Locale.ROOT) })
            .mapIndexed { index, (member, seconds) -> LeaderRow(index + 1, member.uid, member.name, seconds, member.uid == myUid) }
    }
}

object GroupNames {
    /** A group or member name as stored: trimmed, single spaces, at most 30 characters. */
    fun tidy(input: String): String =
        input.trim().replace(Regex("\\s+"), " ").take(Group.MAX_NAME_LENGTH).trim()

    /** The name a new member is offered: the Profile name, else the Google account's first name. */
    fun suggested(displayName: String?, account: Account?): String =
        displayName?.let(::tidy)?.takeIf { it.isNotEmpty() }
            ?: account?.name?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.let(::tidy).orEmpty()

    /** The name shown to the user's groups: the Profile name (set when joining), else a stand-in. */
    fun shown(displayName: String?, account: Account?): String = suggested(displayName, account).ifEmpty { "Stoic friend" }
}

/**
 * Study groups for the signed-in user (Part C step 15a): their live list, making and joining
 * groups (with the user's name and this week's focus time), leaving. Shared by Ranks, Profile
 * and the publisher that keeps the user's member lines current.
 */
@Singleton
class StudyGroups @Inject constructor(
    private val groups: GroupRepository,
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val records: SyncRecordRepository,
    private val time: TimeSource,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    val available: Boolean get() = groups.available

    /** The signed-in user's groups (oldest joined first); null while signed out. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val mine: SharedFlow<Live<List<Group>>?> = accounts.account
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid -> if (uid == null || !groups.available) flowOf(null) else groups.myGroups(uid) }
        // One listener for every screen that shows them; closed 5 s after the last one leaves.
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    fun members(groupId: String): Flow<Live<List<GroupMember>>> = groups.members(groupId)

    /** What the user's member lines say: their name and this week's synced focus time. */
    suspend fun myStats(account: Account, zone: ZoneId): MemberStats {
        val name = GroupNames.shown(settings.settings.first().displayName, account)
        val monday = GroupWeeks.monday(today(zone))
        val seconds = GroupWeeks.weekSeconds(records.records(account.uid), monday).coerceIn(0, MAX_WEEK_SECONDS)
        return MemberStats(name, GroupWeeks.number(monday), seconds)
    }

    /** The group an invite code (or a pasted invite message) is for. */
    suspend fun lookUp(input: String): GroupResult<JoinPreview> {
        val account = accounts.account.value ?: return GroupResult.Problem(GroupProblem.FAILED)
        val code = InviteCodes.read(input) ?: return GroupResult.Problem(GroupProblem.NO_SUCH_CODE)
        val found = groups.findByCode(code)
        if (found !is GroupResult.Ok) return found
        return when (val ids = groups.myGroupIds(account.uid)) {
            is GroupResult.Problem -> ids
            is GroupResult.Ok -> when {
                found.value.groupId in ids.value -> GroupResult.Problem(GroupProblem.ALREADY_MEMBER)
                ids.value.size >= Group.MAX_GROUPS_PER_PERSON -> GroupResult.Problem(GroupProblem.TOO_MANY_GROUPS)
                else -> found
            }
        }
    }

    suspend fun join(preview: JoinPreview, zone: ZoneId): GroupResult<Unit> {
        val account = accounts.account.value ?: return GroupResult.Problem(GroupProblem.FAILED)
        return groups.join(account.uid, preview, meForGroups(account, zone))
    }

    suspend fun create(name: String, zone: ZoneId): GroupResult<Group> {
        val account = accounts.account.value ?: return GroupResult.Problem(GroupProblem.FAILED)
        val tidy = GroupNames.tidy(name)
        if (tidy.isEmpty()) return GroupResult.Problem(GroupProblem.FAILED)
        when (val ids = groups.myGroupIds(account.uid)) {
            is GroupResult.Problem -> return ids
            is GroupResult.Ok -> if (ids.value.size >= Group.MAX_GROUPS_PER_PERSON) return GroupResult.Problem(GroupProblem.TOO_MANY_GROUPS)
        }
        return groups.create(account.uid, tidy, meForGroups(account, zone))
    }

    suspend fun leave(groupId: String): GroupResult<Unit> {
        val account = accounts.account.value ?: return GroupResult.Problem(GroupProblem.FAILED)
        return groups.leave(account.uid, groupId)
    }

    /**
     * The first group joined fixes the name others see: the Profile name, or else the Google first
     * name, which is then saved as the Profile name so Profile shows what the groups see.
     */
    private suspend fun meForGroups(account: Account, zone: ZoneId): MemberStats {
        val current = settings.settings.first().displayName
        if (current.isNullOrBlank()) {
            GroupNames.suggested(null, account).takeIf { it.isNotEmpty() }?.let { settings.setDisplayName(it) }
        }
        return myStats(account, zone)
    }

    private fun today(zone: ZoneId): LocalDate = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate()

    companion object {
        /** The rules' cap on a member line's week total (7 × 24 h). */
        const val MAX_WEEK_SECONDS = 7L * 24 * 3600
    }
}
