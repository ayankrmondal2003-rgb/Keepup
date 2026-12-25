package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.recording.BreakKind
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState
import com.ayan.keepup.domain.recording.TimerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BreakScreenTest {
    private val minute = 60_000L
    private val pomodoro = TimerPlan.Pomodoro(25 * minute, 5 * minute, 4, 15 * minute)

    private fun paused(reason: PauseReason, timer: TimerStatus) = RecordingState.Active(
        sessionId = 1, subject = "physics", intention = null, phase = RecordingPhase.PAUSED,
        creditedMsBeforeCurrentSegment = minute, currentSegmentStartedAtMs = null, currentSegmentStoppedAtMs = null,
        pauseReason = reason, problem = null, segmentCount = 1, timer = timer,
    )

    @Test
    fun `a picked break counts down from 05 00 with every tick sage`() {
        val timer = TimerStatus(TimerPlan.Stopwatch, breakKind = BreakKind.PICKED, breakEndsAtMs = 1_000_000)
        assertEquals(
            BreakScreen.Countdown("05", "00", "of 5 min", 60, "Recording is paused.", "Resume now"),
            breakScreen(paused(PauseReason.BREAK, timer), 1_000_000 - 5 * minute, pickedMinutes = 5),
        )
        // Rounded up: 4:59.2 left still shows 05:00, 0.4 s left shows 00:01.
        assertEquals("05", (breakScreen(paused(PauseReason.BREAK, timer), 1_000_000 - 299_200, 5) as BreakScreen.Countdown).minutes)
        assertEquals("01", (breakScreen(paused(PauseReason.BREAK, timer), 1_000_000 - 400, 5) as BreakScreen.Countdown).seconds)
    }

    @Test
    fun `a tick goes grey after each sixtieth of the break`() {
        val timer = TimerStatus(TimerPlan.Stopwatch, breakKind = BreakKind.PICKED, breakEndsAtMs = 1_000_000)
        fun ticks(leftMs: Long) = (breakScreen(paused(PauseReason.BREAK, timer), 1_000_000 - leftMs, 10) as BreakScreen.Countdown).ticksLeft
        assertEquals(60, ticks(10 * minute))
        assertEquals(59, ticks(10 * minute - 10_000)) // 10 s = 1/60 of 10 min gone
        assertEquals(30, ticks(5 * minute))
        assertEquals(1, ticks(400))
        assertEquals(0, ticks(0))
    }

    @Test
    fun `a picked break that is over shows Break complete`() {
        val timer = TimerStatus(TimerPlan.Stopwatch, breakKind = BreakKind.PICKED, breakEndsAtMs = 1_000_000, breakComplete = true)
        assertEquals(BreakScreen.Complete("of 10 min"), breakScreen(paused(PauseReason.BREAK, timer), 2_000_000, pickedMinutes = 10))
    }

    @Test
    fun `pomodoro breaks say what comes next`() {
        val short = TimerStatus(pomodoro, round = 2, breakKind = BreakKind.SHORT, breakEndsAtMs = 1_000_000)
        assertEquals(
            BreakScreen.Countdown("03", "00", "of 5 min", 36, "Recording is paused. Round 3 starts by itself.", "Resume now"),
            breakScreen(paused(PauseReason.BREAK, short), 1_000_000 - 3 * minute, pickedMinutes = 10),
        )
        val long = TimerStatus(pomodoro, round = 4, breakKind = BreakKind.LONG, breakEndsAtMs = 1_000_000)
        val screen = breakScreen(paused(PauseReason.BREAK, long), 1_000_000 - 15 * minute, pickedMinutes = 5) as BreakScreen.Countdown
        assertEquals("15", screen.minutes)
        assertEquals("of 15 min", screen.lengthLine)
        assertEquals(60, screen.ticksLeft)
        assertEquals("All 4 rounds done. The session ends after this break.", screen.line)
        assertEquals("Keep going", screen.resumeLabel)
    }

    @Test
    fun `no break screen for other pauses`() {
        assertNull(breakScreen(paused(PauseReason.USER, TimerStatus(TimerPlan.Stopwatch)), 0, 5))
        assertNull(breakScreen(paused(PauseReason.BACKGROUND, TimerStatus(TimerPlan.Stopwatch)), 0, 5))
    }
}
