package com.ayan.keepup.feature.progress

import com.ayan.keepup.domain.usecase.ProductivityRange.ALL_TIME
import com.ayan.keepup.domain.usecase.ProductivityRange.MONTH
import com.ayan.keepup.domain.usecase.ProductivityRange.WEEK
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductivityTextTest {
    private val today = LocalDate.of(2026, 12, 21)

    @Test
    fun `range labels`() {
        assertEquals("May 18–24", rangeLabel(WEEK, LocalDate.of(2026, 5, 18), LocalDate.of(2026, 5, 24), today))
        assertEquals("Dec 28 – Jan 3", rangeLabel(WEEK, LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3), today))
        assertEquals("December", rangeLabel(MONTH, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), today))
        assertEquals("March 2025", rangeLabel(MONTH, LocalDate.of(2025, 3, 1), LocalDate.of(2025, 3, 31), today))
        assertEquals("Since Dec 1", rangeLabel(ALL_TIME, LocalDate.of(2026, 12, 1), today, today))
        assertEquals("Since Mar 3, 2025", rangeLabel(ALL_TIME, LocalDate.of(2025, 3, 3), today, today))
    }

    @Test
    fun `change text`() {
        assertEquals("18% more than last week", changeText(18, WEEK))
        assertEquals("5% less than last month", changeText(-5, MONTH))
        assertEquals("Same as last week", changeText(0, WEEK))
    }

    @Test
    fun `Momentum lines`() {
        assertEquals("Saturday, Dec 19", todayLine(LocalDate.of(2026, 12, 19)))
        assertEquals("Since September 14", sinceText(LocalDate.of(2026, 9, 14), today))
        assertEquals("Since September 14, 2025", sinceText(LocalDate.of(2025, 9, 14), today))
        assertEquals("2026", chartYears(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 12, 1)))
        assertEquals("2025–2026", chartYears(LocalDate.of(2025, 9, 1), LocalDate.of(2026, 2, 1)))
        assertEquals("Friday, Dec 18", bestDayDate(LocalDate.of(2026, 12, 18), today))
        assertEquals("Friday, Dec 19, 2025", bestDayDate(LocalDate.of(2025, 12, 19), today))
        assertEquals("Fri 18 · 6h 40m", monthBubble(LocalDate.of(2026, 12, 18), 24_000))
        assertEquals("4h 20m", perActiveDay(26 * 3600L, 6))
        assertEquals("0m", perActiveDay(0, 0))
        assertEquals("15 of 19 days", activeDaysOf(15, 19))
        assertEquals("1 of 1 day", activeDaysOf(1, 1))
        assertEquals("A full tube is your 6h daily goal. Tap a day to see it.", dailyGoalKey(360))
        assertEquals("40m", shortDuration(2_400))
        assertEquals("30s", shortDuration(30))
    }

    @Test
    fun `the start card names the stored timer`() {
        assertEquals("Stopwatch · open-ended", timerLine(TimerSettings(mode = TimerMode.Stopwatch)))
        assertEquals("Pomodoro · 4 × 25 min", timerLine(TimerSettings(mode = TimerMode.Pomodoro, focusMinutes = 25, rounds = 4)))
        assertEquals("Countdown · 3 hours", timerLine(TimerSettings(mode = TimerMode.Countdown, countdownMinutes = 180)))
    }

    @Test
    fun `today against the daily goal`() {
        val half = todayUi(3 * 3600L, 360)
        assertEquals("3h 00m", half.done)
        assertEquals("6h", half.goal)
        assertEquals("50%", half.percent)
        assertEquals(0.5f, half.fraction)
        assertEquals("3h 00m to go", half.pill)
        // Past the goal the percent keeps counting; the tube stays full.
        val over = todayUi(9 * 3600L, 360)
        assertEquals("150%", over.percent)
        assertEquals(1f, over.fraction)
        assertEquals("Daily goal reached", over.pill)
        assertEquals("0%", todayUi(0, 360).percent)
    }

    @Test
    fun `small words`() {
        assertEquals("1 day", daysText(1))
        assertEquals("0 days", daysText(0))
        assertEquals("M", weekdayLetter(DayOfWeek.MONDAY))
        assertEquals("Dec", monthLabel(LocalDate.of(2026, 12, 1)))
    }
}
