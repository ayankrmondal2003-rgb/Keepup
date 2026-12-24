package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.GroupWeek
import com.ayan.keepup.domain.model.QuietHours
import com.ayan.keepup.domain.model.WrapNotice
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.AlertNotifier
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import com.ayan.keepup.domain.repository.GroupRepository
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.SyncRecordRepository
import com.ayan.keepup.domain.repository.WrapNotifier
import com.ayan.keepup.domain.repository.WrapScheduler
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// The Sunday wrap (Part C step 19): a Monday-to-Sunday recap that opens on Sunday at 6 pm, counts
// on until midnight, and then stays among the recaps as last week's.

/** When the weekly wrap opens, which weeks are listed, and when its job runs. Pure, JVM-tested. */
object WeeklyWrap {
    /** The wrap of a week opens on its Sunday at this hour (6 pm). */
    const val OPEN_HOUR = 18

    /** A last look at the groups late on Sunday (11:30 pm), so their totals are saved near the end. */
    private const val LATE_HOUR = 23
    private const val LATE_MINUTE = 30

    /** How many weeks the Recaps page lists (older weeks are in their months). */
    const val LISTED_WEEKS = 8

    /** Whether [monday]'s wrap can be opened at [now]: from its Sunday at 6 pm on. */
    fun isOpen(monday: LocalDate, now: LocalDateTime): Boolean = now >= monday.plusDays(6).atTime(OPEN_HOUR, 0)

    /**
     * The wrap that is new at [now] (its Monday): this week's from Sunday 6 pm, last week's all of
     * Monday; null on other days. Progress offers it and the notification announces it.
     */
    fun freshWeek(now: LocalDateTime): LocalDate? {
        val day = now.toLocalDate()
        return when {
            day.dayOfWeek == DayOfWeek.SUNDAY && now.hour >= OPEN_HOUR -> GroupWeeks.monday(day)
            day.dayOfWeek == DayOfWeek.MONDAY -> day.minusDays(7)
            else -> null
        }
    }

    /** The Mondays of the weeks the Recaps page lists, newest first: the open ones of the last [LISTED_WEEKS]. */
    fun listedWeeks(now: LocalDateTime): List<LocalDate> {
        val thisMonday = GroupWeeks.monday(now.toLocalDate())
        val newest = if (isOpen(thisMonday, now)) thisMonday else thisMonday.minusDays(7)
        return (0 until LISTED_WEEKS).map { newest.minusDays(7L * it) }
    }

    /** Saved group weeks older than this Monday are dropped (no longer listed). */
    fun oldestKept(today: LocalDate): LocalDate = GroupWeeks.monday(today).minusDays(7L * LISTED_WEEKS)

    /**
     * When the job should run next after [now]: this week's Sunday at 6 pm (the notification and a
     * look at the groups), its 11:30 pm (the groups again), or next Sunday's 6 pm. [noticeWaiting]:
     * quiet hours held the notification back, so also when they end, while that wrap is still new.
     */
    fun nextRun(now: LocalDateTime, quiet: QuietHours, noticeWaiting: Boolean): LocalDateTime {
        val sunday = GroupWeeks.monday(now.toLocalDate()).plusDays(6)
        val times = mutableListOf(
            sunday.atTime(OPEN_HOUR, 0),
            sunday.atTime(LATE_HOUR, LATE_MINUTE),
            sunday.plusDays(7).atTime(OPEN_HOUR, 0),
        )
        val fresh = freshWeek(now)
        if (noticeWaiting && fresh != null && quiet.on && quiet.fromMinutes != quiet.untilMinutes) {
            // The new wrap stays new until its Monday ends.
            val newUntil = fresh.plusDays(8).atStartOfDay()
            var end = now.toLocalDate().atStartOfDay().plusMinutes(quiet.untilMinutes.toLong())
            if (end <= now) end = end.plusDays(1)
            if (end < newUntil) times += end
        }
        return times.filter { it > now }.min()
    }
}

/**
 * A group's week saved for the wrap (step 19). While the week is going, the member lines are that
 * week. Afterwards a line still holding it updates it, a line already on a newer week keeps what was
 * saved, and nothing new is made: the members who moved on can't be known any more.
 */
