package com.ayan.keepup.core.util

import android.os.SystemClock
import javax.inject.Inject

/**
 * The two clocks the app uses, behind an interface so tests can control time.
 *
 * - [elapsedRealtimeMs]: milliseconds since the phone booted, including deep sleep.
 *   It never jumps when the user changes the time or time zone, so we use it for
 *   every *duration* (segment start/end, credited time).
 *   Caveat: it restarts at 0 after a reboot, so values are only comparable within
 *   one boot. A session can't span a reboot (the process dies), so that's fine.
 * - [currentTimeMillis]: normal wall-clock time. Used only for display and history
 *   ("sat 12 dec · 2:10 to 4:10 pm"), never to measure how long something took.
 */
interface TimeSource {
    fun elapsedRealtimeMs(): Long
    fun currentTimeMillis(): Long
}

class SystemTimeSource @Inject constructor() : TimeSource {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
}
