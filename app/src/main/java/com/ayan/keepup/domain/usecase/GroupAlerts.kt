package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.AppVisibility
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupAlert
import com.ayan.keepup.domain.model.GroupMarks
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.AlertNotifier
import com.ayan.keepup.domain.repository.AlertScheduler
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import com.ayan.keepup.domain.repository.GroupRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Notification and banner texts (Part C step 16, the owner's drafts of 24 Dec 2026). */
object AlertTexts {
    const val SOMEONE = "A friend"
    const val VIEW = "View"
    const val START_SESSION = "Start a session"

    /** "Maya and Leo cheered you on", "Leo nudged you", "Sam joined Night Owls", "Night Owls reached its goal". */
    fun title(alert: GroupAlert): String {
        val names = GroupNames.listed(alert.names.map { it.ifBlank { SOMEONE } }.ifEmpty { listOf(SOMEONE) })
        return when (alert.kind) {
            AlertKind.CHEER -> "$names cheered you on"
            AlertKind.NUDGE -> "$names nudged you"
            AlertKind.JOINED -> "$names joined ${alert.groupName}"
            AlertKind.GOAL -> "${alert.groupName} reached its goal"
            AlertKind.KUDOS -> "$names gave you kudos"
        }
    }

    /** "In Night Owls", "Night Owls · A short session still counts today", "4 members now", "60h together this week". */
    fun body(alert: GroupAlert): String = when (alert.kind) {
        AlertKind.CHEER -> "In ${alert.groupName}"
        AlertKind.NUDGE -> "${alert.groupName} · A short session still counts today"
        AlertKind.JOINED -> if (alert.memberCount == 1) "1 member now" else "${alert.memberCount} members now"
        AlertKind.GOAL -> "${alert.goalHours}h together this week"
        AlertKind.KUDOS -> "On ${alert.groupName}"
    }

    /** The name the banner's round initial stands for: the newest sender or member, else the group. */
    fun initialOf(alert: GroupAlert): String = alert.names.firstOrNull()?.takeIf { it.isNotBlank() } ?: alert.groupName
}

/** The group goal's "reached" mark (step 16): set by a member's phone, raised once by everyone's. */
object GoalMarks {
    /**
     * Whether a mark for the week starting [week] (yyyymmdd) is still news [today]: that week, or a
     * day either side of it (members' weeks start in their own time zones).
     */
    fun isCurrent(week: Int, today: LocalDate): Boolean {
        val monday = GroupWeeks.date(week) ?: return false
        return !monday.isAfter(today.plusDays(1)) && monday.isAfter(today.minusDays(8))
    }

    /** Whether the members' week totals now reach [group]'s goal and this week isn't marked yet. */
    fun shouldMark(group: Group, members: List<GroupMember>, myUid: String, monday: LocalDate): Boolean {
        if (group.weeklyGoalHours <= 0 || group.goalReachedWeek == GroupWeeks.number(monday)) return false
        return GroupGoals.progress(group, members, myUid, monday)?.reached == true
    }
}

/**
 * What is new in the user's groups since the last check (step 16), worked out the same way for the
 * background check and the open app: cheers and nudges sent after the marks, members who joined
 * (the count rose), and goals marked reached. A group new to the marks (just made or joined)
 * starts quietly, so nobody is told about the group they joined themselves.
 */
object AlertDiff {
    /** On the very first check, cheers and nudges from the last day still count as new. */
    const val FIRST_LOOK_BACK_MS = 24L * 3600 * 1000

    data class Outcome(val alerts: List<GroupAlert>, val marks: AlertMarks, val leftGroups: Set<String>)

    /** The marks a check starts from: the account's own, or fresh ones (another account, or none yet). */
    fun start(marks: AlertMarks?, uid: String, nowMillis: Long): AlertMarks =
        marks?.takeIf { it.uid == uid } ?: AlertMarks(uid, notesAfter = nowMillis - FIRST_LOOK_BACK_MS)

    /** Cheers and nudges newer than this are new: after the marks, and after what was closed on Ranks. */
    fun notesAfter(marks: AlertMarks, seenAt: Long): Long = maxOf(marks.notesAfter, seenAt)

    /** Groups whose member count rose, with the join time after which their new members are. */
    fun grown(marks: AlertMarks, groups: List<Group>): Map<String, Long> = groups.mapNotNull { group ->
        marks.groups[group.id]?.takeIf { group.memberCount > it.memberCount }?.let { group.id to it.joinedAfter }
    }.toMap()

    /**
     * [groups]: the user's groups now. [notes]: cheers and nudges to the user (older ones are left
     * out here). [joined]: for the [grown] groups that could be read, their new members.
     */
    fun diff(
        marks: AlertMarks,
        seenAt: Long,
        groups: List<Group>,
        notes: List<GroupNote>,
        joined: Map<String, List<GroupMember>>,
        today: LocalDate,
        nowMillis: Long,
    ): Outcome {
        val uid = marks.uid
        val byId = groups.associateBy { it.id }
        val after = notesAfter(marks, seenAt)
        val fresh = notes.filter { note ->
            val at = note.atMillis
            note.to == uid && note.from != uid && note.groupId in byId && at != null && at > after
        }
        val alerts = fresh
            .groupBy { it.groupId to it.type }
            .map { (key, list) ->
                val newestFirst = list.sortedByDescending { it.atMillis }
                GroupAlert(
                    kind = if (key.second == NoteType.CHEER) AlertKind.CHEER else AlertKind.NUDGE,
                    groupId = key.first,
                    groupName = byId.getValue(key.first).name,
                    names = newestFirst.map { it.fromName.ifBlank { AlertTexts.SOMEONE } }.distinct(),
                    atMillis = newestFirst.first().atMillis ?: nowMillis,
                )
            }
            .toMutableList()

        val nextGroups = groups.associate { group ->
            val mark = marks.groups[group.id]
                ?: return@associate group.id to GroupMarks(
                    memberCount = group.memberCount,
                    joinedAfter = nowMillis,
                    goalWeek = group.goalReachedWeek,
                    goalHours = group.weeklyGoalHours,
                )
            // This phone's own change still waiting for the server (which may refuse it): look again once
            // it is confirmed, so a refused change never counts as news.
            if (group.unconfirmed) return@associate group.id to mark
            var next = mark
            if (group.memberCount > mark.memberCount) {
                // Unread (offline): tried again on the next check, the count still higher than the mark's.
                joined[group.id]?.let { members ->
                    val newcomers = members
                        .filter { it.uid != uid && (it.joinedAt ?: 0L) > mark.joinedAfter }
                        .sortedByDescending { it.joinedAt }
                    if (newcomers.isNotEmpty()) {
                        alerts += GroupAlert(
                            kind = AlertKind.JOINED,
                            groupId = group.id,
                            groupName = group.name,
                            names = newcomers.map { it.name.ifBlank { AlertTexts.SOMEONE } }.distinct(),
                            memberCount = group.memberCount,
                            atMillis = newcomers.first().joinedAt ?: nowMillis,
                        )
                    }
                    next = next.copy(
                        memberCount = group.memberCount,
                        joinedAfter = maxOf(mark.joinedAfter, newcomers.maxOfOrNull { it.joinedAt ?: 0L } ?: 0L),
                    )
                }
            } else if (group.memberCount < mark.memberCount) {
                next = next.copy(memberCount = group.memberCount) // someone left: nothing to say
            }
            val reached = group.goalReachedWeek
            if (reached != 0 && (reached != mark.goalWeek || group.weeklyGoalHours != mark.goalHours)) {
                if (group.weeklyGoalHours > 0 && GoalMarks.isCurrent(reached, today)) {
                    alerts += GroupAlert(AlertKind.GOAL, group.id, group.name, goalHours = group.weeklyGoalHours, atMillis = nowMillis)
                }
                next = next.copy(goalWeek = reached, goalHours = group.weeklyGoalHours)
            }
            group.id to next
        }
        val notesAfter = maxOf(after, fresh.maxOfOrNull { it.atMillis ?: 0L } ?: 0L)
        return Outcome(
            alerts = alerts.sortedByDescending { it.atMillis },
            marks = AlertMarks(uid, notesAfter, nextGroups),
            leftGroups = marks.groups.keys - byId.keys,
        )
    }
}

/**
 * The check itself (step 16), with the marks kept on the phone: [poll] reads everything once from
 * the server (the background check), [update] works on what the open app's live lists already show.
 * One at a time, so the two never raise the same thing twice.
 */
@Singleton
class GroupAlertCheck @Inject constructor(
    private val groups: GroupRepository,
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val memory: GroupMemoryRepository,
    private val time: TimeSource,
) {
    private val mutex = Mutex()

    /**
     * About three reads per group: the user's list of groups, each group, and the cheers and nudges
     * sent since the last check (one read even when there are none); members only when a group grew.
     * Null when the server couldn't be reached: nothing is marked, the next check tries again.
     */
    suspend fun poll(zone: ZoneId): AlertDiff.Outcome? = mutex.withLock {
        val uid = accounts.account.value?.uid ?: return@withLock null
        val list = when (val result = groups.myGroupsOnce(uid)) {
            is GroupResult.Ok -> result.value
            is GroupResult.Problem -> return@withLock null
        }
        val marks = AlertDiff.start(memory.alertMarks.first(), uid, time.currentTimeMillis())
        val seenAt = settings.settings.first().notesSeenAt
        val after = AlertDiff.notesAfter(marks, seenAt)
        val notes = mutableListOf<GroupNote>()
        for (group in list) {
            when (val result = groups.notesToAfter(uid, group.id, after)) {
                is GroupResult.Ok -> notes += result.value
                is GroupResult.Problem -> return@withLock null
            }
        }
        finish(marks, seenAt, list, notes, zone)
    }

    /** The open app: [groupsNow] and [notesNow] come from its live lists; only new members are read. */
    suspend fun update(groupsNow: List<Group>, notesNow: List<GroupNote>, zone: ZoneId): AlertDiff.Outcome? = mutex.withLock {
        val uid = accounts.account.value?.uid ?: return@withLock null
        val marks = AlertDiff.start(memory.alertMarks.first(), uid, time.currentTimeMillis())
        finish(marks, settings.settings.first().notesSeenAt, groupsNow, notesNow, zone)
    }

    private suspend fun finish(marks: AlertMarks, seenAt: Long, list: List<Group>, notes: List<GroupNote>, zone: ZoneId): AlertDiff.Outcome {
        val joined = AlertDiff.grown(marks, list).mapNotNull { (id, after) ->
            (groups.membersJoinedAfter(id, after) as? GroupResult.Ok)?.value?.let { id to it }
        }.toMap()
        val now = time.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val outcome = AlertDiff.diff(marks, seenAt, list, notes, joined, today, now)
        if (outcome.marks != memory.alertMarks.first()) memory.setAlertMarks(outcome.marks)
        return outcome
    }
}

/**
 * The background check (step 16), run every 15 minutes by WorkManager while the user is signed
 * in, in a group and allows notifications: skipped while Stoic is open (the banners show it) and in
 * quiet hours (the next check after them raises what happened). Says what it did, for the log.
 */
@Singleton
class BackgroundAlerts @Inject constructor(
    private val check: GroupAlertCheck,
    private val kudos: KudosAlerts,
    private val memory: GroupMemoryRepository,
    private val groups: GroupRepository,
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val notifier: AlertNotifier,
    private val visibility: AppVisibility,
    private val time: TimeSource,
) {
    suspend fun run(zone: ZoneId = ZoneId.systemDefault()): String {
        val uid = accounts.account.value?.uid
        if (!groups.available || uid == null) return "signed out"
        val s = settings.settings.first()
        // The groups unless the last check found the user in none (then one read less a check).
        val marks = memory.alertMarks.first()
        val groupNews = s.alertChannels.any { it.group } && (marks == null || marks.uid != uid || marks.groups.isNotEmpty())
        // S3: kudos on the user's own sessions, while they share them.
        val kudosNews = AlertChannel.KUDOS in s.alertChannels && s.shareSessions
        if (!groupNews && !kudosNews) return "every kind is off"
        notifier.refresh()
        if (!notifier.permitted.value.allowed) return "notifications not allowed"
        if (visibility.visible.value) return "Stoic is open"
        val now = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone)
        if (s.quietHours.contains(now.hour * 60 + now.minute)) return "quiet hours"
        val said = mutableListOf<String>()
        if (groupNews) {
            val outcome = check.poll(zone)
            if (outcome == null) {
                said += "groups not checked (offline?)"
            } else {
                outcome.leftGroups.forEach(notifier::cancelGroup)
                val shown = outcome.alerts.filter { it.kind.channel in s.alertChannels }
                notifier.show(shown)
                said += "checked ${outcome.marks.groups.size} groups: ${shown.size} new"
            }
        }
        if (kudosNews) {
            val found = kudos.check(uid, zone)
            if (found == null) {
                said += "kudos not checked (offline?)"
            } else {
                notifier.show(found)
                said += "kudos: ${found.size} new"
            }
        }
        return said.joinToString("; ")
    }
}

