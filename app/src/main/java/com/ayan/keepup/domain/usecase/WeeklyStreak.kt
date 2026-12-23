package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.UserSettings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Weeks in a row (Mon–Sun) with at least [targetDays] focus days (≥1 min), Phase 4 T7. Rest days
 * don't break it. The current week counts once it reaches the target; until then counting
 * starts from last week, so Monday morning doesn't show a broken streak. Target: default 3
 * (owner's answer 3), changeable in Settings.
 */
object WeeklyStreak {
    const val DEFAULT_TARGET_DAYS = UserSettings.DEFAULT_WEEKLY_STREAK_TARGET

    fun current(creditedSecondsByDay: Map<LocalDate, Long>, today: LocalDate, targetDays: Int = DEFAULT_TARGET_DAYS): Int {
        fun met(monday: LocalDate) = (0L..6L).count { (creditedSecondsByDay[monday.plusDays(it)] ?: 0) >= StreakCalculator.MIN_SECONDS_FOR_A_DAY } >= targetDays
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        var monday = if (met(thisMonday)) thisMonday else thisMonday.minusWeeks(1)
        var weeks = 0
        while (met(monday)) {
            weeks++
            monday = monday.minusWeeks(1)
        }
        return weeks
    }

    /** Focus days so far this week, for "2 / 3 days this week". */
    fun daysThisWeek(creditedSecondsByDay: Map<LocalDate, Long>, today: LocalDate): Int {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L..6L).count { (creditedSecondsByDay[monday.plusDays(it)] ?: 0) >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
    }
}
