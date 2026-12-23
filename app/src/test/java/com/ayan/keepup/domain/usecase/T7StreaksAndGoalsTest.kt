package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.usecase.Tier1Fixtures.session
import com.ayan.keepup.domain.usecase.Tier1Fixtures.zone
import com.ayan.keepup.testing.FakeGoalRepository
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4 T7: the streak card's state (weekly streak, freeze offer) and goals. */
class StreakStatusTest {
    private val calc = StreakStatusCalculator(StreakCalculator())
    private val monday = LocalDate.of(2026, 12, 21)
    private val wednesday = monday.plusDays(2)

    private fun studied(vararg days: LocalDate) = days.associateWith { 3600L }

    @Test
    fun `a missed yesterday after a 3-day run offers the month's freeze`() {
        // Sat 19, Sun 20, Mon 21 studied; Tue 22 missed; Wednesday morning, nothing yet.
        val byDay = studied(monday.minusDays(2), monday.minusDays(1), monday)
        val status = calc.of(byDay, wednesday, frozen = emptySet(), weeklyTarget = 3)
        assertEquals(0, status.days)
        assertEquals(FreezeOffer(monday.plusDays(1), 3), status.freezeOffer)
        assertNull(status.freezeUsedThisMonth)
        assertEquals(1, status.daysThisWeek)
        assertEquals(0, status.weeks) // last week had only 2 focus days
        assertEquals(5, status.daysStillPossible) // Wednesday to Sunday

        // Using it: the streak is back (the frozen day adds nothing) and the offer is gone.
        val saved = calc.of(byDay, wednesday, frozen = setOf(monday.plusDays(1)), weeklyTarget = 3)
        assertEquals(3, saved.days)
        assertNull(saved.freezeOffer)
        assertEquals(monday.plusDays(1), saved.freezeUsedThisMonth)
    }

    @Test
    fun `no offer for a single day, after two missed days, or with the month's freeze used`() {
        assertNull(calc.of(studied(monday), wednesday, emptySet(), 3).freezeOffer)
        assertNull(calc.of(studied(monday.minusDays(2), monday.minusDays(1)), wednesday, emptySet(), 3).freezeOffer)
        val usedEarlier = setOf(LocalDate.of(2026, 12, 3))
        assertNull(calc.of(studied(monday.minusDays(1), monday), wednesday, usedEarlier, 3).freezeOffer)
        // Last month's freeze doesn't count as this month's.
        assertNull(calc.of(studied(monday), wednesday, setOf(LocalDate.of(2026, 11, 30)), 3).freezeUsedThisMonth)
    }

    @Test
    fun `the weekly streak counts weeks that met the target`() {
        val lastWeek = monday.minusWeeks(1)
        val byDay = studied(lastWeek, lastWeek.plusDays(2), lastWeek.plusDays(4), monday, monday.plusDays(1), wednesday)
        val status = calc.of(byDay, wednesday, emptySet(), weeklyTarget = 3)
        assertEquals(2, status.weeks)
        assertEquals(3, status.daysThisWeek)
        assertEquals(4, status.daysStillPossible) // today already counts
        // With a target of 4 neither week is met yet.
        assertEquals(0, calc.of(byDay, wednesday, emptySet(), weeklyTarget = 4).weeks)
    }
}

class FreezesAcrossTheAppTest {
    private val streaks = StreakCalculator()
    private val d = LocalDate.of(2026, 12, 14) // Monday

    @Test
    fun `Productivity's current streak and the trophy case's longest streak use freezes`() {
        val sessions = listOf(session(1, d, 9, 30), session(2, d.plusDays(2), 9, 30))
        val frozen = setOf(d.plusDays(1))
        val calc = ProductivityCalculator(streaks)
        assertEquals(1, calc.summarize(sessions, ProductivityRange.WEEK, d.plusDays(2), zone).currentStreak)
        assertEquals(2, calc.summarize(sessions, ProductivityRange.WEEK, d.plusDays(2), zone, frozen).currentStreak)

        val trophyCase = TrophyCase(MilestoneDetector(streaks), RecordsCalculator(streaks), streaks)
        val row = { f: Set<LocalDate> -> trophyCase.of(sessions, d.plusDays(2), zone, f).records.first { it.kind == RecordKind.LONGEST_STREAK }.value }
        assertEquals("1 day", row(emptySet()))
        assertEquals("2 days", row(frozen))
    }

