package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.usecase.Tier1Fixtures.session
import com.ayan.keepup.domain.usecase.Tier1Fixtures.zone
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Phase 4 T8: "When you focus best" and the focus quality's on-camera share. */
class FocusHeatmapTest {
    private val monday = LocalDate.of(2026, 12, 21)
    private val sunday = monday.plusDays(6)

    @Test
    fun `time is spread over the clock hours a session ran through`() {
        val map = FocusHeatmapCalculator.of(listOf(session(1, monday, 17, 90, minute = 30)), monday, sunday, zone)
        assertEquals(1800, map.at(DayOfWeek.MONDAY, 17))
        assertEquals(3600, map.at(DayOfWeek.MONDAY, 18))
        assertEquals(0, map.at(DayOfWeek.MONDAY, 19))
        assertEquals(5400, map.totalSeconds)
    }

    @Test
    fun `only the range's days count, and the parts add up exactly`() {
        // Sunday 23:00 → Monday 01:00 of the next week: only Sunday's hour is in this week.
        val overMidnight = session(1, sunday, 23, 120)
        val map = FocusHeatmapCalculator.of(listOf(overMidnight), monday, sunday, zone)
        assertEquals(3600, map.at(DayOfWeek.SUNDAY, 23))
        assertEquals(3600, map.totalSeconds)
        // An odd number of seconds over three hours still adds up.
        val odd = session(2, monday, 9, 150, minute = 20, credited = 7001)
        assertEquals(7001, FocusHeatmapCalculator.split(odd, zone).values.sum())
        // No end time: everything in the start hour.
        val open = odd.copy(endTimeMillis = null)
        assertEquals(listOf(7001L), FocusHeatmapCalculator.split(open, zone).values.toList())
    }

    @Test
    fun `the busiest weekday and two-hour window`() {
        val sessions = listOf(
            session(1, monday, 17, 90, minute = 30), // Mon 17:30-19:00
            session(2, monday.plusDays(2), 9, 60), // Wed 9-10
            session(3, sunday, 23, 120), // Sun 23-24 in range
        )
        val map = FocusHeatmapCalculator.of(sessions, monday, sunday, zone)
        assertEquals(DayOfWeek.MONDAY, map.bestDay)
        assertEquals(17, map.bestHour)
        assertEquals(2, map.bestHours)
    }

    @Test
    fun `the window only counts cells the grid shows`() {
        // 47 s at 10:26 pm (under a minute: a blank cell) and a minute at 11:10 pm: "11 pm–12 am".
        val sessions = listOf(
            session(1, sunday, 22, 1, minute = 26, credited = 47),
            session(2, sunday, 23, 2, minute = 10, credited = 60),
        )
        val map = FocusHeatmapCalculator.of(sessions, monday, sunday, zone)
        assertEquals(23, map.bestHour)
        assertEquals(1, map.bestHours)
    }

    @Test
    fun `a lone hour is a one-hour window starting with it`() {
        val map = FocusHeatmapCalculator.of(listOf(session(1, monday, 17, 60)), monday, sunday, zone)
        assertEquals(17, map.bestHour)
        assertEquals(1, map.bestHours)
    }

    @Test
    fun `the window can run past midnight`() {
        val saturday = monday.plusDays(5)
        val map = FocusHeatmapCalculator.of(listOf(session(1, saturday, 23, 120)), monday, sunday, zone)
        assertEquals(23, map.bestHour)
        assertEquals(DayOfWeek.SATURDAY, map.bestDay) // a tie with Sunday keeps the earlier day
    }

    @Test
    fun `nothing yet, and the colour steps`() {
        val empty = FocusHeatmapCalculator.of(emptyList(), monday, sunday, zone)
        assertNull(empty.bestDay)
        assertNull(empty.bestHour)
        assertEquals(168, empty.seconds.size)
        assertEquals(0, FocusHeatmapCalculator.level(59, 3600))
        assertEquals(1, FocusHeatmapCalculator.level(60, 3600))
        assertEquals(2, FocusHeatmapCalculator.level(1800, 3600))
        assertEquals(3, FocusHeatmapCalculator.level(2700, 3600))
        assertEquals(4, FocusHeatmapCalculator.level(2701, 3600))
        assertEquals(4, FocusHeatmapCalculator.level(3600, 3600))
    }
}

class FocusQualityCameraShareTest {
    private val day = LocalDate.of(2026, 12, 21)

    @Test
    fun `the on-camera share leaves breaks out`() {
        // 70 minutes from start to end, 60 recorded, 10 on a break: on camera the whole time.
        assertEquals(100, FocusQuality.score(session(1, day, 10, 70, credited = 60 * 60), SessionStats(0, 10))!!.cameraPercent)
        // A 23-s Pomodoro break rounds to 0 minutes but is still left out (session 908 on the F62).
        val short = session(3, day, 23, 2, minute = 10, credited = 60).let { it.copy(endTimeMillis = it.startTimeMillis + 84_000) }
        assertEquals(98, FocusQuality.score(short, SessionStats(0, 0, breakSeconds = 23))!!.cameraPercent)
        // 60 minutes, 48 recorded, no break: 80 %.
        assertEquals(80, FocusQuality.score(session(2, day, 10, 60, credited = 48 * 60), SessionStats(0, 0))!!.cameraPercent)
    }
}
