package com.ayan.keepup.feature.recap

import com.ayan.keepup.domain.model.DayGrid
import com.ayan.keepup.domain.model.RecapCard
import com.ayan.keepup.domain.model.SummaryCell
import com.ayan.keepup.domain.usecase.MilestoneDetector
import com.ayan.keepup.domain.usecase.RecapCalculator
import com.ayan.keepup.domain.usecase.RecapPeriod
import com.ayan.keepup.domain.usecase.RecordsCalculator
import com.ayan.keepup.domain.usecase.StreakCalculator
import com.ayan.keepup.domain.usecase.StreakRun
import com.ayan.keepup.domain.usecase.Tier1Fixtures.session
import com.ayan.keepup.domain.usecase.Tier1Fixtures.zone
import com.ayan.keepup.domain.usecase.TrophyCase
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4 T9: the words and cards of the monthly recap and the Year in Focus. */
class RecapTextTest {
    private val streaks = StreakCalculator()
    private val calculator = RecapCalculator(RecordsCalculator(streaks), TrophyCase(MilestoneDetector(streaks), RecordsCalculator(streaks), streaks))

    private fun day(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)
    private val today = day(12, 23)
    private val december = RecapPeriod.Month(YearMonth.of(2026, 12))
    private val november = RecapPeriod.Month(YearMonth.of(2026, 11))

    // The same history as RecapCalculatorTest.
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
    fun `totals read in whole hours from 100 hours`() {
        assertEquals("0m", recapTotal(0))
        assertEquals("24h 10m", recapTotal(24 * 3600L + 600))
        assertEquals("99h 59m", recapTotal(99 * 3600L + 59 * 60))
        assertEquals("100 hours", recapTotal(100 * 3600L))
        assertEquals("1,392 hours", recapTotal(1392 * 3600L + 1800))
    }

    @Test
    fun `titles, corners and the days covered`() {
        assertEquals("December 2026", recapTitle(december))
        assertEquals("Year in Focus 2026", recapTitle(RecapPeriod.Year(2026)))
        assertEquals("DEC 2026", recapCorner(december))
        assertEquals("2026", recapCorner(RecapPeriod.Year(2026)))
        assertEquals("Dec 1 – 23, 2026", recapSpan(december, today))
        assertEquals("Dec 1, 2026", recapSpan(december, day(12, 1)))
        assertEquals("Jan 1 – Dec 23", recapSpan(RecapPeriod.Year(2026), today))
    }

    @Test
    fun `comparisons, sessions, ranges and streaks`() {
        assertEquals("18% more than November", recapChange(18, november))
        assertEquals("5% less than 2025", recapChange(-5, RecapPeriod.Year(2025)))
        assertEquals("As much as November", recapChange(0, november))
        assertEquals("1 session", sessionsLine(1, 3600))
        assertEquals("18 sessions · 1h 20m on average", sessionsLine(18, 18 * 4800L))
        assertEquals("Dec 14 – 19", dayRange(day(12, 14), day(12, 19)))
        assertEquals("Nov 30 – Dec 5", dayRange(day(11, 30), day(12, 5)))
        assertNull(streakLine(StreakRun(1, day(12, 1), day(12, 1))))
        assertEquals("Longest streak · 6 days · Dec 14 – 19", streakLine(StreakRun(6, day(12, 14), day(12, 19))))
        assertEquals("Physics", categoryName(" physics"))
    }

    @Test
    fun `a month's cards, in order`() {
        val cards = recapCards(calculator.of(history, december, today, zone)!!, zone)
        assertEquals(
            listOf(
                RecapCard.Cover::class, RecapCard.Total::class, RecapCard.LongestSession::class, RecapCard.TopCategory::class,
                RecapCard.Trophies::class, RecapCard.FocusDays::class, RecapCard.FocusBest::class, RecapCard.Summary::class,
            ),
            cards.map { it::class },
        )
        val cover = cards[0] as RecapCard.Cover
        assertEquals("December", cover.title)
        assertEquals("Dec 1 – 23, 2026", cover.span)
        assertEquals("7h 00m of focus", cover.total)

        val total = cards[1] as RecapCard.Total
        assertEquals("DEC 2026", total.corner)
        assertEquals("5 sessions · 1h 24m on average", total.line)
        assertNull(total.comparison)
        assertEquals(0, total.best)
        assertEquals("8", total.barLabels[7])
        assertEquals("", total.barLabels[8])
        assertEquals("Best day · Tue, Dec 1 · 2h 00m", total.note)

        val longest = cards[2] as RecapCard.LongestSession
        assertEquals("2h 00m", longest.time)
        assertEquals("Evening Study", longest.title)
        assertEquals("Tue, Dec 1 · started 7:00 pm", longest.line)

        val category = cards[3] as RecapCard.TopCategory
        assertEquals("Study", category.name)
        assertEquals("3h 30m · 50% of your focus", category.line)
        assertEquals(listOf("Study", "Reading", "Physics"), category.rows.map { it.name })

        val trophies = cards[4] as RecapCard.Trophies
        assertEquals("NEW IN DECEMBER", trophies.overline)
        assertEquals("1 badge · 5 records", trophies.title)
        assertEquals(listOf("2h" to "2-hour session"), trophies.badges)

        val days = cards[5] as RecapCard.FocusDays
        assertEquals("6 days", days.days)
        assertEquals("out of 23 so far", days.line)
        assertEquals("Longest streak · 3 days · Dec 1 – 3", days.streak)
        val calendar = days.grid as DayGrid.Calendar
        assertEquals(1, calendar.offset) // Dec 1, 2026 is a Tuesday
        assertEquals(4, calendar.levels[0])
        assertEquals(0, calendar.levels[3])
        assertEquals(DayGrid.FUTURE, calendar.levels[23])

        val best = cards[6] as RecapCard.FocusBest
        assertEquals("Tuesdays", best.day)
        assertEquals("7–9 pm", best.window)
        assertEquals(168, best.levels.size)

        val summary = cards[7] as RecapCard.Summary
        assertEquals("DECEMBER 2026", summary.overline)
        assertEquals("My month in focus", summary.title)
        assertEquals(
            listOf(
                SummaryCell("TOTAL FOCUS", "7h 00m"), SummaryCell("SESSIONS", "5"), SummaryCell("FOCUS DAYS", "6"),
                SummaryCell("LONGEST STREAK", "3 days"), SummaryCell("TOP CATEGORY", "Study", "3h 30m"),
                SummaryCell("BEST TIME", "Tuesdays", "7–9 pm"),
            ),
            summary.cells,
        )
    }

