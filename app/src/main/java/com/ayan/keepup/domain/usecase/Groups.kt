package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.InboxNote
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.model.NoteType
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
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

    fun isValid(code: String): Boolean = code.length == LENGTH && code.all { it in ALPHABET }
}

/** Weeks for the leaderboard: Monday to Sunday, in the phone's time zone (as Productivity). */
object GroupWeeks {
    fun monday(today: LocalDate): LocalDate = today.minusDays((today.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

    /** yyyymmdd, the form the day documents and member lines use. */
    fun number(day: LocalDate): Int = day.year * 10_000 + day.monthValue * 100 + day.dayOfMonth

    /** The day a yyyymmdd number stands for, or null when it isn't one. */
    fun date(number: Int): LocalDate? = try {
        LocalDate.of(number / 10_000, number / 100 % 100, number % 100)
    } catch (_: java.time.DateTimeException) {
        null
    }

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

/**
 * Invite links (step 15b): https://stoic-9a515.web.app/join/K7P2QM opens Stoic on Ranks with the
 * code (an Android App Link, verified through the site's assetlinks.json); without Stoic the page
 * shows the code.
 */
object InviteLinks {
    const val HOST = "stoic-9a515.web.app"
    const val PATH_PREFIX = "/join/"

    fun link(code: String): String = "https://$HOST$PATH_PREFIX$code"

    /** The code in a link's path ("/join/K7P2QM", any case, an ending "/" allowed), or null. */
    fun codeIn(host: String?, path: String?): String? {
        if (!host.equals(HOST, ignoreCase = true) || path == null || !path.startsWith(PATH_PREFIX)) return null
        val code = path.removePrefix(PATH_PREFIX).trimEnd('/').uppercase(Locale.ROOT)
        return code.takeIf { InviteCodes.isValid(it) }
    }
}

/**
 * An invite link the app was opened with, waiting until Ranks can show it (after sign-in, if
 * needed). Only the newest one is kept.
 */
@Singleton
class PendingInvite @Inject constructor() {
    private val pending = MutableStateFlow<String?>(null)
    val code: StateFlow<String?> = pending.asStateFlow()

    fun offer(code: String) {
        pending.value = code
    }

    /** The waiting code, once: null afterwards. */
    fun take(): String? = pending.getAndUpdate { null }
}

/** "Focusing now" (step 15b): a member is focusing while their heartbeat is fresh. */
object GroupPresence {
    /** How often a recording phone refreshes its "focusing" mark. */
    const val BEAT_MS = 5 * 60_000L

    /** A mark older than this is stale (the app was closed or crashed mid-session). */
    const val EXPIRY_MS = 10 * 60_000L

    fun isFocusing(member: GroupMember, nowMillis: Long): Boolean {
        val beat = member.beatAt ?: return false
        return member.focusingSince != null && nowMillis - beat <= EXPIRY_MS
    }

    /** Who is focusing now, longest first. */
    fun focusing(members: List<GroupMember>, nowMillis: Long): List<GroupMember> =
        members.filter { isFocusing(it, nowMillis) }.sortedBy { it.focusingSince }

    /** A running session counts at most this long (a mark left by a phone with a wrong clock). */
    const val MAX_SESSION_MS = 24L * 3600 * 1000

    /** Today's focus time as the member's line has it; a line from another day counts 0. */
    fun todaySeconds(member: GroupMember, today: Int): Long = if (member.todayDate == today) member.todaySeconds else 0L

    /**
     * Today's time including the session they are recording now: a running session is synced only
     * once it ends, so the line's today leaves it out. Shown on the faces and the member card alike.
     */
    fun todaySecondsNow(member: GroupMember, today: Int, nowMillis: Long): Long {
        val since = member.focusingSince?.takeIf { isFocusing(member, nowMillis) } ?: return todaySeconds(member, today)
        return todaySeconds(member, today) + (nowMillis - since).coerceIn(0, MAX_SESSION_MS) / 1000
    }
}

/** One part of the group goal's bar: a member's share, or "3 others" together ([uid] null). */
data class GoalShare(val uid: String?, val name: String, val seconds: Long, val isMe: Boolean)

data class GroupGoalProgress(
    val goalSeconds: Long,
    val totalSeconds: Long,
    /** Biggest first, at most [GroupGoals.SHARES_SHOWN] members plus "others". */
    val shares: List<GoalShare>,
    /** Who set the goal: their user ID, and their name while they are a member. */
    val setByUid: String?,
    val setByName: String?,
) {
    val reached: Boolean get() = totalSeconds >= goalSeconds
    val leftSeconds: Long get() = (goalSeconds - totalSeconds).coerceAtLeast(0)
}

/** The group's weekly goal (step 15b): everyone's week totals added up against it. */
object GroupGoals {
    const val STEP_HOURS = 5
    const val SHARES_SHOWN = 4

    /** A first suggestion: 10 hours a member, in steps of 5, 5..500. */
    fun suggested(memberCount: Int): Int = (memberCount * 10).coerceIn(STEP_HOURS, Group.MAX_GOAL_HOURS)

    fun progress(group: Group, members: List<GroupMember>, myUid: String, monday: LocalDate): GroupGoalProgress? {
        if (group.weeklyGoalHours <= 0) return null
        val week = GroupWeeks.number(monday)
        val sorted = members
            .map { it to if (it.weekStart == week) it.weekSeconds else 0L }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<GroupMember, Long>> { it.second }.thenBy { it.first.name.lowercase(Locale.ROOT) })
        val shown = sorted.take(SHARES_SHOWN).map { (m, s) -> GoalShare(m.uid, m.name, s, m.uid == myUid) }
        val rest = sorted.drop(SHARES_SHOWN)
        val others = if (rest.isEmpty()) emptyList() else listOf(GoalShare(null, if (rest.size == 1) "1 other" else "${rest.size} others", rest.sumOf { it.second }, false))
        val setter = members.firstOrNull { it.uid == group.goalSetBy }
        return GroupGoalProgress(group.weeklyGoalHours * 3600L, sorted.sumOf { it.second }, shown + others, group.goalSetBy, setter?.name)
    }
}

/**
 * Who a nudge can go to (step 15b): another member with no focus today, not focusing, not nudged by
 * you today, and not keeping a private profile (step 18: their today isn't shared, the rules refuse it).
 */
object Nudges {
    /** Under a minute today counts as nothing, as everywhere in Stoic. */
    const val SOME_FOCUS_SECONDS = 60L

    fun canNudge(member: GroupMember, myUid: String, today: Int, nowMillis: Long): Boolean =
        member.uid != myUid &&
            !member.isPrivate &&
            GroupPresence.todaySeconds(member, today) < SOME_FOCUS_SECONDS &&
            !GroupPresence.isFocusing(member, nowMillis)

    /** The member the nudge card offers: the first by name who can be nudged and hasn't been today. */
    fun candidate(members: List<GroupMember>, myUid: String, today: Int, nowMillis: Long, nudgedToday: Set<String>): GroupMember? =
        members
            .filter { canNudge(it, myUid, today, nowMillis) && it.uid !in nudgedToday }
            .minByOrNull { it.name.lowercase(Locale.ROOT) }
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

    /** "Maya", "Maya and Leo", "Maya, Leo and Sam", "Maya, Leo and 2 others". */
    fun listed(names: List<String>): String = when (names.size) {
        0 -> ""
        1 -> names[0]
        2 -> "${names[0]} and ${names[1]}"
        3 -> "${names[0]}, ${names[1]} and ${names[2]}"
        else -> "${names[0]}, ${names[1]} and ${names.size - 2} others"
    }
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

    /**
     * What the user's member lines say: their name, this week's and today's synced focus time, and
     * [focusingSince] (the session being recorded; null when not recording or hidden in Settings).
     * With a private profile (step 18) only the name and the week: today and [focusingSince] stay here.
     */
    suspend fun myStats(account: Account, zone: ZoneId, focusingSince: Long? = null): MemberStats {
        val current = settings.settings.first()
        val name = GroupNames.shown(current.displayName, account)
        val today = today(zone)
        val monday = GroupWeeks.monday(today)
        val synced = records.records(account.uid).filter { it.refused == null }
        val week = GroupWeeks.weekSeconds(synced, monday).coerceIn(0, MAX_WEEK_SECONDS)
        val todayNumber = GroupWeeks.number(today)
        if (current.privateProfile) return MemberStats(name, GroupWeeks.number(monday), week, isPrivate = true)
        val todaySeconds = synced.filter { it.day == todayNumber }.sumOf { it.credited }.coerceIn(0, MAX_DAY_SECONDS)
        return MemberStats(name, GroupWeeks.number(monday), week, todayNumber, todaySeconds, focusingSince)
    }

    /** Sets the group's weekly goal in hours (0 removes it). */
    suspend fun setGoal(group: Group, hours: Int): GroupResult<Unit> {
        val account = accounts.account.value ?: return GroupResult.Problem(GroupProblem.FAILED)
        return groups.setGoal(group.id, hours.coerceIn(0, Group.MAX_GOAL_HOURS), account.uid)
    }

    /** Cheers or nudges [to] (one of each kind a day). */
    suspend fun send(type: NoteType, groupId: String, to: GroupMember, zone: ZoneId): GroupResult<Unit> {
        val account = accounts.account.value ?: return GroupResult.Problem(GroupProblem.FAILED)
        if (to.uid == account.uid) return GroupResult.Problem(GroupProblem.FAILED)
        val day = GroupWeeks.number(today(zone))
        val name = GroupNames.shown(settings.settings.first().displayName, account)
        return groups.send(GroupNote(GroupNote.id(type, account.uid, to.uid, day), groupId, type, account.uid, name, to.uid, day, null))
    }

    /**
     * Cheers and nudges sent to the user in any of their groups that weren't closed yet (newer than
     * [com.ayan.keepup.domain.model.UserSettings.notesSeenAt]), newest first.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val inbox: Flow<List<InboxNote>> = combine(
        accounts.account.map { it?.uid }.distinctUntilChanged(),
        mine.map { live -> (live as? Live.Ready)?.value.orEmpty().map { it.id to it.name } }.distinctUntilChanged(),
    ) { uid, list -> uid to list }
        .flatMapLatest { (uid, list) ->
            if (uid == null || list.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(
                    list.map { (id, name) ->
                        groups.notesTo(uid, id).map { live -> (live as? Live.Ready)?.value.orEmpty().map { InboxNote(it, name) } }
                    },
                ) { parts -> parts.flatMap { it } }
            }
        }
        .combine(settings.settings.map { it.notesSeenAt }.distinctUntilChanged()) { notes, seen ->
            notes.filter { (it.note.atMillis ?: Long.MAX_VALUE) > seen }.sortedByDescending { it.note.atMillis ?: Long.MAX_VALUE }
        }

    /** What the user sent in one group on [day]. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun sent(groupId: String, day: Int): Flow<Live<List<GroupNote>>> = accounts.account.map { it?.uid }.distinctUntilChanged().flatMapLatest { uid ->
        if (uid == null) flowOf(Live.Ready(emptyList())) else groups.notesSent(uid, groupId, day)
    }

    /**
     * Closes the shown cheers and nudges: remembered as seen; the ones from before yesterday are
     * deleted too (today's stay, so their sender can't send the same kind twice in a day).
     */
    suspend fun markSeen(notes: List<InboxNote>, zone: ZoneId) {
        val newest = notes.mapNotNull { it.note.atMillis }.maxOrNull() ?: return
        settings.setNotesSeenAt(newest)
        val keepFrom = GroupWeeks.number(today(zone).minusDays(1))
        notes.map { it.note }.filter { it.day < keepFrom }.groupBy { it.groupId }.forEach { (groupId, old) ->
            groups.deleteNotes(groupId, old.map { it.id })
        }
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
        const val MAX_DAY_SECONDS = 24L * 3600
    }
}
