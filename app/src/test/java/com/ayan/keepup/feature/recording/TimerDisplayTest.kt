package com.ayan.keepup.feature.recording

import com.ayan.keepup.core.designsystem.component.DotState.Current
import com.ayan.keepup.core.designsystem.component.DotState.Done
import com.ayan.keepup.core.designsystem.component.DotState.Upcoming
import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.recording.BreakKind
import com.ayan.keepup.domain.recording.TimerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerDisplayTest {
    private val minute = 60_000L
    private val pomodoro = TimerPlan.Pomodoro(25 * minute, 5 * minute, 4, 15 * minute)

    @Test
    fun `stopwatch shows the subject and the time studied with goal dots`() {
        val d = timerDisplay("physics", TimerStatus(TimerPlan.Stopwatch), 42 * minute, 0)
        assertEquals(TimerDisplay("physics", 42 * minute, null, countsDown = false), d)
    }

    @Test
    fun `countdown counts the focus time still to go`() {
        val d = timerDisplay("physics", TimerStatus(TimerPlan.Countdown(180 * minute)), 60 * minute, 0)
        assertEquals(120 * minute, d.bigMs)
        assertTrue(d.countsDown)
        assertNull(d.roundDots)
    }

    @Test
    fun `pomodoro shows the round, minutes left and one dot per round`() {
        val d = timerDisplay("physics", TimerStatus(pomodoro, round = 2), 37 * minute + 30_000, 0)
        assertEquals("round 2 of 4 · 13 min left", d.line)
        assertEquals(37 * minute + 30_000, d.bigMs)
        assertEquals(listOf(Done, Current, Upcoming, Upcoming), d.roundDots)
    }

    @Test
    fun `a break counts down and marks the round just finished as done`() {
        val status = TimerStatus(pomodoro, round = 2, breakKind = BreakKind.SHORT, breakEndsAtMs = 1_000_000)
        val d = timerDisplay("physics", status, 50 * minute, 1_000_000 - 3 * minute)
        assertEquals("short break · round 3 next", d.line)
        assertEquals(3 * minute, d.bigMs)
        assertTrue(d.countsDown)
        assertEquals(listOf(Done, Done, Upcoming, Upcoming), d.roundDots)

        val long = TimerStatus(pomodoro, round = 4, breakKind = BreakKind.LONG, breakEndsAtMs = 1_000_000)
        assertEquals("long break · all 4 rounds done", timerDisplay("physics", long, 100 * minute, 0).line)
    }

    @Test
    fun `minutes left round up`() {
        assertEquals("1 min left", minutesLeft(1_000))
        assertEquals("25 min left", minutesLeft(25 * minute))
        assertEquals("almost there", minutesLeft(0))
    }
}
