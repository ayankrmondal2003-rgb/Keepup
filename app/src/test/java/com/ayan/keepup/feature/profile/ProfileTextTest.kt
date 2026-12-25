package com.ayan.keepup.feature.profile

import com.ayan.keepup.domain.usecase.RecapPeriod
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileTextTest {
    @Test
    fun `Figma's example, six days`() {
        assertEquals("6-day streak", streakTitle(6))
        assertEquals("One focus day from a full week", streakSubtitle(6, studiedToday = true))
        assertEquals("6 / 7", streakPill(6))
    }

    @Test
    fun `no streak and not yet today`() {
        assertEquals("No streak yet", streakTitle(0))
        assertEquals("Focus for a minute today to start one", streakSubtitle(0, studiedToday = false))
        assertEquals("0 / 7", streakPill(0))
        assertEquals("Focus today to keep it going", streakSubtitle(4, studiedToday = false))
    }

    @Test
    fun `weeks`() {
        assertEquals("4 focus days from a full week", streakSubtitle(3, studiedToday = true))
        assertEquals("A full week of focus", streakSubtitle(7, studiedToday = true))
        assertEquals("7 / 7", streakPill(7))
        assertEquals("1 / 7", streakPill(8))
        assertEquals("6 focus days from another full week", streakSubtitle(8, studiedToday = true))
        assertEquals("One focus day from another full week", streakSubtitle(13, studiedToday = true))
        assertEquals("2 full weeks in a row", streakSubtitle(14, studiedToday = true))
        assertEquals("7 / 7", streakPill(14))
    }

    // ---- Weekly streak and streak freeze (T7) ----

    @Test
    fun `weekly streak lines`() {
        assertEquals("No weekly streak yet", weeklyStreakTitle(0))
        assertEquals("4-week streak", weeklyStreakTitle(4))
        assertEquals("2 more focus days this week to start one", weeklyStreakSubtitle(0, daysThisWeek = 1, target = 3, daysStillPossible = 5))
        assertEquals("1 more focus day this week to keep it", weeklyStreakSubtitle(4, daysThisWeek = 2, target = 3, daysStillPossible = 2))
        assertEquals("Done for this week · rest days won't break it", weeklyStreakSubtitle(5, daysThisWeek = 4, target = 3, daysStillPossible = 3))
        assertEquals("Out of reach this week · a new week starts Monday", weeklyStreakSubtitle(4, daysThisWeek = 0, target = 3, daysStillPossible = 2))
        assertEquals("2 / 3", weeklyStreakPill(2, 3))
        assertEquals("3 / 3", weeklyStreakPill(5, 3))
    }

    @Test
    fun `streak freeze lines`() {
        val dec22 = java.time.LocalDate.of(2026, 12, 22)
        assertEquals("Save your 5-day streak", freezeOfferTitle(5))
        assertEquals("You missed yesterday. Use December's streak freeze to keep it going.", freezeOfferBody(dec22))
        assertEquals("1 streak freeze left in December · it can save a missed day", freezeStatus(null, dec22.plusDays(1)))
        assertEquals("December's freeze saved Dec 22 · next one in January", freezeStatus(dec22, dec22.plusDays(1)))
    }

    // ---- Momentum (M6) ----

    @Test
    fun `freeze line split into title and line`() {
        val dec22 = java.time.LocalDate.of(2026, 12, 22)
        assertEquals("1 streak freeze left in December" to "It can save a missed day", freezeStatusLines(null, dec22))
        assertEquals("December's freeze saved Dec 22" to "Next one in January", freezeStatusLines(dec22, dec22.plusDays(1)))
    }

    @Test
    fun `recap box picks the freshest recap`() {
        val today = java.time.LocalDate.of(2026, 12, 25)
        val dec = RecapPeriod.Month(java.time.YearMonth.of(2026, 12))
        val nov = RecapPeriod.Month(java.time.YearMonth.of(2026, 11))
        assertEquals(RecapBoxUi("Week", "Your week in focus", "Ready to share"), profileRecapBox(listOf(RecapPeriod.Year(2026), dec), today, freshWrap = true))
        assertEquals(RecapBoxUi("2026", "Year in Focus", "Your recap is ready"), profileRecapBox(listOf(RecapPeriod.Year(2026), dec), today, freshWrap = false))
        assertEquals(RecapBoxUi("Dec", "December so far", "As story cards to share"), profileRecapBox(listOf(dec, nov), today.minusDays(24), freshWrap = false))
        assertEquals(RecapBoxUi("Nov", "November 2026", "As story cards to share"), profileRecapBox(listOf(nov), today.minusDays(24), freshWrap = false))
        assertEquals(RecapBoxUi("2025", "Year in Focus", "Your recap is ready"), profileRecapBox(listOf(RecapPeriod.Year(2025)), java.time.LocalDate.of(2026, 3, 1), freshWrap = false))
        assertEquals(null, profileRecapBox(emptyList(), today, freshWrap = false))
    }

    @Test
    fun `trophy line`() {
        assertEquals("4 badges · 6 records", trophyLine(4, 6))
        assertEquals("1 badge · 1 record", trophyLine(1, 1))
        assertEquals("Badges for your first session, hours and streaks", trophyLine(0, 0))
    }
}
