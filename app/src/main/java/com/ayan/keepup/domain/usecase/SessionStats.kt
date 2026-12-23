package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import kotlin.math.roundToLong

/**
 * The numbers on the Time-lapse studio and its templates, from the session's events.
 * @property pauses times recording stopped mid-session other than for a break: the
 *   Pause/problem pauses and leaving the app.
 * @property breakMinutes time spent on breaks (picked or Pomodoro), to the nearest minute.
 * @property breakSeconds the same exactly, for the focus quality score (T8): a 23-s Pomodoro
 *   break rounds to 0 minutes but must still not count as time off camera.
 */
data class SessionStats(val pauses: Int, val breakMinutes: Int, val breakSeconds: Long = breakMinutes * 60L)

object SessionStatsCalculator {
    /** The engine writes this reason (plus details) when a break pauses recording. */
    private const val BREAK_PREFIX = "BREAK"

    fun from(events: List<SessionEvent>): SessionStats {
        var pauses = 0
        var breakMs = 0L
        var breakStartedAt: Long? = null
        events.sortedWith(compareBy({ it.timestampMillis }, { it.id })).forEach { event ->
            when (event.type) {
                SessionEventType.PAUSED, SessionEventType.APP_BACKGROUNDED ->
                    if (event.reason?.startsWith(BREAK_PREFIX) == true) breakStartedAt = event.timestampMillis else pauses++
                SessionEventType.RESUMED, SessionEventType.SESSION_STOPPED -> {
                    breakStartedAt?.let { breakMs += event.timestampMillis - it }
                    breakStartedAt = null
                }
                else -> Unit
            }
        }
        return SessionStats(pauses, (breakMs / 60_000.0).roundToLong().toInt(), breakMs / 1000)
    }
}
