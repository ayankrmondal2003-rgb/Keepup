package com.ayan.keepup.feature.record

import android.app.Activity
import android.app.ActivityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ayan.keepup.domain.recording.RecordingState

/**
 * Phase 3 A4: whether Stoic should be pinned to the screen now. For the whole session, from
 * Start to Stop (breaks included: re-pinning would ask the user to confirm again each time).
 */
fun lockModeNow(state: RecordingState, wanted: Boolean): Boolean = wanted && state is RecordingState.Active

/**
 * Android's screen pinning (`startLockTask`): while pinned, Home and Recents don't leave the
 * app and the notification shade stays closed; Android asks the user to confirm first, and
 * the user can always leave by holding Back and Recents. Pins when [pin] turns true and unpins
 * when it turns false or the screen closes.
 *
 * Only a pin Stoic made itself is undone (a pin the user made from Recents is theirs), and an
 * unpinned session is never pinned again by itself: if the user left the pin, that's their call.
 */
@Composable
internal fun ScreenPinning(activity: Activity?, pin: Boolean) {
    var pinnedByStoic by remember { mutableStateOf(false) }
    LaunchedEffect(pin, activity) {
        if (activity == null) return@LaunchedEffect
        if (pin && !pinnedByStoic && !activity.isScreenPinned()) {
            try {
                activity.startLockTask()
                pinnedByStoic = true
            } catch (e: RuntimeException) {
                // E.g. the task can't be pinned right now: the session simply runs unpinned.
            }
        } else if (!pin && pinnedByStoic) {
            activity.unpin()
            pinnedByStoic = false
        }
    }
    DisposableEffect(activity) {
        onDispose { if (pinnedByStoic) activity?.unpin() }
    }
}

/** Whether the screen is pinned now (by Stoic or by the user). */
internal fun Activity.isScreenPinned(): Boolean =
    getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

/** Unpins if still pinned (the user may have left the pin already, or said no to it). */
private fun Activity.unpin() {
    if (!isScreenPinned()) return
    try {
        stopLockTask()
    } catch (e: RuntimeException) {
        // Not pinned by this task after all: nothing to undo.
    }
}
