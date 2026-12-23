package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.repository.GoalRepository
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Whether two goals count the same time: the same period and category (case and spaces ignored). */
fun Goal.sameScope(other: Goal): Boolean =
    period == other.period && category?.trim()?.lowercase(Locale.ENGLISH) == other.category?.trim()?.lowercase(Locale.ENGLISH)

/**
 * Saves a goal (Phase 4 T7). There is one goal per period and category: a goal that counts the
 * same time as another one replaces it, so "20h a week" and "30h a week" never both show.
 */
class SaveGoal @Inject constructor(private val goals: GoalRepository) {
    suspend operator fun invoke(goal: Goal): Long {
        val clean = goal.copy(category = goal.category?.trim()?.ifEmpty { null })
        goals.observeGoals().first()
            .filter { it.id != clean.id && it.sameScope(clean) }
            .forEach { goals.delete(it.id) }
        return goals.save(clean)
    }
}

/** The hours a goal can be set to, per period (the goal page's − / + buttons). */
object GoalTargets {
    /** Step, lowest, highest and the starting value, in hours. */
    data class Range(val stepHours: Int, val minHours: Int, val maxHours: Int, val defaultHours: Int)

    fun of(period: GoalPeriod): Range = when (period) {
        GoalPeriod.WEEK -> Range(stepHours = 1, minHours = 1, maxHours = 100, defaultHours = 10)
        GoalPeriod.MONTH -> Range(stepHours = 5, minHours = 5, maxHours = 400, defaultHours = 40)
        GoalPeriod.YEAR -> Range(stepHours = 25, minHours = 25, maxHours = 4000, defaultHours = 500)
    }

    /** One step up or down, kept in range and on the step grid. */
    fun step(period: GoalPeriod, hours: Int, up: Boolean): Int {
        val r = of(period)
        val onGrid = (hours / r.stepHours) * r.stepHours
        val next = if (up) onGrid + r.stepHours else if (onGrid == hours) hours - r.stepHours else onGrid
        return next.coerceIn(r.minHours, r.maxHours)
    }

    /** Hours kept when the period changes: scaled through a year (52 weeks, 12 months), then fitted to the new steps. */
    fun convert(hours: Int, from: GoalPeriod, to: GoalPeriod): Int {
        if (from == to) return hours
        val perYear = hours * when (from) { GoalPeriod.WEEK -> 52.0; GoalPeriod.MONTH -> 12.0; GoalPeriod.YEAR -> 1.0 }
        val scaled = perYear / when (to) { GoalPeriod.WEEK -> 52.0; GoalPeriod.MONTH -> 12.0; GoalPeriod.YEAR -> 1.0 }
        val r = of(to)
        val rounded = (Math.round(scaled / r.stepHours) * r.stepHours).toInt()
        return rounded.coerceIn(r.minHours, r.maxHours)
    }
}
