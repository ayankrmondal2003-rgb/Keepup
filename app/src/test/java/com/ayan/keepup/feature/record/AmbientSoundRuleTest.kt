package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState
import org.junit.Assert.assertEquals
import org.junit.Test

class AmbientSoundRuleTest {

    private fun active(phase: RecordingPhase, reason: PauseReason? = null) = RecordingState.Active(
        sessionId = 1, subject = "physics", intention = null, phase = phase,
        creditedMsBeforeCurrentSegment = 0, currentSegmentStartedAtMs = null, currentSegmentStoppedAtMs = null,
        pauseReason = reason, problem = null, segmentCount = 1,
    )

    @Test
    fun `plays only while the camera records`() {
        assertEquals(AmbientSound.Rain, ambientSoundNow(active(RecordingPhase.RECORDING), AmbientSound.Rain, muted = false))
        listOf(RecordingPhase.STARTING, RecordingPhase.PAUSING, RecordingPhase.STOPPING).forEach {
            assertEquals(AmbientSound.Silence, ambientSoundNow(active(it), AmbientSound.Rain, muted = false))
        }
    }

    @Test
    fun `silent during pauses, breaks, away and after the session`() {
        PauseReason.entries.forEach {
            assertEquals(AmbientSound.Silence, ambientSoundNow(active(RecordingPhase.PAUSED, it), AmbientSound.Cafe, muted = false))
        }
        assertEquals(AmbientSound.Silence, ambientSoundNow(RecordingState.Idle, AmbientSound.Cafe, muted = false))
    }

    @Test
    fun `the pill mutes it`() {
        assertEquals(AmbientSound.Silence, ambientSoundNow(active(RecordingPhase.RECORDING), AmbientSound.LoFi, muted = true))
        assertEquals("Sound off", SoundPillUi(AmbientSound.LoFi, muted = true).text)
        assertEquals("Rain sounds", SoundPillUi(AmbientSound.Rain, muted = false).text)
    }

    @Test
    fun `every sound but silence has a credit`() {
        AmbientSound.entries.forEach { assertEquals(it != AmbientSound.Silence, it.credit != null) }
    }
}
