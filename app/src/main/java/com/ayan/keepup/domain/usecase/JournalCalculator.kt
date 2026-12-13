package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/**
 * The numbers on the Journal screen, worked out from the counted sessions.
 * Weeks always run Monday to Sunday. Time is put on days with [DailyCredit].
 */
data class JournalSummary(
    /** All credited time ever ("128 hours of showing up"). */
    val totalSeconds: Long,
    /** Monday of the current week. */
    val weekStart: LocalDate,
    /** Credited seconds for Monday … Sunday of this week (7 entries). */
    val weekDaySeconds: List<Long>,
    /** 0 = Monday … 6 = Sunday. */
    val todayIndex: Int,
    val weekSeconds: Long,
    /** This week's total divided by the days so far (Monday up to and including today). */
    val dailyAverageSeconds: Long,
    /** The longest single session ever. */
    val longestSessionSeconds: Long,
    /**
     * This week so far minus last week over the same days (e.g. Mon–Wed vs last Mon–Wed).
     * Null when there's no history from before this week to compare with.
     */
    val vsLastWeekSeconds: Long?,
    val month: YearMonth,
    /** Credited seconds for day 1 … today of the current month. */
    val monthDaySeconds: List<Long>,
    /** Days this month (up to today) with at least [StreakCalculator.MIN_SECONDS_FOR_A_DAY]. */
    val studiedDaysThisMonth: Int,
    /** This week's time per subject, most first; subjects under a minute are left out. */
    val subjectsThisWeek: List<Pair<String, Long>>,
)

class JournalCalculator @Inject constructor() {

    /** Returns null when there are no sessions at all (the Journal shows its empty state). */
    fun summarize(sessions: List<ProductivitySession>, today: LocalDate, zone: ZoneId): JournalSummary? {
        if (sessions.isEmpty()) return null
        val byDay = DailyCredit.byDay(sessions, zone)
        fun on(day: LocalDate) = byDay[day] ?: 0L

        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val todayIndex = today.dayOfWeek.value - 1 // Monday = 0
        // Days after today stay empty (they can only have time if the phone's clock was changed).
        val week = (0..6).map { if (it > todayIndex) 0L else on(monday.plusDays(it.toLong())) }
        val weekSeconds = week.sum()

        val lastMonday = monday.minusWeeks(1)
        val hasEarlierHistory = byDay.keys.any { it < monday }
        val lastWeekSamePart = (0..todayIndex).sumOf { on(lastMonday.plusDays(it.toLong())) }

        val month = YearMonth.from(today)
        val monthDays = (1..today.dayOfMonth).map { on(month.atDay(it)) }

        val subjects = mutableMapOf<String, Long>()
        sessions.forEach { s ->
            DailyCredit.split(s, zone).forEach { (day, seconds) ->
                if (day >= monday && day <= today) subjects.merge(s.subject, seconds, Long::plus)
            }
        }

        return JournalSummary(
            totalSeconds = sessions.sumOf { it.creditedSeconds },
            weekStart = monday,
            weekDaySeconds = week,
            todayIndex = todayIndex,
            weekSeconds = weekSeconds,
            dailyAverageSeconds = weekSeconds / (todayIndex + 1),
            longestSessionSeconds = sessions.maxOf { it.creditedSeconds },
            vsLastWeekSeconds = if (hasEarlierHistory) weekSeconds - lastWeekSamePart else null,
            month = month,
            monthDaySeconds = monthDays,
            studiedDaysThisMonth = monthDays.count { it >= StreakCalculator.MIN_SECONDS_FOR_A_DAY },
            subjectsThisWeek = subjects.filterValues { it >= 60 }.toList().sortedByDescending { it.second },
        )
    }

    companion object {
        /**
         * How strongly a calendar day is coloured: 0 = nothing (under a minute),
         * 1 = under an hour, 2 = under three hours, 3 = three hours or more.
         */
        fun intensity(seconds: Long): Int = when {
            seconds < StreakCalculator.MIN_SECONDS_FOR_A_DAY -> 0
            seconds < 3_600 -> 1
            seconds < 3 * 3_600 -> 2
            else -> 3
        }
    }
}
