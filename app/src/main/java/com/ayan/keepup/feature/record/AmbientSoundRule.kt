package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState

/**
 * What should be playing now: the chosen sound only while the camera is actually
 * recording, so it stops for pauses, breaks, leaving the app and the end of the session.
 * [muted] is the sound pill on the Record screen.
 */
fun ambientSoundNow(state: RecordingState, chosen: AmbientSound, muted: Boolean): AmbientSound =
    if (state is RecordingState.Active && state.phase == RecordingPhase.RECORDING && !muted) chosen
    else AmbientSound.Silence