    @Test
    fun `a freeze in the middle of a run still reaches the 7-day streak`() {
        // Days 0-2 and 4-7 studied (7 days), day 3 frozen.
        val days = listOf(0L, 1L, 2L, 4L, 5L, 6L, 7L)
        val all = days.mapIndexed { i, offset -> session(10L + i, d.plusDays(offset), 9, 20) }
        val finder = SessionMilestones(MilestoneDetector(streaks), RecordsCalculator(streaks), streaks)
        assertFalse(finder.of(all.last(), all, zone).any { it.key == Milestone.STREAK_7.key })
        assertTrue(finder.of(all.last(), all, zone, frozen = setOf(d.plusDays(3))).any { it.key == Milestone.STREAK_7.key })
    }
}

class GoalsTest {
    @Test
    fun `one goal per period and category, case and spaces ignored`() = runTest {
        val repo = FakeGoalRepository()
        val save = SaveGoal(repo)
        save(Goal(period = GoalPeriod.WEEK, targetMinutes = 20 * 60))
        save(Goal(period = GoalPeriod.WEEK, category = "Study", targetMinutes = 10 * 60))
        save(Goal(period = GoalPeriod.WEEK, targetMinutes = 30 * 60)) // replaces the first
        save(Goal(period = GoalPeriod.WEEK, category = "  study ", targetMinutes = 12 * 60)) // replaces "Study"
        save(Goal(period = GoalPeriod.MONTH, category = "  ", targetMinutes = 40 * 60)) // blank = all focus
        val goals = repo.goals.value.sortedBy { it.id }
        assertEquals(
            listOf(Triple(GoalPeriod.WEEK, null, 30 * 60), Triple(GoalPeriod.WEEK, "study", 12 * 60), Triple(GoalPeriod.MONTH, null, 40 * 60)),
            goals.map { Triple(it.period, it.category, it.targetMinutes) },
        )
    }

    @Test
    fun `changing a goal into another one's scope replaces that one`() = runTest {
        val repo = FakeGoalRepository()
        val save = SaveGoal(repo)
        val a = save(Goal(period = GoalPeriod.WEEK, targetMinutes = 20 * 60))
        val b = save(Goal(period = GoalPeriod.MONTH, targetMinutes = 40 * 60))
        save(Goal(id = a, period = GoalPeriod.MONTH, targetMinutes = 60 * 60))
        assertEquals(listOf(a), repo.goals.value.map { it.id })
        assertFalse(repo.goals.value.any { it.id == b })
        assertEquals(60 * 60, repo.goals.value.single().targetMinutes)
    }

    @Test
    fun `hours step on the period's grid and stay in range`() {
        assertEquals(11, GoalTargets.step(GoalPeriod.WEEK, 10, up = true))
        assertEquals(9, GoalTargets.step(GoalPeriod.WEEK, 10, up = false))
        assertEquals(1, GoalTargets.step(GoalPeriod.WEEK, 1, up = false))
        assertEquals(45, GoalTargets.step(GoalPeriod.MONTH, 40, up = true))
        assertEquals(45, GoalTargets.step(GoalPeriod.MONTH, 42, up = true))
        assertEquals(40, GoalTargets.step(GoalPeriod.MONTH, 42, up = false))
        assertEquals(4000, GoalTargets.step(GoalPeriod.YEAR, 4000, up = true))
    }

    @Test
    fun `a new period keeps about the same amount of focus`() {
        assertEquals(85, GoalTargets.convert(20, GoalPeriod.WEEK, GoalPeriod.MONTH))
        assertEquals(20, GoalTargets.convert(85, GoalPeriod.MONTH, GoalPeriod.WEEK))
        assertEquals(525, GoalTargets.convert(10, GoalPeriod.WEEK, GoalPeriod.YEAR))
        assertEquals(1, GoalTargets.convert(25, GoalPeriod.YEAR, GoalPeriod.WEEK)) // never below the lowest
        assertEquals(10, GoalTargets.convert(10, GoalPeriod.WEEK, GoalPeriod.WEEK))
    }
}