/** The banner on screen now (null: none) and the news waiting its turn, oldest first. */
data class BannerQueue(val current: GroupAlert? = null, val waiting: List<GroupAlert> = emptyList()) {
    val isEmpty: Boolean get() = current == null && waiting.isEmpty()
}

/**
 * Group news shown inside the open app (step 16) as banners, one after another in the order it
 * arrived: new news waits until the banner on screen has finished, so none is cut short or shown
 * twice. News still waiting takes in a newer one of the same kind and group ("Leo and Maya cheered
 * you on"); the banner on screen never changes. The tab pages show [BannerQueue.current]; Ranks
 * shows all the news itself, so opening it clears everything.
 */
@Singleton
class AlertBanners @Inject constructor() {
    private val state = MutableStateFlow(BannerQueue())
    val queue: StateFlow<BannerQueue> = state.asStateFlow()

    /** New news joins the end of the line, or the waiting news of the same kind and group. */
    fun offer(alerts: List<GroupAlert>) {
        if (alerts.isNotEmpty()) state.update { it.copy(waiting = enqueue(it.waiting, alerts)) }
    }

    /**
     * The banner spot is free: the oldest waiting news goes on screen, returned to the page that
     * took it (null when one is on screen already or nothing waits). Only that page shows it: while
     * two tab pages cross-fade, both see the same queue.
     */
    fun showNext(): GroupAlert? {
        var taken: GroupAlert? = null
        state.update { q ->
            taken = null // update may run this more than once
            if (q.current != null || q.waiting.isEmpty()) {
                q
            } else {
                taken = q.waiting.first()
                BannerQueue(current = q.waiting.first(), waiting = q.waiting.drop(1))
            }
        }
        return taken
    }

