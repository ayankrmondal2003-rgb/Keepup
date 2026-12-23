package com.ayan.keepup.domain.model

/**
 * One study session, from "Begin quietly" to Stop.
 *
 * @property startTimeMillis wall-clock start, for display/history only.
 * @property endTimeMillis wall-clock end; null while the session is still active.
 * @property interruptionReason set whenever something other than the user ended or
 *   cut short the session (crash, camera error, low storage…). Drives the warning
 *   banner on the summary and the warning on Home.
 * @property creditedSeconds study time that counts, computed by [com.ayan.keepup.domain.usecase.CreditCalculator].
 * @property intention what the user means to get done, typed on "Set the mood" (the
 *   polaroid caption). Shown on the dark sticky note while recording; null if left empty.
 * @property note written afterwards on the recap screen.
 * @property media thumbnail, time-lapse and recap look (Phase 2); see [SessionMedia].
 * @property title the user's own title; null = automatic ([com.ayan.keepup.domain.usecase.SessionTitler]).
 */
data class ProductivitySession(
    val id: Long = 0,
    val subject: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long? = null,
    val status: SessionStatus = SessionStatus.ACTIVE,
    val interruptionReason: InterruptionReason? = null,
    val creditedSeconds: Long = 0,
    val intention: String? = null,
    val note: String? = null,
    val media: SessionMedia = SessionMedia(),
    val title: String? = null,
) {
    val wasInterrupted: Boolean get() = interruptionReason != null
}

enum class SessionStatus {
    /** Recording or paused right now. If found on app launch, the app was killed mid-session. */
    ACTIVE,

    /** Stopped; the summary screen is waiting for Save or Discard. */
    PENDING_REVIEW,

    /** The user pressed Save. */
    SAVED,

    /** Found unfinished on app launch and finalized automatically with recovered time. */
    INTERRUPTED,
}

/** Sessions whose credited time counts towards today, streaks and goals (ACTIVE ones are still running). */
val CountedSessionStatuses: Set<SessionStatus> =
    setOf(SessionStatus.SAVED, SessionStatus.INTERRUPTED, SessionStatus.PENDING_REVIEW)

enum class InterruptionReason {
    /** The app process died mid-session (swiped away, killed by the system, crash, reboot). */
    PROCESS_DIED,

    /** The camera couldn't be opened or was taken by another app. */
    CAMERA_UNAVAILABLE,

    /** CameraX reported an error while recording. */
    RECORDING_ERROR,

    /** The camera permission was revoked while recording. */
    PERMISSION_REVOKED,

    /** Free storage ran low, so we stopped safely. */
    LOW_STORAGE,
}
