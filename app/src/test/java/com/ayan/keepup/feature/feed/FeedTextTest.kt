package com.ayan.keepup.feature.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

/** S2: a feed card says the day and the part of the day only, never a clock time. */
class FeedTextTest {
    private val today = LocalDate.of(2026, 12, 26) // a Saturday

    @Test
    fun dayLabels() {
        assertEquals("Today", feedDayLabel(today, today))
        assertEquals("Yesterday", feedDayLabel(today.minusDays(1), today))
        assertEquals("Monday", feedDayLabel(LocalDate.of(2026, 12, 21), today))
        assertEquals("Dec 19", feedDayLabel(LocalDate.of(2026, 12, 19), today))
        assertEquals("Dec 30, 2025", feedDayLabel(LocalDate.of(2025, 12, 30), today))
    }

    @Test
    fun whenLineHasNoClockTime() {
        assertEquals("Today · Evening", feedWhenLine(today, "Evening", today))
        assertEquals("Yesterday · Late night", feedWhenLine(today.minusDays(1), "Late Night", today))
        val card = FeedCardUi("c", "u", "Ana", feedWhenLine(today, "Evening", today), "Evening Study", "Study", "2h 05m", 1, 10, List(12) { 1f })
        val spoken = feedCardDescription(card)
        assertEquals("Ana, Today · Evening. Evening Study, Study. 2h 05m of focus, 1 pause, 10 min of breaks. No kudos yet.", spoken)
        assertFalse(Regex("\\d{1,2}:\\d{2}|\\b(am|pm)\\b").containsMatchIn(spoken))
    }

    @Test
    fun offlineLine() {
        assertEquals("You're offline. Your friends' sessions show once you're connected.", feedOfflineText(null))
        assertEquals("You're offline. Showing what was shared up to 12 minutes ago.", feedOfflineText(12))
        assertEquals("You're offline. Showing what was shared up to 2 h ago.", feedOfflineText(130))
    }

    @Test
    fun `kudos lines count people and never name other followers`() {
        assertEquals("No kudos yet", feedKudosLine(0, given = false))
        assertEquals("Kudos from 1 person", feedKudosLine(1, given = false))
        assertEquals("Kudos from 3 people", feedKudosLine(3, given = false))
        assertEquals("Kudos from you", feedKudosLine(1, given = true))
        assertEquals("Kudos from you and 1 other", feedKudosLine(2, given = true))
        assertEquals("Kudos from you and 4 others", feedKudosLine(5, given = true))
        assertEquals("Give Ana kudos", kudosActionLabel("Ana", given = false))
        assertEquals("Take back your kudos", kudosActionLabel("Ana", given = true))
        val four = StudioKudosUi(listOf("Ana", "Ben", "Cleo", "Dev").mapIndexed { i, n -> KudosPersonUi("p$i", n, "Today") })
        assertEquals("Kudos from 4 people", four.title)
        assertEquals("Ana, Ben and 2 others", four.names)
        assertEquals("Kudos from 1 person", StudioKudosUi(four.people.take(1)).title)
    }
}
