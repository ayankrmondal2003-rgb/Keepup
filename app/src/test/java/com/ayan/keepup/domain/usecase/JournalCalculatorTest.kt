package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** December 2026: the 1st is a Tuesday, so Monday the 7th starts the week of Sat 12 / Sun 13. */
class JournalCalculatorTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val calculator = JournalCalculator()
    private fun at(day: Int, h: Int, m: Int = 0, month: Int = 12) =
        LocalDateTime.of(2026, month, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private fun dec(day: Int) = LocalDate.of(2026, 12, day)
    private fun session(subject: String, start: Long, hours: Double, credited: Long = (hours * 3600).toLong()) =
        ProductivitySession(subject = subject, startTimeMillis = start, endTimeMillis = start + (hours * 3_600_000).toLong(), creditedSeconds = credited)

    @Test
    fun `no sessions means no summary (empty state)`() {
        assertNull(calculator.summarize(emptyList(), dec(13), zone))
    }

    @Test
    fun `the week runs Monday to Sunday`() {
        val sessions = listOf(
            session("chem", at(6, 10), 1.0), // Sunday: last week
            session("chem", at(7, 10), 2.0), // Monday: this week
            session("chem", at(13, 10), 1.0), // Sunday: this week
        )
        val sunday = calculator.summarize(sessions, dec(13), zone)!!
        assertEquals(dec(7), sunday.weekStart)
        assertEquals(6, sunday.todayIndex)
        assertEquals(listOf(7_200L, 0, 0, 0, 0, 0, 3_600L), sunday.weekDaySeconds)
        assertEquals(10_800L, sunday.weekSeconds)

        val monday = calculator.summarize(sessions, dec(7), zone)!!
        assertEquals(dec(7), monday.weekStart)
        assertEquals(0, monday.todayIndex)
        assertEquals(7_200L, monday.weekSeconds)
    }

    @Test
    fun `a session crossing Sunday midnight is shared between the two weeks`() {
        val sessions = listOf(session("chem", at(6, 23), 2.0)) // Sun 11 pm to Mon 1 am
        val summary = calculator.summarize(sessions, dec(7), zone)!!
        assertEquals(3_600L, summary.weekDaySeconds[0])
        assertEquals(3_600L, summary.weekSeconds)
        assertEquals(listOf("chem" to 3_600L), summary.subjectsThisWeek)
        // The Sunday hour is history from last week; last Monday had nothing, so we're 1 h ahead.
        assertEquals(3_600L, summary.vsLastWeekSeconds)
        assertEquals(7_200L, summary.longestSessionSeconds) // the session itself is still 2 h
    }

    @Test
    fun `daily average divides by the days so far, like the mockup`() {
        // 18h 20m over Mon–Sat → 3h 03m a day (today is Saturday the 12th).
        val sessions = listOf(session("chem", at(12, 5), 18.0 + 20.0 / 60, credited = 66_000)) // 5:00 am to 11:20 pm
        val summary = calculator.summarize(sessions, dec(12), zone)!!
        assertEquals(66_000L / 6, summary.dailyAverageSeconds)
        assertEquals(3, summary.dailyAverageSeconds / 3600)
        assertEquals(3, summary.dailyAverageSeconds % 3600 / 60)
    }

    @Test
    fun `comparison with last week uses the same days and hides without history`() {
        val thisWeekOnly = listOf(session("chem", at(8, 10), 2.0))
        assertNull(calculator.summarize(thisWeekOnly, dec(9), zone)!!.vsLastWeekSeconds)

        val withLastWeek = thisWeekOnly + listOf(
            session("chem", at(1, 10), 1.0), // last Tuesday: counts (same part of the week)
            session("chem", at(5, 10), 4.0), // last Saturday: not yet comparable on a Wednesday
        )
        assertEquals(3_600L, calculator.summarize(withLastWeek, dec(9), zone)!!.vsLastWeekSeconds)

        val lessThanLastWeek = listOf(session("chem", at(1, 10), 3.0), session("chem", at(8, 10), 1.0))
        assertEquals(-7_200L, calculator.summarize(lessThanLastWeek, dec(9), zone)!!.vsLastWeekSeconds)
    }

    @Test
    fun `the month covers day 1 to today and counts studied days`() {
        val sessions = listOf(
            session("chem", at(30, 10, month = 11), 2.0), // November: not in December
            session("chem", at(1, 10), 0.5),
            session("chem", at(3, 10), 0.01), // 36 s: too little to count as a day
            session("chem", at(12, 23), 2.0), // crosses into the 13th
        )
        val summary = calculator.summarize(sessions, dec(13), zone)!!
        assertEquals(YearMonth.of(2026, 12), summary.month)
        assertEquals(13, summary.monthDaySeconds.size)
        assertEquals(1_800L, summary.monthDaySeconds[0])
        assertEquals(3_600L, summary.monthDaySeconds[11])
        assertEquals(3_600L, summary.monthDaySeconds[12])
        assertEquals(3, summary.studiedDaysThisMonth) // 1st, 12th, 13th
    }

    @Test
    fun `subjects are this week's, biggest first, including short ones`() {
        val sessions = listOf(
            session("chem", at(8, 10), 2.0),
            session("coding", at(9, 10), 3.0),
            session("chem", at(10, 10), 1.5),
            session("reading", at(11, 10), 0.01), // 36 s
            session("history", at(4, 10), 5.0), // last week
        )
        val summary = calculator.summarize(sessions, dec(13), zone)!!
        assertEquals(listOf("chem" to 12_600L, "coding" to 10_800L, "reading" to 36L), summary.subjectsThisWeek)
        assertEquals(18_000L, summary.longestSessionSeconds)
        assertEquals(sessions.sumOf { it.creditedSeconds }, summary.totalSeconds)
    }

    @Test
    fun `calendar intensity thresholds`() {
        assertEquals(0, JournalCalculator.intensity(59))
        assertEquals(1, JournalCalculator.intensity(60))
        assertEquals(1, JournalCalculator.intensity(3_599))
        assertEquals(2, JournalCalculator.intensity(3_600))
        assertEquals(2, JournalCalculator.intensity(3 * 3_600 - 1))
        assertEquals(3, JournalCalculator.intensity(3 * 3_600))
    }
}
