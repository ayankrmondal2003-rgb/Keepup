package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.Journey
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.usecase.Tier1Fixtures.millis
import com.ayan.keepup.domain.usecase.Tier1Fixtures.session
import com.ayan.keepup.domain.usecase.Tier1Fixtures.zone
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTitlerTest {
    private val day = LocalDate.of(2026, 12, 22)

    @Test
    fun `automatic titles from time of day and category`() {
        assertEquals("Morning Study", SessionTitler.title(session(1, day, 8, 30), zone))
        assertEquals("Afternoon Deep Work", SessionTitler.title(session(1, day, 14, 30, subject = "deep work"), zone))
        assertEquals("Evening Reading", SessionTitler.title(session(1, day, 19, 30, subject = "Reading"), zone))
        assertEquals("Night Physics", SessionTitler.title(session(1, day, 22, 30, subject = "physics"), zone))
        assertEquals("Late Night JEE Prep", SessionTitler.title(session(1, day, 1, 30, subject = "JEE prep"), zone))
        assertEquals("Morning Study", SessionTitler.title(session(1, day, 8, 30, subject = "  "), zone))
    }

    @Test
    fun `own title wins unless blank`() {
        assertEquals("Chapter 7 done", SessionTitler.title(session(1, day, 8, 30).copy(title = " Chapter 7 done "), zone))
        assertEquals("Morning Study", SessionTitler.title(session(1, day, 8, 30).copy(title = " "), zone))
    }
}

class JourneyTest {
    @Test
    fun `day N counts calendar days from the start day as day 1`() {
        val j = Journey(name = "JEE prep", startDate = LocalDate.of(2026, 11, 6), examDate = LocalDate.of(2027, 1, 23))
        assertEquals(1, j.dayNumber(LocalDate.of(2026, 11, 6)))
        assertEquals(47, j.dayNumber(LocalDate.of(2026, 12, 22)))
        assertEquals(0, j.dayNumber(LocalDate.of(2026, 11, 5)))
        assertEquals(32, j.daysToExam(LocalDate.of(2026, 12, 22)))
        assertEquals(0, j.daysToExam(LocalDate.of(2027, 1, 23)))
        assertNull(j.daysToExam(LocalDate.of(2027, 1, 24)))
        assertNull(j.copy(examDate = null).daysToExam(LocalDate.of(2026, 12, 22)))
    }
}

class PeriodTotalsTest {
    private val today = LocalDate.of(2026, 12, 23) // Wednesday

    @Test
    fun `week month and year totals with a category goal`() {
        val sessions = listOf(
            session(1, LocalDate.of(2026, 12, 21), 9, 120), // Monday, this week
            session(2, LocalDate.of(2026, 12, 20), 9, 60, subject = "Reading"), // last Sunday
            session(3, LocalDate.of(2026, 1, 2), 9, 30), // this year
            session(4, LocalDate.of(2025, 12, 31), 9, 30), // last year
        )
        val week = PeriodTotals.progress(Goal(period = GoalPeriod.WEEK, targetMinutes = 240), sessions, today, zone)
        assertEquals(7200, week.seconds)
        assertEquals(LocalDate.of(2026, 12, 21), week.firstDay)
        assertEquals(0.5f, week.fraction)
        val month = PeriodTotals.progress(Goal(period = GoalPeriod.MONTH, category = "reading ", targetMinutes = 60), sessions, today, zone)
        assertEquals(3600, month.seconds)
        assertTrue(month.reached)
        assertEquals(1f, month.fraction)
        assertEquals((120 + 60 + 30) * 60L, PeriodTotals.progress(Goal(period = GoalPeriod.YEAR, targetMinutes = 1), sessions, today, zone).seconds)
    }
}

class FocusLineTest {
    private val day = LocalDate.of(2026, 12, 22)
    private fun event(id: Long, minute: Int, type: SessionEventType, reason: String? = null) =
        SessionEvent(id, 1, millis(day, 10, minute), type, reason)

