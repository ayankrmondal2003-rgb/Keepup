package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.usecase.ProductivityRange.ALL_TIME
import com.ayan.keepup.domain.usecase.ProductivityRange.MONTH
import com.ayan.keepup.domain.usecase.ProductivityRange.WEEK
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** December 2026: the 1st is a Tuesday, so Monday the 7th starts the week of Sat 12 / Sun 13. */
class ProductivityCalculatorTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val calculator = ProductivityCalculator(StreakCalculator())
    private fun at(day: Int, h: Int, m: Int = 0, month: Int = 12) =
        LocalDateTime.of(2026, month, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private fun dec(day: Int) = LocalDate.of(2026, 12, day)
    private fun session(subject: String, start: Long, hours: Double, credited: Long = (hours * 3600).toLong()) =
        ProductivitySession(subject = subject, startTimeMillis = start, endTimeMillis = start + (hours * 3_600_000).toLong(), creditedSeconds = credited)
    private fun summary(sessions: List<ProductivitySession>, range: ProductivityRange, today: LocalDate) =
        calculator.summarize(sessions, range, today, zone)

    @Test
    fun `no sessions gives an empty week, not a crash`() {
        val week = summary(emptyList(), WEEK, dec(13))
        assertEquals(0L, week.totalSeconds)
        assertEquals(7, week.bars.size)
        assertNull(week.changePercent)
        assertNull(week.bestDay)
        assertEquals(0, week.currentStreak)
        assertEquals(dec(13), summary(emptyList(), ALL_TIME, dec(13)).firstDay)
    }

    @Test
    fun `the week runs Monday to Sunday`() {
        val sessions = listOf(
            session("chem", at(6, 10), 1.0), // Sunday: last week
            session("chem", at(7, 10), 2.0), // Monday: this week
            session("chem", at(13, 10), 1.0), // Sunday: this week
        )
        val sunday = summary(sessions, WEEK, dec(13))
        assertEquals(dec(7), sunday.firstDay)
        assertEquals(dec(13), sunday.lastDay)
        assertEquals(listOf(7_200L, 0, 0, 0, 0, 0, 3_600L), sunday.bars.map { it.seconds })
        assertEquals(10_800L, sunday.totalSeconds)
        assertEquals(2, sunday.activeDays)
        assertEquals(2, sunday.sessions)

        val monday = summary(sessions, WEEK, dec(7))
        assertEquals(7_200L, monday.totalSeconds)
        assertTrue(monday.bars[1].future)
        assertFalse(monday.bars[0].future)
        assertTrue(monday.activity!![0].isToday)
    }

    @Test
    fun `a session crossing Sunday midnight is shared between the two weeks`() {
        val sessions = listOf(session("chem", at(6, 23), 2.0)) // Sun 11 pm to Mon 1 am
        val week = summary(sessions, WEEK, dec(7))
        assertEquals(3_600L, week.bars[0].seconds)
        assertEquals(3_600L, week.totalSeconds)
        assertEquals(listOf("chem" to 3_600L), week.categories)
        // Started last week, so it isn't one of this week's sessions.
        assertEquals(0, week.sessions)
    }

    @Test
    fun `change compares the same days of last week and hides without history`() {
        val thisWeekOnly = listOf(session("chem", at(8, 10), 2.0))
        assertNull(summary(thisWeekOnly, WEEK, dec(9)).changePercent)

        val withLastWeek = thisWeekOnly + listOf(
            session("chem", at(1, 10), 1.0), // last Tuesday: counts (same part of the week)
            session("chem", at(5, 10), 4.0), // last Saturday: not yet comparable on a Wednesday
        )
        assertEquals(100, summary(withLastWeek, WEEK, dec(9)).changePercent)

        val lessThanLastWeek = listOf(session("chem", at(1, 10), 4.0), session("chem", at(8, 10), 1.0))
        assertEquals(-75, summary(lessThanLastWeek, WEEK, dec(9)).changePercent)

        // History exists but the same span last week was empty: nothing sensible to say.
        val emptySpan = thisWeekOnly + session("chem", at(5, 10), 1.0)
        assertNull(summary(emptySpan, WEEK, dec(9)).changePercent)
    }

    @Test
    fun `the month has every day as a bar and compares with last month so far`() {
        val sessions = listOf(
            session("chem", at(10, 10, month = 11), 2.0), // November 10th: same span as Dec 1–13
            session("chem", at(30, 10, month = 11), 2.0), // November 30th: after the span
            session("chem", at(1, 10), 0.5),
            session("chem", at(3, 10), 0.01), // 36 s: too little to count as a day
            session("chem", at(12, 23), 2.0), // crosses into the 13th
        )
        val month = summary(sessions, MONTH, dec(13))
        assertEquals(dec(1), month.firstDay)
        assertEquals(dec(31), month.lastDay)
        assertEquals(31, month.bars.size)
        assertEquals(31, month.activity!!.size)
        assertEquals(1_800L, month.bars[0].seconds)
        assertEquals(3_600L, month.bars[11].seconds)
        assertEquals(3_600L, month.bars[12].seconds)
        assertTrue(month.bars[13].future)
        assertEquals(3, month.activeDays) // 1st, 12th, 13th
        assertEquals(1_800L + 36 + 7_200, month.totalSeconds)
        assertEquals(3, month.sessions)
        assertEquals(26, month.changePercent) // 9,036 s vs November 1–13's 7,200 s: +25.5%, rounded
    }

    @Test
    fun `all time counts everything and charts the last six months`() {
        val sessions = listOf(
            session("chem", at(15, 10, month = 5), 1.0), // May: before the chart's six months
            session("chem", at(15, 10, month = 7), 2.0),
            session("coding", at(13, 10), 3.0),
        )
        val all = summary(sessions, ALL_TIME, dec(13))
        assertEquals(LocalDate.of(2026, 5, 15), all.firstDay)
        assertEquals(6 * 3_600L, all.totalSeconds)
        assertEquals(3, all.sessions)
        assertEquals(listOf(7, 8, 9, 10, 11, 12), all.bars.map { it.start.monthValue })
        assertEquals(listOf(7_200L, 0, 0, 0, 0, 10_800L), all.bars.map { it.seconds })
        assertNull(all.changePercent)
        assertNull(all.activity)
        assertEquals(dec(13), all.bestDay!!.date)
        assertEquals(listOf("coding" to 10_800L, "chem" to 10_800L).toSet(), all.categories.toSet())
    }

    @Test
    fun `categories are the range's, biggest first, including short ones`() {
        val sessions = listOf(
            session("chem", at(8, 10), 2.0),
            session("coding", at(9, 10), 3.0),
            session("chem", at(10, 10), 1.5),
            session("reading", at(11, 10), 0.01), // 36 s
            session("history", at(4, 10), 5.0), // last week
        )
        val week = summary(sessions, WEEK, dec(13))
        assertEquals(listOf("chem" to 12_600L, "coding" to 10_800L, "reading" to 36L), week.categories)
        assertEquals(dec(9), week.bestDay!!.date)
    }

    @Test
    fun `today, streak and best day`() {
        val sessions = listOf(
            session("chem", at(11, 10), 1.0),
            session("chem", at(12, 10), 1.0),
            session("chem", at(13, 10), 0.5),
            session("chem", at(13, 18), 0.5),
        )
        val week = summary(sessions, WEEK, dec(13))
        assertEquals(3_600L, week.todaySeconds)
        assertEquals(3, week.currentStreak)
        // A tie goes to the later day.
        assertEquals(dec(13), week.bestDay!!.date)
    }

    @Test
    fun `activity levels follow Figma's example week`() {
        assertEquals(0, ProductivityCalculator.activityLevel(59))
        assertEquals(1, ProductivityCalculator.activityLevel(60))
        assertEquals(1, ProductivityCalculator.activityLevel((2.9 * 3600).toLong()))
        assertEquals(2, ProductivityCalculator.activityLevel((3.9 * 3600).toLong()))
        assertEquals(3, ProductivityCalculator.activityLevel((4.9 * 3600).toLong()))
        assertEquals(4, ProductivityCalculator.activityLevel((7.8 * 3600).toLong()))
    }
}