    /** [alert] has been on screen (its time ran out, it was tapped, or the page went away): never again. */
    fun finished(alert: GroupAlert) = state.update { q -> if (q.current == alert) q.copy(current = null) else q }

    /** The news that never reached the screen, for notifications when the app goes to the background. */
    fun takeAll(): List<GroupAlert> = state.getAndUpdate { BannerQueue() }.waiting

    fun clear() {
        state.value = BannerQueue()
    }

    companion object {
        const val MAX_WAITING = 5

        /** [waiting] with [incoming] added in the order it happened; at most [MAX_WAITING], the newest kept. */
        fun enqueue(waiting: List<GroupAlert>, incoming: List<GroupAlert>): List<GroupAlert> {
            val line = waiting.toMutableList()
            incoming.sortedBy { it.atMillis }.forEach { alert ->
                val same = line.indexOfFirst { it.key == alert.key }
                // Same kind and group already waiting: one banner with both names, in the first one's place.
                if (same >= 0) line[same] = alert.mergedWith(line[same]) else line += alert
            }
            return line.takeLast(MAX_WAITING)
        }
    }
}

/** A group a notification or banner was tapped for, waiting until Ranks shows it (step 16). */
@Singleton
class PendingGroupOpen @Inject constructor() {
    private val pending = MutableStateFlow<String?>(null)
    val groupId: StateFlow<String?> = pending.asStateFlow()