    @Test
    fun `pauses and breaks split the line`() {
        val s = session(1, day, 10, 60)
        val events = listOf(
            event(1, 0, SessionEventType.SESSION_STARTED),
            event(2, 20, SessionEventType.PAUSED),
            event(3, 25, SessionEventType.RESUMED),
            event(4, 40, SessionEventType.PAUSED, "BREAK 5 min"),
            event(5, 50, SessionEventType.RESUMED),
            event(6, 60, SessionEventType.SESSION_STOPPED),
        )
        val spans = FocusLine.spans(s, events)
        assertEquals(listOf(SpanKind.FOCUS, SpanKind.PAUSE, SpanKind.FOCUS, SpanKind.BREAK, SpanKind.FOCUS), spans.map { it.kind })
        assertEquals(listOf(20L, 5L, 15L, 10L, 10L), spans.map { it.durationMillis / 60_000 })
        val blocks = FocusLine.blocks(spans, 4) // 15 minutes each
        assertEquals(4, blocks.size)
        assertEquals(1f, blocks[0], 0.001f)
        assertEquals(10f / 15, blocks[1], 0.001f) // 15–30: pause 20–25
        assertEquals(10f / 15, blocks[2], 0.001f) // 30–45: break from 40
        assertEquals(10f / 15, blocks[3], 0.001f) // 45–60: break until 50
    }

    @Test
    fun `leaving the app is a pause and an unfinished pause runs to the end`() {
        val s = session(1, day, 10, 30)
        val spans = FocusLine.spans(s, listOf(event(1, 10, SessionEventType.APP_BACKGROUNDED)))
        assertEquals(listOf(SpanKind.FOCUS, SpanKind.PAUSE), spans.map { it.kind })
        assertEquals(20L, spans[1].durationMillis / 60_000)
        assertTrue(FocusLine.spans(s.copy(endTimeMillis = s.startTimeMillis), emptyList()).isEmpty())
    }
}

class FocusQualityTest {
    private val day = LocalDate.of(2026, 12, 22)

    @Test
    fun `an unbroken hour is deep focus`() {
        val q = FocusQuality.score(session(1, day, 10, 60), SessionStats(0, 0))!!
        assertEquals(100, q.score)
        assertEquals("Deep focus", q.words)
    }

    @Test
    fun `pauses, lost time and interruptions lower it gently`() {
        // 60 min span, 50 credited (10 lost), 2 pauses in 50 min of focus, cut short.
        val s = session(1, day, 10, 60, credited = 50 * 60).copy(interruptionReason = InterruptionReason.PROCESS_DIED)
        val q = FocusQuality.score(s, SessionStats(pauses = 2, breakMinutes = 0))!!
        // 100 − 40·(1 − 50/60) − 8·2/(50/60) − 10 = 100 − 6.67 − 19.2 − 10 = 64.1
        assertEquals(64, q.score)
        assertEquals("Good focus", q.words)
    }

    @Test
    fun `breaks are not lost time, short sessions get a little less, under a minute gets nothing`() {
        // 70 min span with a 10-min break and 60 credited: no loss.
        val q = FocusQuality.score(session(1, day, 10, 70, credited = 60 * 60), SessionStats(0, 10))!!
        assertEquals(100, q.score)
        // 6 minutes: 10·(1 − 6/15) = 6 off.
        assertEquals(94, FocusQuality.score(session(1, day, 10, 6), SessionStats(0, 0))!!.score)
        assertNull(FocusQuality.score(session(1, day, 10, 1, credited = 59), SessionStats(0, 0)))
        assertEquals("Focus in short bursts", FocusQuality.words(30))
        assertEquals("Steady focus", FocusQuality.words(82))
    }
}

class StreakFreezeTest {
    private val calc = StreakCalculator()
    private val today = LocalDate.of(2026, 12, 22)
    private fun days(vararg offsets: Long) = offsets.associate { today.minusDays(it) to 3600L }

    @Test
    fun `a frozen day bridges the streak without adding to it`() {
        val byDay = days(0, 2, 3, 4) // missed yesterday
        assertEquals(1, calc.currentStreak(byDay, today))
        assertEquals(4, calc.currentStreak(byDay, today, frozen = setOf(today.minusDays(1))))
        assertEquals(4, calc.longestStreak(byDay, frozen = setOf(today.minusDays(1))))
        assertEquals(3, calc.longestStreak(byDay))
    }

    @Test
    fun `freeze candidate is yesterday once a month`() {
        val byDay = days(2, 3)
        assertEquals(today.minusDays(1), calc.freezeCandidate(byDay, today, emptySet()))
        assertNull(calc.freezeCandidate(byDay, today, setOf(LocalDate.of(2026, 12, 3))))
        assertNull(calc.freezeCandidate(days(1, 2), today, emptySet())) // yesterday was studied
        assertNull(calc.freezeCandidate(days(3), today, emptySet())) // nothing to save
    }
}

class WeeklyStreakTest {
    private val wednesday = LocalDate.of(2026, 12, 23)
    private fun studied(vararg days: LocalDate) = days.associateWith { 3600L }

