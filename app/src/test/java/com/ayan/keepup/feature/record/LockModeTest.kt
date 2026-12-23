package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 3 A4: Lock mode pins Stoic for the whole session, breaks included. */
class LockModeTest {

    private fun active(phase: RecordingPhase, reason: PauseReason? = null) = RecordingState.Active(
        sessionId = 1, subject = "physics", intention = null, phase = phase,
        creditedMsBeforeCurrentSegment = 0, currentSegmentStartedAtMs = null, currentSegmentStoppedAtMs = null,
        pauseReason = reason, problem = null, segmentCount = 1,
    )

    @Test
    fun `pinned from Start to the end of the session, breaks included`() {
        RecordingPhase.entries.forEach { assertTrue(lockModeNow(active(it), wanted = true)) }
        PauseReason.entries.forEach { assertTrue(lockModeNow(active(RecordingPhase.PAUSED, it), wanted = true)) }
    }

    @Test
    fun `not before Start, after the session, or when switched off`() {
        assertFalse(lockModeNow(RecordingState.Idle, wanted = true))
        assertFalse(lockModeNow(RecordingState.Finished(sessionId = 1, subject = "physics", creditedSeconds = 60, segmentCount = 1, interruption = null), wanted = true))
        assertFalse(lockModeNow(active(RecordingPhase.RECORDING), wanted = false))
    }
}