    @Test
    fun `a finished month says how it compares`() {
        val cards = recapCards(calculator.of(history, december, day(1, 2, 2027), zone)!!, zone)
        assertEquals("367% more than November", (cards[1] as RecapCard.Total).comparison)
        assertEquals("out of 31", (cards.first { it is RecapCard.FocusDays } as RecapCard.FocusDays).line)
    }

    @Test
    fun `a year's cards show its months`() {
        val cards = recapCards(calculator.of(history, RecapPeriod.Year(2026), today, zone)!!, zone)
        assertEquals("2026", (cards[0] as RecapCard.Cover).title)
        assertEquals("YOUR YEAR IN FOCUS", (cards[0] as RecapCard.Cover).overline)
        assertEquals("Jan 1 – Dec 23", (cards[0] as RecapCard.Cover).span)
        val total = cards[1] as RecapCard.Total
        assertEquals(12, total.bars.size)
        assertEquals("D", total.barLabels[11])
        assertEquals(11, total.best)
        assertEquals("Best month · December · 7h 00m", total.note)
        val days = cards.first { it is RecapCard.FocusDays } as RecapCard.FocusDays
        assertEquals("out of 357 so far", days.line)
        val grid = days.grid as DayGrid.Year
        assertEquals(listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31), grid.months.map { it.size })
        val summary = cards.last() as RecapCard.Summary
        assertEquals("YEAR IN FOCUS · 2026", summary.overline)
        assertEquals("My year in focus", summary.title)
    }

    @Test
    fun `cards with nothing to show are left out`() {
        // January 2027: one short Study session, no streak, nothing new in the trophy case.
        val more = history + session(8, day(1, 12, 2027), 20, 30)
        val cards = recapCards(calculator.of(more, RecapPeriod.Month(YearMonth.of(2027, 1)), day(1, 31, 2027), zone)!!, zone)
        assertTrue(cards.none { it is RecapCard.Trophies })
        assertEquals("30m · all of your focus", (cards.first { it is RecapCard.TopCategory } as RecapCard.TopCategory).line)
        assertNull((cards.first { it is RecapCard.FocusDays } as RecapCard.FocusDays).streak)
        assertEquals(7, cards.size)
    }

    @Test
    fun `the totals sticker`() {
        val month = totalsSticker(calculator.of(history, december, today, zone)!!).totals!!
        assertEquals("December 2026", month.label)
        assertEquals("7h 00m", month.total)
        assertEquals("5 sessions · 3-day streak", month.line)
        assertEquals(31, month.bars.size)
        assertEquals(0, month.best)
        val year = totalsSticker(calculator.of(history, RecapPeriod.Year(2026), today, zone)!!).totals!!
        assertEquals("Year in Focus · 2026", year.label)
        assertEquals("7 sessions · 3-day streak", year.line)
        assertEquals(11, year.best)
        val nov = totalsSticker(calculator.of(history, november, today, zone)!!).totals!!
        assertEquals("2 sessions · 2-day streak", nov.line)
        // Without a streak of two days: the days of focus instead.
        val one = totalsSticker(calculator.of(listOf(session(1, day(12, 1), 9, 30)), december, today, zone)!!).totals!!
        assertEquals("1 session · 1 day of focus", one.line)
    }

    @Test
    fun `file names and the list's lines`() {
        assertEquals("stoic_recap_2026_12_3.png", recapFileName(december, "3", "png"))
        assertEquals("stoic_year_2026_sticker.mp4", recapFileName(RecapPeriod.Year(2026), "sticker", "mp4"))
        assertEquals("5 sessions · so far", recapRowDetail(calculator.totals(history, december, today, zone)!!))
        assertEquals("2 sessions", recapRowDetail(calculator.totals(history, november, today, zone)!!))
        assertEquals("Your Year in Focus 2026 is ready", recapsLinkSubtitle(calculator.available(history, today, zone), today))
        assertEquals("November so far, as story cards to share", recapsLinkSubtitle(listOf(november), day(11, 20)))
        assertEquals("November 2026, as story cards to share", recapsLinkSubtitle(listOf(november), day(12, 2)))
    }
}
