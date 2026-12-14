package com.ayan.keepup.feature.recording

import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState

/**
 * What should be playing now: the chosen sound only while the camera is actually
 * recording, so it stops for pauses, breaks, leaving the app and the end of the session.
 * [muted] is the pill on the recording screen.
 */
fun ambientSoundNow(state: RecordingState, chosen: AmbientSound, muted: Boolean): AmbientSound =
    if (state is RecordingState.Active && state.phase == RecordingPhase.RECORDING && !muted) chosen
    else AmbientSound.Silence

/** The recording screen's sound pill: shown when a sound was picked; tap = on/off. */
data class SoundPill(val sound: AmbientSound, val muted: Boolean) {
    val text: String get() = if (muted) "sound off" else sound.pillLabel.orEmpty()
}
