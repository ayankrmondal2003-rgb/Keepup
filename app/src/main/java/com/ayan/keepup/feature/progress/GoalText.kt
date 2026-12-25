package com.ayan.keepup.feature.progress

import com.ayan.keepup.core.util.formatGoal
import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.usecase.GoalProgress
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * The words of the goals on Productivity and the goal page (Phase 4 T7; not in Figma),
 * as plain functions so they are unit-tested.
 */

/** One goal on Productivity. */
data class GoalRowUi(
    val id: Long,
    /** "All focus · this week", "physics · this month". */
    val title: String,
    /** "14h 20m of 20h". */
    val amount: String,
    /** The two parts of [amount]: "14h 20m" and "20h". */
    val done: String,
    val target: String,
    /** "5h 40m to go · 4 days left" or "Goal reached". */
    val status: String,
    val fraction: Float,
    val reached: Boolean,
)

/** "this week", "this month", "this year". */
fun periodPhrase(period: GoalPeriod): String = when (period) {
    GoalPeriod.WEEK -> "this week"
    GoalPeriod.MONTH -> "this month"
    GoalPeriod.YEAR -> "this year"
}

/** The category as stored ("physics"), or "All focus" for an overall goal. */
fun goalCategoryLabel(category: String?): String = category?.trim()?.ifEmpty { null } ?: "All focus"

/** "All focus · this week". */
fun goalTitle(goal: Goal): String = "${goalCategoryLabel(goal.category)} · ${periodPhrase(goal.period)}"

/** "14h 20m of 20h". */
fun goalAmount(seconds: Long, targetMinutes: Int): String = "${formatStudyTime(seconds)} of ${formatGoal(targetMinutes)}"

/** "5h 40m to go · 4 days left", "… · last day", or "Goal reached". */
fun goalStatus(progress: GoalProgress, today: LocalDate): String {
    if (progress.reached) return "Goal reached"
    val daysLeft = ChronoUnit.DAYS.between(today, progress.lastDay).toInt() + 1
    val days = if (daysLeft <= 1) "last day" else "$daysLeft days left"
    return "${formatStudyTime(progress.targetSeconds - progress.seconds)} to go · $days"
}

fun goalRow(progress: GoalProgress, today: LocalDate): GoalRowUi = GoalRowUi(
    id = progress.goal.id,
    title = goalTitle(progress.goal),
    amount = goalAmount(progress.seconds, progress.goal.targetMinutes),
    done = formatStudyTime(progress.seconds),
    target = formatGoal(progress.goal.targetMinutes),
    status = goalStatus(progress, today),
    fraction = progress.fraction,
    reached = progress.reached,
)

/** Goals in a steady order: week, month, year; all focus before a category; then by category. */
fun sortedGoals(goals: List<Goal>): List<Goal> =
    goals.sortedWith(compareBy<Goal> { it.period.ordinal }.thenBy { it.category != null }.thenBy { it.category?.lowercase() })

/**
 * The goal page's line under the hours: "About 2h 51m a day · 3h 20m so far" ([days] = days in
 * the period; [soFarSeconds] = this period's time for the chosen category).
 */
fun goalPaceLine(hours: Int, days: Int, soFarSeconds: Long): String {
    val perDay = hours * 3600L / days.coerceAtLeast(1)
    return "About ${formatStudyTime(perDay)} a day · ${formatStudyTime(soFarSeconds)} so far"
}