    @Test
    fun `weeks with three focus days in a row`() {
        val lastWeek = LocalDate.of(2026, 12, 14)
        val weekBefore = LocalDate.of(2026, 12, 7)
        val byDay = studied(
            lastWeek, lastWeek.plusDays(2), lastWeek.plusDays(6),
            weekBefore, weekBefore.plusDays(1), weekBefore.plusDays(2),
            LocalDate.of(2026, 11, 30), // one day only: breaks it
            LocalDate.of(2026, 12, 21), // this week: 1 so far
        )
        assertEquals(2, WeeklyStreak.current(byDay, wednesday))
        assertEquals(1, WeeklyStreak.daysThisWeek(byDay, wednesday))
        val more = byDay + studied(LocalDate.of(2026, 12, 22), wednesday)
        assertEquals(3, WeeklyStreak.current(more, wednesday))
        assertEquals(0, WeeklyStreak.current(more, wednesday, targetDays = 7))
    }
}

class RecordsAndMilestonesTest {
    private val calc = RecordsCalculator(StreakCalculator())
    private val milestones = MilestoneDetector(StreakCalculator())
    private val d = LocalDate.of(2026, 12, 14) // Monday

    @Test
    fun `records and which ones a new session beats`() {
        val history = listOf(
            session(1, d, 9, 90),
            session(2, d.plusDays(1), 7, 30),
            session(3, d.plusDays(2), 9, 0, credited = 30), // under a minute: ignored
        )
        val before = calc.records(history, zone)
        assertEquals(SessionRecord(1, 5400), before.longestSession)
        assertEquals(StartRecord(2, LocalTime.of(7, 0)), before.earliestStart)
        assertEquals(DayRecord(d, 5400), before.bestDay)
        assertEquals(DayRecord(d, 7200), before.bestWeek)
        assertEquals(2, before.longestStreak)
        assertEquals(CountRecord(d, 2), before.mostSessionsInWeek)

        val after = calc.records(history + session(4, d.plusDays(2), 6, 120), zone)
        assertEquals(
            listOf(RecordKind.LONGEST_SESSION, RecordKind.BEST_DAY, RecordKind.BEST_WEEK, RecordKind.LONGEST_STREAK, RecordKind.EARLIEST_START, RecordKind.MOST_SESSIONS_IN_WEEK),
            calc.newRecords(before, after),
        )
        // A tie is not a new record; the very first session sets none.
        assertTrue(calc.newRecords(before, calc.records(history + session(5, d.plusDays(10), 9, 90), zone)).none { it == RecordKind.LONGEST_SESSION })
        assertTrue(calc.newRecords(calc.records(emptyList(), zone), calc.records(history.take(1), zone)).isEmpty())
    }

    @Test
    fun `earliest start counts the day from 5 am, so late-night starts are late`() {
        val night = session(1, d, 23, 20, minute = 10) // 11:10 pm
        val before = calc.records(listOf(night), zone)

        // 2 am is later in the focus day than 11:10 pm: no record.
        val twoAm = calc.records(listOf(night, session(2, d.plusDays(1), 2, 20)), zone)
        assertEquals(StartRecord(1, LocalTime.of(23, 10)), twoAm.earliestStart)
        assertTrue(RecordKind.EARLIEST_START !in calc.newRecords(before, twoAm))

        // 4:59 am is the latest possible start, 5:00 am the earliest.
        val lateNight = calc.records(listOf(session(3, d, 4, 20, minute = 59), night), zone)
        assertEquals(StartRecord(1, LocalTime.of(23, 10)), lateNight.earliestStart)
        val fiveAm = calc.records(listOf(night, session(4, d.plusDays(1), 5, 20)), zone)
        assertEquals(StartRecord(4, LocalTime.of(5, 0)), fiveAm.earliestStart)
        assertTrue(RecordKind.EARLIEST_START in calc.newRecords(before, fiveAm))
    }

    @Test
    fun `milestones reached once and only new ones are returned`() {
        val week = (0L..6L).map { session(10 + it, d.plusDays(it), 9, 100) } // 7-day streak, 11h40m
        val reached = milestones.reached(week + session(30, d.plusDays(8), 9, 125), zone)
        assertEquals(
            setOf(Milestone.FIRST_SESSION, Milestone.FIRST_TWO_HOUR_SESSION, Milestone.HOURS_10, Milestone.STREAK_7),
            reached,
        )
        assertEquals(
            listOf(Milestone.HOURS_10, Milestone.STREAK_7),
            milestones.newlyReached(week, zone, celebratedKeys = setOf("first_session")),
        )
        assertTrue(milestones.reached(listOf(session(1, d, 9, 0, credited = 30)), zone).isEmpty())
    }
}
