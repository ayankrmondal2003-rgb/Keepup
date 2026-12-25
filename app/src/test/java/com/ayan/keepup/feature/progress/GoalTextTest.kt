package com.ayan.keepup.feature.progress

import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.usecase.GoalProgress
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Phase 4 T7: the goals' words on Productivity and the goal page. */
class GoalTextTest {
    private val wednesday = LocalDate.of(2026, 12, 23)
    private val weekGoal = Goal(id = 1, period = GoalPeriod.WEEK, category = null, targetMinutes = 20 * 60)

    private fun progress(goal: Goal, seconds: Long, last: LocalDate) = GoalProgress(goal, seconds, last.minusDays(6), last)

    @Test
    fun `a goal on its way`() {
        val row = goalRow(progress(weekGoal, 14 * 3600L + 20 * 60, wednesday.plusDays(4)), wednesday)
        assertEquals("All focus · this week", row.title)
        assertEquals("14h 20m of 20h", row.amount)
        assertEquals("14h 20m", row.done)
        assertEquals("20h", row.target)
        assertEquals("5h 40m to go · 5 days left", row.status)
        assertEquals(0.7166f, row.fraction, 0.001f)
    }

    @Test
    fun `the last day, a reached goal, and a category`() {
        assertEquals("30m to go · last day", goalStatus(progress(weekGoal, 19 * 3600L + 30 * 60, wednesday), wednesday))
        val reached = goalRow(progress(weekGoal, 21 * 3600L, wednesday.plusDays(4)), wednesday)
        assertEquals("Goal reached", reached.status)
        assertEquals(1f, reached.fraction)
        val physics = Goal(id = 2, period = GoalPeriod.MONTH, category = "physics", targetMinutes = 40 * 60 + 30)
        assertEquals("physics · this month", goalTitle(physics))
        assertEquals("0m of 40h 30m", goalAmount(0, physics.targetMinutes))
        assertEquals("All focus", goalCategoryLabel("  "))
    }

    @Test
    fun `goals keep a steady order`() {
        val goals = listOf(
            Goal(1, GoalPeriod.YEAR, null, 500 * 60),
            Goal(2, GoalPeriod.WEEK, "reading", 5 * 60),
            Goal(3, GoalPeriod.WEEK, null, 20 * 60),
            Goal(4, GoalPeriod.WEEK, "Deep work", 8 * 60),
            Goal(5, GoalPeriod.MONTH, null, 80 * 60),
        )
        assertEquals(listOf(3L, 4L, 2L, 5L, 1L), sortedGoals(goals).map { it.id })
    }

    @Test
    fun `the goal page's pace line`() {
        assertEquals("About 2h 51m a day · 3h 20m so far", goalPaceLine(20, 7, 3 * 3600L + 20 * 60))
        assertEquals("About 1h 17m a day · 0m so far", goalPaceLine(40, 31, 0))
    }
}

/** Phase 4 T8: "When you focus best". */
class FocusBestTextTest {
    @Test
    fun `hours and windows`() {
        assertEquals("12 am", hourLabel(0))
        assertEquals("12 pm", hourLabel(12))
        assertEquals("5 pm", hourLabel(17))
        assertEquals("5–7 pm", hourWindow(17, 2))
        assertEquals("11 am–1 pm", hourWindow(11, 2))
        assertEquals("10 am–12 pm", hourWindow(10, 2))
        assertEquals("11 pm–1 am", hourWindow(23, 2))
        assertEquals("10 pm–12 am", hourWindow(22, 2))
        assertEquals("12–2 am", hourWindow(0, 2))
        assertEquals("11 pm–12 am", hourWindow(23, 1))
        assertEquals("Most focus on Mondays, 5–7 pm", heatmapCaption(java.time.DayOfWeek.MONDAY, 17, 2))
        assertEquals("Fridays", weekdayPlural(java.time.DayOfWeek.FRIDAY))
    }

    @Test
    fun `the grid's levels and caption`() {
        val monday = LocalDate.of(2026, 12, 21)
        val zone = java.time.ZoneOffset.UTC
        val start = monday.atTime(17, 0).toInstant(zone).toEpochMilli()
        val session = com.ayan.keepup.domain.model.ProductivitySession(
            subject = "Study", startTimeMillis = start, endTimeMillis = start + 3_600_000, creditedSeconds = 3600,
        )
        val map = com.ayan.keepup.domain.usecase.FocusHeatmapCalculator.of(listOf(session), monday, monday.plusDays(6), zone)
        val ui = map.toUi()!!
        assertEquals(168, ui.levels.size)
        assertEquals(4, ui.levels[17])
        assertEquals(167, ui.levels.count { it == 0 })
        assertEquals("Most focus on Mondays, 5–6 pm", ui.caption) // one hour: the next one is empty
        assertEquals("Mondays", ui.day)
        assertEquals("5–6 pm", ui.window)
        assertEquals(null, com.ayan.keepup.domain.usecase.FocusHeatmapCalculator.of(emptyList(), monday, monday, zone).toUi())
    }
}
