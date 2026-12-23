package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.model.ProductivitySession
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** A goal's state for the current period: "14h 20m of 20h", [fraction] capped at 1. */
data class GoalProgress(val goal: Goal, val seconds: Long, val firstDay: LocalDate, val lastDay: LocalDate) {
    val targetSeconds: Long get() = goal.targetMinutes * 60L
    val fraction: Float get() = if (targetSeconds <= 0) 1f else (seconds.toFloat() / targetSeconds).coerceAtMost(1f)
    val reached: Boolean get() = seconds >= targetSeconds
}

/**
 * Focus time in the current week (Mon–Sun) / month / year, overall or for one category
 * (Phase 4 T7 goals, T9 recaps). Days via [DailyCredit] (a session over midnight is split).
 */
object PeriodTotals {

    fun range(period: GoalPeriod, today: LocalDate): ClosedRange<LocalDate> = when (period) {
        GoalPeriod.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it..it.plusDays(6) }
        GoalPeriod.MONTH -> today.withDayOfMonth(1)..today.with(TemporalAdjusters.lastDayOfMonth())
        GoalPeriod.YEAR -> today.withDayOfYear(1)..today.with(TemporalAdjusters.lastDayOfYear())
    }

    /** Seconds in [range]; [category] is matched ignoring case and surrounding spaces. */
    fun total(sessions: List<ProductivitySession>, range: ClosedRange<LocalDate>, zone: ZoneId, category: String? = null): Long =
        sessions.asSequence()
            .filter { category == null || it.subject.trim().equals(category.trim(), ignoreCase = true) }
            .sumOf { s -> DailyCredit.split(s, zone).filterKeys { it in range }.values.sum() }

    fun progress(goal: Goal, sessions: List<ProductivitySession>, today: LocalDate, zone: ZoneId): GoalProgress {
        val range = range(goal.period, today)
        return GoalProgress(goal, total(sessions, range, zone, goal.category), range.start, range.endInclusive)
    }
}