    fun offer(groupId: String) {
        pending.value = groupId
    }

    /** The waiting group, once: null afterwards. */
    fun take(): String? = pending.getAndUpdate { null }
}

/**
 * While Stoic is open (step 16): the same check on the live lists the app keeps anyway, its news
 * queued as banners (no notifications while the app is open). When the app goes to the background
 * with news nobody saw (a session was being recorded), it becomes notifications, unless it's quiet hours.
 */
@Singleton
class OpenAppAlerts @Inject constructor(
    private val visibility: AppVisibility,
    private val studyGroups: StudyGroups,
    private val check: GroupAlertCheck,
    private val banners: AlertBanners,
    private val notifier: AlertNotifier,
    private val settings: SettingsRepository,
    private val time: TimeSource,
) {
    fun start(scope: CoroutineScope) {
        if (!studyGroups.available) return
        scope.launch {
            visibility.visible.collectLatest { visible -> if (visible) watch() else flush() }
        }
    }

    private suspend fun watch() {
        combine(studyGroups.mine, studyGroups.inbox) { live, inbox -> (live as? Live.Ready)?.value to inbox.map { it.note } }
            .collect { (list, notes) ->
                if (list == null) return@collect
                val outcome = check.update(list, notes, ZoneId.systemDefault()) ?: return@collect
                outcome.leftGroups.forEach(notifier::cancelGroup)
                val allowed = settings.settings.first().alertChannels
                banners.offer(outcome.alerts.filter { it.kind.channel in allowed })
            }
    }

    private suspend fun flush() {
        val left = banners.takeAll()
        if (left.isEmpty()) return
        val s = settings.settings.first()
        val now = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(ZoneId.systemDefault())
        if (s.quietHours.contains(now.hour * 60 + now.minute)) return
        notifier.show(left.filter { it.kind.channel in s.alertChannels })
    }
}

