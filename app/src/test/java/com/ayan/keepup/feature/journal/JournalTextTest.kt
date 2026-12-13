package com.ayan.keepup.feature.journal

import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.domain.usecase.JournalSummary
import com.ayan.keepup.feature.journal.JournalViewModel.Companion.toJournalData
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalTextTest {
    @Test
    fun `tagline grows from minutes to hours`() {
        assertEquals("just getting started", journalTagline(30))
        assertEquals("1 minute of showing up", journalTagline(60))
        assertEquals("45 minutes of showing up", journalTagline(45 * 60 + 59))
        assertEquals("1 hour of showing up", journalTagline(3_600))
        assertEquals("128 hours of showing up", journalTagline(128 * 3_600 + 1_800))
    }

    @Test
    fun `comparison with last week`() {
        assertEquals("3h more than last week", weekComparisonText(3 * 3_600))
        assertEquals("2h 40m more than last week", weekComparisonText(160 * 60))
        assertEquals("40m less than last week", weekComparisonText(-40 * 60))
        assertEquals("same as last week", weekComparisonText(-59))
    }

    @Test
    fun `month and day counts`() {
        assertEquals("december", monthName(YearMonth.of(2026, 12)))
        assertEquals("11 of 12 days", studiedDaysText(11, 12))
        assertEquals("1 of 1 day", studiedDaysText(1, 1))
    }

    @Test
    fun `screen data highlights today and greys out empty and future days`() {
        val summary = JournalSummary(
            totalSeconds = 20_000, weekStart = LocalDate.of(2026, 12, 7),
            weekDaySeconds = listOf(9_000, 0, 3_600, 0, 0, 0, 0), todayIndex = 2, weekSeconds = 12_600,
            dailyAverageSeconds = 4_200, longestSessionSeconds = 9_000, vsLastWeekSeconds = null,
            month = YearMonth.of(2026, 12), monthDaySeconds = List(9) { 0L }, studiedDaysThisMonth = 2,
            subjectsThisWeek = listOf("chem" to 9_000L, "coding" to 3_600L),
        )
        val data = summary.toJournalData()
        assertEquals(listOf(FocusColors.SageLight, FocusColors.Track, FocusColors.Sage, FocusColors.Track), data.week.take(4).map { it.color })
        assertNull(data.weekComparison) // no last week: the line is hidden
        assertEquals(listOf("this week" to "3h 30m", "daily avg" to "1h 10m", "longest" to "2h 30m"), data.stats.map { it.label to it.value })
        assertEquals(1, data.month.firstWeekday) // 1 December 2026 is a Tuesday
        assertEquals(9, data.month.today)
        assertEquals("2 of 9 days", data.month.summary)
        assertEquals(listOf("chem · 2h 30m", "coding · 1h 00m"), data.subjects.map { it.text })
    }
}
