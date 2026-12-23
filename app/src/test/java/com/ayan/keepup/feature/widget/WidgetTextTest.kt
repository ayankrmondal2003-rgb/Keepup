package com.ayan.keepup.feature.widget

import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Phase 3 A6: the home-screen widget's texts. */
class WidgetTextTest {

    @Test
    fun `today against the daily goal`() {
        val ui = widgetUi(todaySeconds = 2 * 3600 + 600, dailyGoalMinutes = 360, streak = 5, session = WidgetSession.NONE)
        assertEquals("2h 10m", ui.today)
        assertEquals("3h 50m to go", ui.goalLine)
        assertEquals(7800f / 21600f, ui.goalFraction, 0.0001f)
        assertEquals("5-day streak", ui.streak)
        assertEquals("Start session", ui.button)
        assertEquals("Start", ui.shortButton)
    }

    @Test
    fun `nothing yet, and the goal reached`() {
        val empty = widgetUi(0, dailyGoalMinutes = 120, streak = 0, session = WidgetSession.NONE)
        assertEquals("0m", empty.today)
        assertEquals("2h 00m to go", empty.goalLine)
        assertEquals(0f, empty.goalFraction)
        assertNull(empty.streak)

        val done = widgetUi(3 * 3600, dailyGoalMinutes = 120, streak = 1, session = WidgetSession.NONE)
        assertEquals("Daily goal reached", done.goalLine)
        assertEquals(1f, done.goalFraction)
        assertEquals("1-day streak", done.streak)
    }

    @Test
    fun `an open session changes the line and the button`() {
        val paused = widgetUi(600, 360, 2, WidgetSession.PAUSED)
        assertEquals("Your session is paused", paused.goalLine)
        assertEquals("Resume", paused.button)
        assertEquals("Resume", paused.shortButton)
        val recording = widgetUi(600, 360, 2, WidgetSession.RECORDING)
        assertEquals("Recording now", recording.goalLine)
        assertEquals("Open session", recording.button)
        assertEquals("Open", recording.shortButton)
    }

    @Test
    fun `session state from the engine`() {
        fun active(phase: RecordingPhase) = RecordingState.Active(
            sessionId = 1, subject = "physics", intention = null, phase = phase,
            creditedMsBeforeCurrentSegment = 0, currentSegmentStartedAtMs = null, currentSegmentStoppedAtMs = null,
            pauseReason = if (phase == RecordingPhase.PAUSED) PauseReason.BACKGROUND else null, problem = null, segmentCount = 1,
        )
        assertEquals(WidgetSession.NONE, widgetSession(RecordingState.Idle))
        assertEquals(WidgetSession.RECORDING, widgetSession(active(RecordingPhase.RECORDING)))
        assertEquals(WidgetSession.RECORDING, widgetSession(active(RecordingPhase.STARTING)))
        assertEquals(WidgetSession.PAUSED, widgetSession(active(RecordingPhase.PAUSED)))
        assertEquals(WidgetSession.PAUSED, widgetSession(active(RecordingPhase.PAUSING)))
    }
}