object GroupWeekSnapshots {
    /**
     * [group]'s week of [monday] from its [members]' lines read at [nowMillis]. [mySeconds] is the
     * user's own week from this phone's synced sessions (what it publishes); [current] = the week is
     * still going. Null when there is nothing to save.
     */
    fun update(
        saved: GroupWeek?,
        group: Group,
        members: List<GroupMember>,
        uid: String,
        monday: LocalDate,
        mySeconds: Long,
        current: Boolean,
        nowMillis: Long,
    ): GroupWeek? {
        val week = GroupWeeks.number(monday)
        if (current) {
            // A line from an earlier week counts 0, as on the board. A line from a later week is a
            // friend whose Monday has begun (a time zone further east): they keep what was saved.
            val seconds = members.associate { line ->
                line.uid to when {
                    line.weekStart == week -> line.weekSeconds
                    line.weekStart > week -> saved?.seconds?.get(line.uid) ?: 0L
                    else -> 0L
                }
            } + (uid to mySeconds)
            return GroupWeek(group.id, group.name, week, uid, group.weeklyGoalHours, seconds, nowMillis)
        }
        saved ?: return null
        val stillThatWeek = members.filter { it.uid != uid && it.weekStart == week }.associate { it.uid to it.weekSeconds }
        // Members who left since keep their part; the goal stays the one that week had.
        return saved.copy(seconds = saved.seconds + stillThatWeek + (uid to mySeconds), savedAtMillis = nowMillis)
    }
}

/** The wrap notification's words (step 19). */
object WrapTexts {
    const val TITLE = "Your week in focus is ready"

    /** "12h 30m of focus · 18% more than the week before", or "· best day Thursday" with nothing to compare. */
    fun body(recap: Recap): String {
        val total = "${formatStudyTime(recap.totalSeconds)} of focus"
        val change = recap.changePercent
        val more = when {
            change == null -> recap.bestDay?.let { "best day ${it.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}" }
            change > 0 -> "$change% more than the week before"
            change < 0 -> "${-change}% less than the week before"
            else -> "as much as the week before"
        }
        return listOfNotNull(total, more).joinToString(" · ")
    }
}

/**
 * Saves the user's groups' week for the wrap (step 19) from one read of their member lines on the
 * server (the user's list, each group, its lines). Run by the wrap's job on Sunday evening and when
 * a wrap of this or last week is opened.
 */
@Singleton
class GroupWeekRecorder @Inject constructor(
    private val accounts: AccountRepository,
    private val groups: GroupRepository,
    private val records: SyncRecordRepository,
    private val memory: GroupMemoryRepository,
    private val time: TimeSource,
    private val log: AppLogger,
) {
    private val mutex = Mutex()

    /** Saves the week of [monday] for each group; how many were saved, or why nothing was read. */
    suspend fun refresh(monday: LocalDate, zone: ZoneId): GroupResult<Int> = mutex.withLock {
        val uid = accounts.account.value?.uid ?: return@withLock GroupResult.Ok(0)
        if (!groups.available) return@withLock GroupResult.Ok(0)
        val now = time.currentTimeMillis()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val current = GroupWeeks.monday(today) == monday
        val mine = when (val list = groups.myGroupsOnce(uid)) {
            is GroupResult.Ok -> list.value
            is GroupResult.Problem -> return@withLock list
        }
        val week = GroupWeeks.number(monday)
        val mySeconds = GroupWeeks.weekSeconds(records.records(uid), monday)
        val saved = memory.groupWeeks.first()
        val updated = mutableListOf<GroupWeek>()
        val unread = mutableSetOf<String>()
        for (group in mine) {
            val lines = when (val read = groups.membersOnce(group.id)) {
                is GroupResult.Ok -> read.value
                is GroupResult.Problem -> {
                    unread += group.id
                    continue
                }
            }
            val old = saved.firstOrNull { it.uid == uid && it.monday == week && it.groupId == group.id }
            GroupWeekSnapshots.update(old, group, lines, uid, monday, mySeconds, current, now)?.let(updated::add)
        }
        val updatedIds = updated.map { it.groupId }.toSet()
        // This week, a group the user has left drops out; a group that couldn't be read keeps its last save.
        val kept = saved.filterNot {
            it.uid == uid && it.monday == week && (it.groupId in updatedIds || (current && it.groupId !in unread))
        }
        val oldest = GroupWeeks.number(WeeklyWrap.oldestKept(today))
        memory.setGroupWeeks((kept + updated).filter { it.monday >= oldest })
        log.info(TAG, "saved the week of ${updated.size} groups (${if (current) "this week" else "a past week"})")
        GroupResult.Ok(updated.size)
    }

    private companion object {
        const val TAG = "KeepupWrap"
    }
}

