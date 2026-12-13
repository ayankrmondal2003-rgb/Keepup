package com.ayan.keepup.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val calculator = StreakCalculator()
    private val today = LocalDate.of(2026, 12, 12)

    /** Days studied, given as "days ago" → credited seconds. */
    private fun days(vararg daysAgo: Pair<Long, Long>) = daysAgo.associate { (ago, seconds) -> today.minusDays(ago) to seconds }

    @Test
    fun `never studied is zero`() {
        assertEquals(0, calculator.currentStreak(emptyMap(), today))
    }

    @Test
    fun `studied only today is one`() {
        assertEquals(1, calculator.currentStreak(days(0L to 3600L), today))
    }

    @Test
    fun `seven days in a row including today`() {
        val history = (0L..6L).associate { today.minusDays(it) to 1800L }
        assertEquals(7, calculator.currentStreak(history, today))
    }

    @Test
    fun `not studied yet today keeps yesterday's streak`() {
        assertEquals(3, calculator.currentStreak(days(1L to 600L, 2L to 600L, 3L to 600L), today))
    }

    @Test
    fun `a missed day ends the streak`() {
        assertEquals(2, calculator.currentStreak(days(0L to 600L, 1L to 600L, 3L to 600L, 4L to 600L), today))
    }

    @Test
    fun `yesterday missed and nothing today is zero`() {
        assertEquals(0, calculator.currentStreak(days(2L to 600L, 3L to 600L), today))
    }

    @Test
    fun `less than a minute doesn't count as a day`() {
        assertEquals(1, calculator.currentStreak(days(0L to 59L, 1L to 60L, 2L to 30L), today))
    }

    @Test
    fun `streak runs across a month boundary`() {
        val firstOfMonth = LocalDate.of(2026, 12, 1)
        val history = mapOf(firstOfMonth to 600L, firstOfMonth.minusDays(1) to 600L)
        assertEquals(2, calculator.currentStreak(history, firstOfMonth))
    }
}
