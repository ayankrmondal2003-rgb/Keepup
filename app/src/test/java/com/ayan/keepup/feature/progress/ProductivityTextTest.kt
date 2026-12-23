package com.ayan.keepup.feature.progress

import com.ayan.keepup.domain.usecase.ProductivityRange.ALL_TIME
import com.ayan.keepup.domain.usecase.ProductivityRange.MONTH
import com.ayan.keepup.domain.usecase.ProductivityRange.WEEK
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
    fun `chart top is tidy and never zero`() {
        assertEquals(2, chartTopHours(0))
        assertEquals(2, chartTopHours(1_800))
        assertEquals(8, chartTopHours((7.8 * 3600).toLong()))
        assertEquals(8, chartTopHours(8 * 3600L))
        assertEquals(10, chartTopHours(8 * 3600L + 1))
        assertEquals(30, chartTopHours(25 * 3600L))
        assertEquals(250, chartTopHours(201 * 3600L))
    }

    @Test
    fun `best day and short durations`() {
        assertEquals("Best day: Friday · 8h", bestDayText(WEEK, LocalDate.of(2026, 5, 22), 8 * 3600L))
        assertEquals("Best day: Dec 14 · 2h 40m", bestDayText(MONTH, LocalDate.of(2026, 12, 14), 9_600))
        assertEquals("40m", shortDuration(2_400))
        assertEquals("30s", shortDuration(30))
    }

    @Test
    fun `small words`() {
        assertEquals("1 day", daysText(1))
        assertEquals("0 days", daysText(0))
        assertEquals("M", weekdayLetter(DayOfWeek.MONDAY))
        assertEquals("Dec", monthLabel(LocalDate.of(2026, 12, 1)))
    }
}