/**
 * The wrap's job (step 19), run by WorkManager at [WeeklyWrap.nextRun]'s times: saves the groups'
 * week, shows the notification once per week (if Android allows it, it's switched on, it isn't
 * quiet hours and the week had focus), then asks for the next run. Says what it did, for the log.
 */
@Singleton
class WeeklyWrapRun @Inject constructor(
    private val settings: SettingsRepository,
    private val sessions: SessionRepository,
    private val calculator: RecapCalculator,
    private val recorder: GroupWeekRecorder,
    private val permission: AlertNotifier,
    private val notifier: WrapNotifier,
    private val scheduler: WrapScheduler,
    private val time: TimeSource,
) {
    suspend fun run(zone: ZoneId = ZoneId.systemDefault()): String {
        val nowMillis = time.currentTimeMillis()
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDateTime()
        val said = mutableListOf<String>()
        var waiting = false
        val fresh = WeeklyWrap.freshWeek(now)
        if (fresh == null) {
            said += "no new wrap now"
        } else {
            said += when (val saved = recorder.refresh(fresh, zone)) {
                is GroupResult.Ok -> "${saved.value} groups saved"
                is GroupResult.Problem -> "groups not read (${saved.problem.name.lowercase()})"
            }
            val s = settings.settings.first()
            val week = GroupWeeks.number(fresh)
            permission.refresh()
            said += when {
                s.wrapNotifiedWeek == week || s.wrapSeenWeek == week -> "already announced"
                !s.weeklyWrapAlert -> "notification off"
                !permission.permitted.value.allowed -> "notifications not allowed"
                s.quietHours.contains(now.hour * 60 + now.minute) -> {
                    waiting = true
                    "quiet hours"
                }
                else -> {
                    val history = sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses).first()
                    val recap = calculator.of(history, RecapPeriod.Week(fresh), now.toLocalDate(), zone)
                    if (recap == null) {
                        "no focus that week"
                    } else {
                        notifier.show(WrapNotice(week, WrapTexts.TITLE, WrapTexts.body(recap)))
                        settings.setWrapNotifiedWeek(week)
                        "notification shown"
                    }
                }
            }
        }
        val quiet = settings.settings.first().quietHours
        val next = WeeklyWrap.nextRun(now, quiet, waiting)
        scheduler.next(Duration.between(now, next).toMillis())
        return "${said.joinToString("; ")}; next run $next"
    }
}

/**
 * Keeps the wrap's job while it has something to do (step 19): the notification is on and Android
 * allows it, or the user is in a study group (its week is saved on Sunday evening).
 */
@Singleton
class WeeklyWrapSchedule @Inject constructor(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val memory: GroupMemoryRepository,
    private val permission: AlertNotifier,
    private val scheduler: WrapScheduler,
    private val time: TimeSource,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(
                accounts.account.map { it?.uid }.distinctUntilChanged(),
                settings.settings.map { it.weeklyWrapAlert }.distinctUntilChanged(),
                memory.alertMarks,
                permission.permitted,
            ) { uid, alertOn, marks, allowed ->
                val inAGroup = uid != null && marks?.uid == uid && marks.groups.isNotEmpty()
                (alertOn && allowed.allowed) || inAGroup
            }
                .distinctUntilChanged()
                .collect { wanted ->
                    val zone = ZoneId.systemDefault()
                    val now = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDateTime()
                    val first = WeeklyWrap.nextRun(now, settings.settings.first().quietHours, noticeWaiting = false)
                    scheduler.schedule(wanted, Duration.between(now, first).toMillis())
                }
        }
    }
}
