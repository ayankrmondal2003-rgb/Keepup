package com.ayan.keepup.feature.progress

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.StreakCalculator
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Momentum M2: what the Progress tab shows for a summary (charts, tiles, the top half's lines). */
class ProgressUiTest {
    private val zone = ZoneOffset.UTC
    /** A Thursday. */
    private val today = LocalDate.of(2026, 12, 24)
    private val prefs = ProgressPrefs(dailyGoalMinutes = 360, displayName = "ayan", timer = TimerSettings(mode = TimerMode.Pomodoro))

    private fun session(day: LocalDate, hours: Double, subject: String = "Study"): ProductivitySession {
        val start = day.atTime(9, 0).toInstant(zone).toEpochMilli()
        val seconds = (hours * 3600).toLong()
        return ProductivitySession(subject = subject, startTimeMillis = start, endTimeMillis = start + seconds * 1000, creditedSeconds = seconds)
    }

    private fun ui(range: ProductivityRange, sessions: List<ProductivitySession>, prefs: ProgressPrefs = this.prefs) =
        ProductivityCalculator(StreakCalculator()).summarize(sessions, range, today, zone).toUi(today, prefs)

    private val week = listOf(
        session(LocalDate.of(2026, 12, 21), 1.0),
        session(LocalDate.of(2026, 12, 22), 3.0, "Reading"),
        session(LocalDate.of(2026, 12, 24), 0.5),
    )

    @Test
    fun `the week's tubes are against the daily goal, the best one picked`() {
        val ui = ui(ProductivityRange.WEEK, week)
        val tubes = ui.chart.tubes
        assertEquals(7, tubes.size)
        assertEquals(1, ui.chart.picked)
        assertTrue(tubes[1].best)
        assertEquals(0.5f, tubes[1].fraction)
        assertEquals("3h 00m", tubes[1].bubble)
        // Wednesday had nothing: empty glass, not dashed; still tappable.
        assertFalse(tubes[2].hasFocus)
        assertFalse(tubes[2].dashed)
        assertTrue(tubes[2].pickable)
        // Today has the white letter; the days still to come are dashed and can't be tapped.
        assertTrue(tubes[3].current)
        assertTrue((4..6).all { tubes[it].dashed && !tubes[it].pickable })
        assertEquals("T", tubes[3].label)
        assertEquals("A full tube is your 6h daily goal. Tap a day to see it.", ui.chart.key)
        assertEquals(listOf("Active days", "Sessions", "Streak"), ui.metrics.map { it.second })
        assertEquals("3", ui.metrics[0].first)
        assertEquals("Dec 21–27", ui.rangeLabel)
        assertEquals("4h 30m", ui.total)
        assertNull(ui.calendar)
        assertNull(ui.bestDay)
        assertEquals(listOf("Reading", "Study"), ui.categories.map { it.name })
    }

    @Test
    fun `the top half`() {
        val ui = ui(ProductivityRange.WEEK, week)
        assertEquals("Thursday, Dec 24", ui.dateLine)
        assertEquals("A", ui.initial)
        assertEquals("Pomodoro · 4 × 25 min", ui.timerLine)
        assertEquals("30m", ui.today.done)
        assertEquals("5h 30m to go", ui.today.pill)
        assertNull(ui(ProductivityRange.WEEK, week, prefs.copy(displayName = null)).initial)
        assertNull(ui(ProductivityRange.WEEK, week, prefs.copy(displayName = "  ")).initial)
    }

    @Test
    fun `an empty week picks nothing and says so`() {
        val ui = ui(ProductivityRange.WEEK, emptyList())
        assertNull(ui.chart.picked)
        assertEquals("No focus this week yet.", ui.chart.description)
        assertTrue(ui.chart.tubes.none { it.best || it.hasFocus })
        assertEquals("0m", ui.total)
        assertEquals("No streak yet", ui.streak)
        assertEquals("0%", ui.today.percent)
        assertTrue(ui.categories.isEmpty())
    }

    @Test
    fun `the month shows thin bars, a calendar and focus per active day`() {
        val ui = ui(ProductivityRange.MONTH, week)
        assertEquals(31, ui.chart.tubes.size)
        assertEquals(21, ui.chart.picked)
        assertEquals("Tue 22 · 3h 00m", ui.chart.tubes[21].bubble)
        assertEquals(listOf(0 to "1", 7 to "8", 14 to "15", 21 to "22", 28 to "29"), ui.chart.monthLabels)
        assertEquals(listOf("Active days", "Sessions", "Per active day"), ui.metrics.map { it.second })
        assertEquals("1h 30m", ui.metrics[2].first)
        val calendar = requireNotNull(ui.calendar)
        assertEquals("3 of 24 days", calendar.summary)
        // December 2026 starts on a Tuesday.
        assertEquals(1, calendar.firstColumn)
        assertTrue(calendar.days[23].isToday)
        assertTrue(calendar.days[24].future)
        assertEquals("December", ui.rangeLabel)
    }

    @Test
    fun `all time compares the months with the best one`() {
        val ui = ui(ProductivityRange.ALL_TIME, week + session(LocalDate.of(2026, 9, 14), 1.5))
        val tubes = ui.chart.tubes
        assertEquals(6, tubes.size)
        assertEquals(5, ui.chart.picked)
        assertEquals(1f, tubes[5].fraction)
        assertTrue(tubes[5].current)
        // October and November had nothing: dashed.
        assertTrue(tubes[3].dashed && tubes[4].dashed)
        assertEquals("Sep", tubes[2].label)
        assertEquals("The full tube is your best month.", ui.chart.key)
        assertEquals("2026", ui.rangeLabel)
        assertEquals("Since September 14", ui.totalNote)
        assertFalse(ui.totalRising)
        assertEquals("Tuesday, Dec 22", ui.bestDay?.date)
        assertEquals("3h 00m", ui.bestDay?.time)
        assertNull(ui.calendar)
        // Nothing at all: no "Since" line.
        assertNull(ui(ProductivityRange.ALL_TIME, emptyList()).totalNote)
    }
}
