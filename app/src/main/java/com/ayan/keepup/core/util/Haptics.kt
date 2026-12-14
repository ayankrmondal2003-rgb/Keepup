package com.ayan.keepup.core.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Gentle vibrations for timer moments (behind an interface so screens stay testable). */
interface Haptics {
    /** Two short, soft taps: "a break starts/ends", "your session is complete". */
    fun softNudge()
}

/**
 * [Haptics] with the phone's vibrator (needs the normal VIBRATE permission, which Android
 * grants without asking). Phones that can set the strength get a soft one.
 */
class AndroidHaptics @Inject constructor(@ApplicationContext context: Context) : Haptics {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") // the only way before Android 12
            context.getSystemService(Vibrator::class.java)
        }

    override fun softNudge() {
        val v = vibrator?.takeIf { it.hasVibrator() } ?: return
        // tap · pause · tap (timings in ms; amplitude 1–255, used only where supported)
        val timings = longArrayOf(0, 60, 140, 60)
        val amplitudes = intArrayOf(0, SOFT, 0, SOFT)
        v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    private companion object {
        const val SOFT = 90
    }
}
