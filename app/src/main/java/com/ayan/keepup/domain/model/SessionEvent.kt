package com.ayan.keepup.domain.model

/**
 * Append-only log of what happened during a session. Useful for debugging real-world
 * problems ("why did I only get 40 minutes?") and for recovery's end-time estimate.
 *
 * @property timestampMillis wall-clock time of the event.
 * @property reason free text, e.g. a CameraX error code or "free=180MB".
 */
data class SessionEvent(
    val id: Long = 0,
    val sessionId: Long,
    val timestampMillis: Long,
    val type: SessionEventType,
    val reason: String? = null,
)

enum class SessionEventType {
    SESSION_STARTED,
    SEGMENT_STARTED,
    SEGMENT_FINALIZED,
    SEGMENT_FAILED,
    PAUSED,
    RESUMED,
    APP_BACKGROUNDED,
    APP_FOREGROUNDED,
    SESSION_STOPPED,
    ERROR,
    LOW_STORAGE,
    PERMISSION_REVOKED,
    RECOVERED,
    SAVED,
}
