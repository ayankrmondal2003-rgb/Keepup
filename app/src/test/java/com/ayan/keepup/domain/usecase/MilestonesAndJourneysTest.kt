package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Journey
import com.ayan.keepup.domain.model.JourneyStamp
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.usecase.Tier1Fixtures.session
import com.ayan.keepup.domain.usecase.Tier1Fixtures.zone
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionMilestonesTest {
    private val streaks = StreakCalculator()
    private val finder = SessionMilestones(MilestoneDetector(streaks), RecordsCalculator(streaks), streaks)
    private val tue = LocalDate.of(2026, 12, 1)

    private fun keys(session: ProductivitySession, history: List<ProductivitySession>) = finder.of(session, history, zone).map { it.key }

    @Test
    fun `the first counted session is the first session, once, and a few seconds earn nothing`() {
        val tiny = session(1, tue, 8, 0, credited = 30)
        val first = session(2, tue, 9, 40)
        val second = session(3, tue.plusDays(1), 9, 30)
        val all = listOf(tiny, first, second)
        assertEquals(emptyList<String>(), keys(tiny, all))
        val card = finder.of(first, all, zone).single()
        assertEquals(MilestoneCard(Milestone.FIRST_SESSION.key, MilestoneCard.Kind.MILESTONE, "1st", "Your first session", "Day one · 40m of focus"), card)
        assertEquals(emptyList<String>(), keys(second, all)) // shorter, same week: nothing new
    }

    @Test
    fun `a first 2-hour session says so instead of longest session, and an old session keeps its cards`() {
        val a = session(1, tue, 9, 60)
        val b = session(2, tue.plusDays(1), 9, 120)
        val c = session(3, tue.plusDays(2), 9, 150)
        val all = listOf(c, a, b) // any order
        assertEquals(listOf(Milestone.FIRST_TWO_HOUR_SESSION.key), keys(b, all)) // no longest-session or best-day repeat
        val longest = finder.of(c, all, zone).single()
        assertEquals(RecordKind.LONGEST_SESSION.key, longest.key)
        assertEquals("Longest session yet", longest.title)
        assertEquals("2h 30m · up from 2h 00m", longest.detail)
        assertEquals(MilestoneCard.Kind.RECORD, longest.kind)
    }

    @Test
    fun `best day only when several sessions add up to it, once per day`() {
        val monday = session(1, tue, 9, 90)
        val morning = session(2, tue.plusDays(1), 9, 60)
        val evening = session(3, tue.plusDays(1), 18, 45) // 1h 45m that day: beats 1h 30m
        val late = session(4, tue.plusDays(1), 21, 30) // same day grows again: no second card
        val all = listOf(monday, morning, evening, late)
        val best = finder.of(evening, all, zone).single()
        assertEquals("Best day yet", best.title)
        assertEquals("1h 45m · up from 1h 30m", best.detail)
        assertEquals(emptyList<String>(), keys(late, all))
    }

    @Test
    fun `hours milestones count every session so far, biggest first`() {
        val days = (0L until 4L).map { session(it + 1, tue.plusDays(it), 9, 180) } // 3 h a day
        assertEquals(listOf(Milestone.FIRST_TWO_HOUR_SESSION.key, Milestone.FIRST_SESSION.key), keys(days[0], days))
        assertEquals(emptyList<String>(), keys(days[2], days)) // 9 h
        val ten = finder.of(days[3], days, zone).first()
        assertEquals("10h", ten.badge)
        assertEquals("10 hours of focus", ten.title)
        assertEquals("Across 4 sessions since Dec 1", ten.detail)
    }

    @Test
    fun `a 7-day streak is one milestone, and the longest-streak record shows once per streak`() {
        // Two days, a gap, then seven days in a row.
        val early = listOf(session(1, tue, 9, 20), session(2, tue.plusDays(1), 9, 20))
        val run = (0L until 7L).map { session(10 + it, tue.plusDays(3 + it), 9, 20) }
        val all = early + run
        assertEquals(emptyList<String>(), keys(run[1], all)) // ties the old 2-day streak
        assertEquals(listOf(RecordKind.LONGEST_STREAK.key), keys(run[2], all)) // 3 days: passes it
        assertEquals(emptyList<String>(), keys(run[3], all)) // the same streak growing
        val seven = finder.of(run[6], all, zone)
        assertEquals(listOf(Milestone.STREAK_7.key), seven.map { it.key })
        assertEquals("7-day streak", seven.single().title)
    }

    @Test
    fun `an earlier start than ever is a record`() {
        val a = session(1, tue, 9, 30)
        val b = session(2, tue.plusDays(1), 6, 20, minute = 30)
        val card = finder.of(b, listOf(a, b), zone).single()
        assertEquals("Earliest start yet", card.title)
        assertEquals("Started at 6:30 am · before 9:00 am", card.detail)
    }
}

class JourneyStampTest {
    private val journey = Journey(name = "JEE prep", startDate = LocalDate.of(2026, 11, 6), examDate = LocalDate.of(2027, 1, 23))

    @Test
    fun `a session's day in the journey, and nothing outside it`() {
        val stamp = journey.stampOn(LocalDate.of(2026, 12, 22))!!
        assertEquals("Day 47 of JEE prep", stamp.dayLine)
        assertEquals("32 days to go", stamp.countdown)
        assertEquals("Exam day", journey.stampOn(LocalDate.of(2027, 1, 23))!!.countdown)
        assertEquals("1 day to go", journey.stampOn(LocalDate.of(2027, 1, 22))!!.countdown)
        assertNull(journey.stampOn(LocalDate.of(2026, 11, 5))) // before it started
        assertNull(journey.stampOn(LocalDate.of(2027, 1, 24))) // after the exam
        val open = journey.copy(examDate = null).stampOn(LocalDate.of(2027, 6, 1))!!
        assertNull(open.countdown)
        assertTrue(open.day > 200)
        assertEquals("3 days to go", JourneyStamp.countdownText(3))
    }
}
