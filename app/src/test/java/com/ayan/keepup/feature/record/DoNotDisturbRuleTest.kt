package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 3 A3: when Stoic's Do Not Disturb rule is on, and what its switch says. */
class DoNotDisturbRuleTest {

    private fun active(phase: RecordingPhase, reason: PauseReason? = null) = RecordingState.Active(
        sessionId = 1, subject = "physics", intention = null, phase = phase,
        creditedMsBeforeCurrentSegment = 0, currentSegmentStartedAtMs = null, currentSegmentStoppedAtMs = null,
        pauseReason = reason, problem = null, segmentCount = 1,
    )

    @Test
    fun `on only while the camera records`() {
        assertTrue(doNotDisturbNow(active(RecordingPhase.RECORDING), wanted = true, accessGranted = true))
        listOf(RecordingPhase.STARTING, RecordingPhase.PAUSING, RecordingPhase.STOPPING).forEach {
            assertFalse(doNotDisturbNow(active(it), wanted = true, accessGranted = true))
        }
    }

    @Test
    fun `off during pauses, breaks, away, before and after the session`() {
        PauseReason.entries.forEach {
            assertFalse(doNotDisturbNow(active(RecordingPhase.PAUSED, it), wanted = true, accessGranted = true))
        }
        assertFalse(doNotDisturbNow(RecordingState.Idle, wanted = true, accessGranted = true))
    }

    @Test
    fun `off unless wanted and allowed`() {
        assertFalse(doNotDisturbNow(active(RecordingPhase.RECORDING), wanted = false, accessGranted = true))
        assertFalse(doNotDisturbNow(active(RecordingPhase.RECORDING), wanted = true, accessGranted = false))
    }

    @Test
    fun `the switch shows what will really happen`() {
        assertEquals(
            DoNotDisturbRowUi(checked = false, detail = "Silence notifications while recording", enabled = true),
            doNotDisturbRow(supported = true, wanted = false, accessGranted = false),
        )
        assertEquals(
            DoNotDisturbRowUi(checked = true, detail = "Silence notifications while recording", enabled = true),
            doNotDisturbRow(supported = true, wanted = true, accessGranted = true),
        )
        // Came back without allowing it, or the access was taken away later.
        assertEquals(
            DoNotDisturbRowUi(checked = false, detail = "Not allowed yet · tap to allow", enabled = true),
            doNotDisturbRow(supported = true, wanted = true, accessGranted = false),
        )
        // Allowed but switched off: nothing to say.
        assertEquals(false, doNotDisturbRow(supported = true, wanted = false, accessGranted = true).checked)
        assertEquals(
            DoNotDisturbRowUi(checked = false, detail = "Needs Android 10 or newer", enabled = false),
            doNotDisturbRow(supported = false, wanted = true, accessGranted = false),
        )
    }
}
