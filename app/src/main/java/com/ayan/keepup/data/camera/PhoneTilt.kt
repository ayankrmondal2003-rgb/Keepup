package com.ayan.keepup.data.camera

import android.content.Context
import android.view.OrientationEventListener
import com.ayan.keepup.domain.recording.VideoRotation
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Follows how the phone is held, using the accelerometer (no permission needed). Only on
 * while the recording screen has the camera, to save battery.
 * [quarterTurns] keeps the last clear reading when the phone is then laid flat.
 */
@Singleton
class PhoneTilt @Inject constructor(@ApplicationContext context: Context) {
    private val _quarterTurns = MutableStateFlow<Int?>(null)

    /** Surface.ROTATION_* (0..3) for the way the phone is held; null until the first reading. */
    val quarterTurns: StateFlow<Int?> = _quarterTurns.asStateFlow()

    private val listener = object : OrientationEventListener(context) {
        override fun onOrientationChanged(orientation: Int) {
            VideoRotation.quarterTurnsFor(orientation)?.let { _quarterTurns.value = it }
        }
    }

    fun start() {
        _quarterTurns.value = null
        if (listener.canDetectOrientation()) listener.enable()
    }

    fun stop() = listener.disable()
}
