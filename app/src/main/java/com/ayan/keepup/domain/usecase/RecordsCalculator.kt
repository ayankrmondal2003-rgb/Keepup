package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/**
 * Personal records (Phase 4 T1, shown in T6). Ties keep the earlier holder: a record is only
 * "new" when it is beaten. Only sessions with at least a minute of focus take part.
 */
data class Records(
    val longestSession: SessionRecord? = null,
    val bestDay: DayRecord? = null,
    /** Week = Monday..Sunday; [DayRecord.date] is its Monday. */
    val bestWeek: DayRecord? = null,
    val longestStreak: Int = 0,
    val earliestStart: StartRecord? = null,
    val mostSessionsInWeek: CountRecord? = null,
)

data class SessionRecord(val sessionId: Long, val seconds: Long)
data class DayRecord(val date: LocalDate, val seconds: Long)
data class StartRecord(val sessionId: Long, val time: LocalTime)
data class CountRecord(val weekStart: LocalDate, val count: Int)

/** Which record a session just set: a key for [com.ayan.keepup.data.db.AchievementEntity]. */
enum class RecordKind(val key: String) {
    LONGEST_SESSION("record_longest_session"),
    BEST_DAY("record_best_day"),
    BEST_WEEK("record_best_week"),
    LONGEST_STREAK("record_longest_streak"),
    EARLIEST_START("record_earliest_start"),
    MOST_SESSIONS_IN_WEEK("record_most_sessions_week"),
}

class RecordsCalculator @Inject constructor(private val streaks: StreakCalculator) {

    fun records(sessions: List<ProductivitySession>, zone: ZoneId, frozen: Set<LocalDate> = emptySet()): Records {
        val counted = sessions.filter { it.creditedSeconds >= MIN_SECONDS }.sortedBy { it.startTimeMillis }
        if (counted.isEmpty()) return Records()
        val byDay = DailyCredit.byDay(counted, zone)
        fun monday(day: LocalDate) = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val byWeek = byDay.entries.groupBy({ monday(it.key) }, { it.value }).mapValues { it.value.sum() }
        val startsByWeek = counted.groupingBy { monday(day(it, zone)) }.eachCount()

        return Records(
            longestSession = counted.firstMax { it.creditedSeconds }?.let { SessionRecord(it.id, it.creditedSeconds) },
            bestDay = byDay.entries.sortedBy { it.key }.firstMax { it.value }?.let { DayRecord(it.key, it.value) },
            bestWeek = byWeek.entries.sortedBy { it.key }.firstMax { it.value }?.let { DayRecord(it.key, it.value) },
            longestStreak = streaks.longestStreak(byDay, frozen),
            earliestStart = counted.firstMax { -secondsIntoFocusDay(timeOfDay(it, zone)) }
                ?.let { StartRecord(it.id, timeOfDay(it, zone)) },
            mostSessionsInWeek = startsByWeek.entries.sortedBy { it.key }.firstMax { it.value.toLong() }
                ?.let { CountRecord(it.key, it.value) },
        )
    }

    /**
     * Records [after] beats compared with [before] (the history without the newest session).
     * Nothing counts as a new record when there was no earlier value (the very first session).
     */
    fun newRecords(before: Records, after: Records): List<RecordKind> = buildList {
        fun beat(old: Long?, new: Long?) = old != null && new != null && new > old
        if (beat(before.longestSession?.seconds, after.longestSession?.seconds)) add(RecordKind.LONGEST_SESSION)
        if (beat(before.bestDay?.seconds, after.bestDay?.seconds)) add(RecordKind.BEST_DAY)
        if (beat(before.bestWeek?.seconds, after.bestWeek?.seconds)) add(RecordKind.BEST_WEEK)
        if (before.longestStreak > 1 && after.longestStreak > before.longestStreak) add(RecordKind.LONGEST_STREAK)
        if (beat(before.earliestStart?.time?.let { -secondsIntoFocusDay(it) }, after.earliestStart?.time?.let { -secondsIntoFocusDay(it) })) {
            add(RecordKind.EARLIEST_START)
        }
        if (beat(before.mostSessionsInWeek?.count?.toLong(), after.mostSessionsInWeek?.count?.toLong())) add(RecordKind.MOST_SESSIONS_IN_WEEK)
    }

    private fun day(s: ProductivitySession, zone: ZoneId) = Instant.ofEpochMilli(s.startTimeMillis).atZone(zone).toLocalDate()
    private fun timeOfDay(s: ProductivitySession, zone: ZoneId) =
        Instant.ofEpochMilli(s.startTimeMillis).atZone(zone).toLocalTime().withNano(0)

    /**
     * How far into the focus day a start time is, for "Earliest start". The focus day begins at
     * [FOCUS_DAY_STARTS] (where [SessionTitler] switches from "Late Night" to "Morning"), so
     * 5:00 am is the earliest possible start and 4:59 am the latest: a 2 am start is late
     * night, not early (owner, 23 Dec 2026).
     */
    private fun secondsIntoFocusDay(time: LocalTime): Long =
        Math.floorMod(time.toSecondOfDay() - FOCUS_DAY_STARTS.toSecondOfDay(), SECONDS_PER_DAY).toLong()

    /** The first element with the largest value (so ties keep the earlier one). */
    private fun <T> List<T>.firstMax(value: (T) -> Long): T? {
        var best: T? = null
        var bestValue = Long.MIN_VALUE
        for (item in this) {
            val v = value(item)
            if (v > bestValue) { best = item; bestValue = v }
        }
        return best
    }

    private companion object {
        const val MIN_SECONDS = StreakCalculator.MIN_SECONDS_FOR_A_DAY
        val FOCUS_DAY_STARTS: LocalTime = LocalTime.of(5, 0)
        const val SECONDS_PER_DAY = 24 * 60 * 60
    }
}
