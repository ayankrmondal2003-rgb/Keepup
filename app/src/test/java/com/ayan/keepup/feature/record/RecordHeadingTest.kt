package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.recording.BreakKind
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingProblem
import com.ayan.keepup.domain.recording.RecordingState
import com.ayan.keepup.domain.recording.TimerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordHeadingTest {
    private val minute = 60_000L
    private val pomodoro = TimerPlan.Pomodoro(25 * minute, 5 * minute, 4, 15 * minute)

    /** A session with [focusMs] in closed segments, not recording a segment right now. */
    private fun active(
        focusMs: Long,
        timer: TimerStatus = TimerStatus(TimerPlan.Stopwatch),
        phase: RecordingPhase = RecordingPhase.RECORDING,
        reason: PauseReason? = null,
        problem: RecordingProblem? = null,
    ) = RecordingState.Active(
        sessionId = 1, subject = "physics", intention = null, phase = phase,
        creditedMsBeforeCurrentSegment = focusMs, currentSegmentStartedAtMs = null, currentSegmentStoppedAtMs = null,
        pauseReason = reason, problem = problem, segmentCount = 1, timer = timer,
    )

    @Test
    fun `stopwatch shows the time studied and Figma's Time-lapse line`() {
        assertEquals(RecordHeading("Recording", false, "12:45", "Time-lapse"), recordHeading(active(12 * minute + 45_000), 0))
    }

    @Test
    fun `the live segment counts too`() {
        val state = active(minute).copy(currentSegmentStartedAtMs = 1_000)
        assertEquals("1:30", recordHeading(state, 31_000).time)
    }

    @Test
    fun `countdown counts the focus time still to go, rounded up`() {
        val h = recordHeading(active(60 * minute + 500, TimerStatus(TimerPlan.Countdown(180 * minute))), 0)
        assertEquals("2:00:00", h.time)
        assertEquals("Countdown · 3 hours", h.line)
    }

    @Test
    fun `pomodoro shows the round and minutes left`() {
        val h = recordHeading(active(37 * minute + 30_000, TimerStatus(pomodoro, round = 2)), 0)
        assertEquals("37:30", h.time)
        assertEquals("Round 2 of 4 · 13 min left", h.line)
        // The drawing's bar: one round full, the second half full.
        assertEquals(RoundsBar(count = 4, done = 1, part = 0.5f), h.rounds)
    }

    @Test
    fun `the rounds bar fills at a break and when all rounds are done`() {
        val brk = TimerStatus(pomodoro, round = 2, breakKind = BreakKind.SHORT, breakEndsAtMs = 1_000_000)
        assertEquals(RoundsBar(4, 2, 0f), recordHeading(active(50 * minute, brk, RecordingPhase.PAUSED, PauseReason.BREAK), 0).rounds)
        val done = TimerStatus(pomodoro, round = 4, allRoundsDone = true)
        assertEquals(RoundsBar(4, 4, 0f), recordHeading(active(110 * minute, done), 0).rounds)
        assertEquals(null, recordHeading(active(minute), 0).rounds)
    }

    @Test
    fun `the resting screen reads the time out`() {
        assertEquals("37 minutes 24 seconds", spokenClock("37:24"))
        assertEquals("1 hour 0 minutes 5 seconds", spokenClock("1:00:05"))
        assertEquals("1 second", spokenClock("0:01"))
    }

    @Test
    fun `a pomodoro break counts down`() {
        val status = TimerStatus(pomodoro, round = 2, breakKind = BreakKind.SHORT, breakEndsAtMs = 1_000_000)
        val h = recordHeading(active(50 * minute, status, RecordingPhase.PAUSED, PauseReason.BREAK), 1_000_000 - 3 * minute)
        assertEquals(RecordHeading("On a break", true, "3:00", "Short break · round 3 next", RoundsBar(4, 2, 0f)), h)

        val long = TimerStatus(pomodoro, round = 4, breakKind = BreakKind.LONG, breakEndsAtMs = 1_000_000)
        assertEquals("Long break · all 4 rounds done", recordHeading(active(100 * minute, long, RecordingPhase.PAUSED, PauseReason.BREAK), 0).line)
    }

    @Test
    fun `pauses, saving and problems replace the line`() {
        val user = recordHeading(active(minute, phase = RecordingPhase.PAUSED, reason = PauseReason.USER), 0)
        assertEquals("Paused", user.pill)
        assertTrue(user.paused)
        assertEquals("Recording is paused", user.line)

        assertEquals("Paused while you were away", recordHeading(active(minute, phase = RecordingPhase.PAUSED, reason = PauseReason.BACKGROUND), 0).line)

        val saving = recordHeading(active(minute, phase = RecordingPhase.STOPPING), 0)
        assertEquals("Saving", saving.pill)
        assertFalse(saving.paused)

        val lost = recordHeading(active(minute, phase = RecordingPhase.PAUSED, reason = PauseReason.PROBLEM, problem = RecordingProblem.CAMERA_LOST), 0)
        assertEquals("The camera stopped. Your time is saved. Tap Resume.", lost.line)
    }

    @Test
    fun `clock and minutes left`() {
        assertEquals("0:42", clock(42_400, roundUp = false))
        assertEquals("0:43", clock(42_400, roundUp = true))
        assertEquals("1:02:45", clock(3_765_000, roundUp = false))
        assertEquals("1 min left", minutesLeft(1_000))
        assertEquals("25 min left", minutesLeft(25 * minute))
        assertEquals("almost there", minutesLeft(0))
    }
}