/**
 * Turns the 15-minute background check on while it has something to do (step 16): signed in, in at
 * least one group (as the last check saw it), some kind of notification on, and allowed by Android.
 * Signing out takes the notifications and waiting banners away.
 */
@Singleton
class AlertSchedule @Inject constructor(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val memory: GroupMemoryRepository,
    private val notifier: AlertNotifier,
    private val scheduler: AlertScheduler,
    private val banners: AlertBanners,
    private val groups: GroupRepository,
) {
    fun start(scope: CoroutineScope) {
        if (!groups.available) {
            scheduler.schedule(false)
            return
        }
        scope.launch {
            combine(
                accounts.account.map { it?.uid }.distinctUntilChanged(),
                settings.settings.map { s -> s.alertChannels.any { it.group } }.distinctUntilChanged(),
                // S3: kudos on the user's own sessions need the check while they share them.
                settings.settings.map { s -> AlertChannel.KUDOS in s.alertChannels && s.shareSessions }.distinctUntilChanged(),
                memory.alertMarks,
                notifier.permitted,
            ) { uid, anyOn, kudosOn, marks, permission ->
                val inGroup = marks?.uid == uid && marks?.groups?.isNotEmpty() == true
                uid != null && permission.allowed && ((anyOn && inGroup) || kudosOn)
            }
                .distinctUntilChanged()
                .collect(scheduler::schedule)
        }
        scope.launch {
            var signedIn: Boolean? = null
            accounts.account.map { it != null }.distinctUntilChanged().collect { now ->
                if (signedIn == true && !now) {
                    notifier.cancelAll()
                    banners.clear()
                }
                signedIn = now
            }
        }
    }
}

/**
 * Marks a group's goal reached (step 16) once the user's newly synced focus time takes the members'
 * week totals to it: GroupStatsPublisher calls it after publishing a new week total. Reads each group
 * with a goal once, and its member lines only when the goal isn't marked for this week yet.
 */
class MarkReachedGoals @Inject constructor(
    private val groups: GroupRepository,
    private val log: AppLogger,
) {
    suspend operator fun invoke(uid: String, groupIds: List<String>, today: LocalDate) {
        val monday = GroupWeeks.monday(today)
        for (id in groupIds) {
            val group = (groups.groupOnce(id) as? GroupResult.Ok)?.value ?: continue
            if (group.weeklyGoalHours <= 0 || group.goalReachedWeek == GroupWeeks.number(monday)) continue
            val members = (groups.membersOnce(id) as? GroupResult.Ok)?.value ?: continue
            if (GoalMarks.shouldMark(group, members, uid, monday) && groups.markGoalReached(id, GroupWeeks.number(monday)) is GroupResult.Ok) {
                log.info(TAG, "a group reached its weekly goal")
            }
        }
    }

    private companion object {
        const val TAG = "KeepupAlerts"
    }
}
