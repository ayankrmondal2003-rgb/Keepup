package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.usecase.Tier1Fixtures.session
import com.ayan.keepup.domain.usecase.Tier1Fixtures.zone
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4 T9: the numbers behind monthly recaps and the Year in Focus. */
class RecapCalculatorTest {
    private val streaks = StreakCalculator()
    private val calculator = RecapCalculator(RecordsCalculator(streaks), TrophyCase(MilestoneDetector(streaks), RecordsCalculator(streaks), streaks))

    private fun day(month: Int, day: Int) = LocalDate.of(2026, month, day)
    private val today = day(12, 23)
    private val december = RecapPeriod.Month(YearMonth.of(2026, 12))
    private val november = RecapPeriod.Month(YearMonth.of(2026, 11))

    /** Two days in November, then December: Dec 1–3 in a row, Dec 5, and Dec 21 23:00 → 01:00. */
    private val history = listOf(
        session(1, day(11, 10), 18, 60),
        session(2, day(11, 11), 18, 30),
        session(3, day(12, 1), 19, 120),
        session(4, day(12, 2), 19, 60, subject = "physics"),
        session(5, day(12, 3), 19, 30, subject = "physics"),
        session(6, day(12, 5), 9, 90),
        session(7, day(12, 21), 23, 120, subject = "Reading"),
    )

    @Test
    fun `a month so far adds up its days, sessions and categories`() {
        val recap = calculator.of(history, december, today, zone)!!
        assertEquals(today, recap.through)
        assertTrue(recap.inProgress)
        assertEquals(420 * 60L, recap.totalSeconds)
        assertEquals(5, recap.sessions)
        // Dec 21's session runs past midnight, so Dec 22 counts too.
        assertEquals(6, recap.activeDays)
        assertEquals(31, recap.daily.size)
        assertEquals(7200L, recap.daily[0])
        assertEquals(3600L, recap.daily[21])
        assertEquals(DayRecord(day(12, 1), 7200), recap.bestDay)
        assertEquals(listOf("Study" to 12600L, "Reading" to 7200L, "physics" to 5400L), recap.categories)
        // Sessions 3 and 7 both have 2 h: the earlier one.
        assertEquals(3L, recap.longestSession?.id)
        assertEquals(StreakRun(3, day(12, 1), day(12, 3)), recap.longestStreak)
        assertTrue(recap.monthly.isEmpty())
        assertNull(recap.bestMonth)
        // Still going: nothing to compare with yet.
        assertNull(recap.changePercent)
    }

    @Test
    fun `a streak freeze bridges the gap but adds no day`() {
        val recap = calculator.of(history, december, today, zone, frozen = setOf(day(12, 4)))!!
        assertEquals(StreakRun(4, day(12, 1), day(12, 5)), recap.longestStreak)
    }

    @Test
    fun `a finished month compares with the whole month before`() {
        val recap = calculator.of(history, december, LocalDate.of(2027, 1, 2), zone)!!
        assertFalse(recap.inProgress)
        assertEquals(day(12, 31), recap.through)
        // 7 h against November's 1 h 30 m.
        assertEquals(367, recap.changePercent)
        // November had nothing before it.
        assertNull(calculator.of(history, november, today, zone)!!.changePercent)
    }

    @Test
    fun `a year has its months and its best month`() {
        val recap = calculator.of(history, RecapPeriod.Year(2026), today, zone)!!
        assertEquals(12, recap.monthly.size)
        assertEquals(5400L, recap.monthly[10])
        assertEquals(25200L, recap.monthly[11])
        assertEquals(MonthTotal(YearMonth.of(2026, 12), 25200), recap.bestMonth)
        assertEquals(2, recap.monthsWithFocus)
        assertEquals(7, recap.sessions)
        assertEquals(365, recap.daily.size)
    }

    @Test
    fun `badges and records are the ones set in the period, as they stood at its end`() {
        val recap = calculator.of(history, december, today, zone)!!
        assertEquals(listOf("2-hour session"), recap.badges.map { it.name })
        assertEquals(
            listOf("Longest session", "Best day", "Best week", "Earliest start", "Most sessions in a week"),
            recap.records.map { it.name },
        )
        val nov = calculator.of(history, november, today, zone)!!
        assertEquals(listOf("First session"), nov.badges.map { it.name })
        // As of Nov 30: the 1-hour session was still the longest.
        assertEquals("1h 00m", nov.records.first { it.kind == RecordKind.LONGEST_SESSION }.value)
    }

    @Test
    fun `no recap without a minute of focus, or before the period begins`() {
        assertNull(calculator.of(history, RecapPeriod.Month(YearMonth.of(2026, 10)), today, zone))
        assertNull(calculator.of(listOf(session(9, day(12, 1), 9, 1, credited = 50)), december, today, zone))
        assertNull(calculator.of(history, RecapPeriod.Month(YearMonth.of(2027, 1)), today, zone))
    }

    @Test
    fun `the Year in Focus waits for December, months show while they run`() {
        assertEquals(
            listOf(RecapPeriod.Year(2026), december, november),
            calculator.available(history, today, zone),
        )
        // In November: November so far, no year yet, and December's sessions haven't happened.
        assertEquals(listOf(november), calculator.available(history, day(11, 20), zone))
        // A past year stays.
        assertEquals(
            listOf(RecapPeriod.Year(2026), december, november),
            calculator.available(history, LocalDate.of(2027, 3, 1), zone),
        )
    }

    @Test
    fun `totals alone for the list`() {
        assertEquals(RecapTotals(25200, 5, inProgress = true), calculator.totals(history, december, today, zone))
        assertEquals(RecapTotals(5400, 2, inProgress = false), calculator.totals(history, november, today, zone))
        assertNull(calculator.totals(history, RecapPeriod.Month(YearMonth.of(2026, 10)), today, zone))
    }
}
