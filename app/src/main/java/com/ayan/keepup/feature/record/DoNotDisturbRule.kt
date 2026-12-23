package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState

/**
 * Phase 3 A3: whether Stoic's Do Not Disturb rule should be on now. Like the background
 * sound ([ambientSoundNow]) only while the camera actually records: pauses, breaks and
 * leaving the app let notifications through again, and so does the end of the session.
 */
fun doNotDisturbNow(state: RecordingState, wanted: Boolean, accessGranted: Boolean): Boolean =
    wanted && accessGranted && state is RecordingState.Active && state.phase == RecordingPhase.RECORDING

/** What the Do Not Disturb row in the preferences sheet shows. */
data class DoNotDisturbRowUi(val checked: Boolean, val detail: String, val enabled: Boolean)

/**
 * The switch shows what will really happen: on only when wanted AND allowed. Wanted but not
 * allowed (the user came back from Android's screen without allowing it, or took the access
 * away later) leaves it off with a gentle note; tapping it explains again.
 */
fun doNotDisturbRow(supported: Boolean, wanted: Boolean, accessGranted: Boolean): DoNotDisturbRowUi = when {
    !supported -> DoNotDisturbRowUi(checked = false, detail = "Needs Android 10 or newer", enabled = false)
    wanted && !accessGranted -> DoNotDisturbRowUi(checked = false, detail = "Not allowed yet · tap to allow", enabled = true)
    else -> DoNotDisturbRowUi(checked = wanted, detail = "Silence notifications while recording", enabled = true)
}
