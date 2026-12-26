package com.ayan.keepup.domain.recording

import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.model.VideoQuality

/** What the recording engine is doing right now. Screens observe this. */
sealed interface RecordingState {

    /** No session. */
    data object Idle : RecordingState

    /** A session is running (recording, paused, or between the two). */
    data class Active(
        val sessionId: Long,
        val subject: String,
        val intention: String?,
        val phase: RecordingPhase,
        /** Credited time from segments that are already closed. */
        val creditedMsBeforeCurrentSegment: Long,
        /** When the segment being written started showing frames (elapsedRealtime), or null. */
        val currentSegmentStartedAtMs: Long?,
        /** When we asked that segment to stop (pause/stop pressed), so the timer freezes there. */
        val currentSegmentStoppedAtMs: Long?,
        val pauseReason: PauseReason?,
        /** Something went wrong and the user should be told (the session is paused). */
        val problem: RecordingProblem?,
        val segmentCount: Int,
        /** The timer (Stopwatch, Countdown or Pomodoro) and where it is. */
        val timer: TimerStatus = TimerStatus(TimerPlan.Stopwatch),
        /** The quality this session records at (fixed at Start, so every segment matches). */
        val quality: VideoQuality = VideoQuality.HD,
    ) : RecordingState {
        /**
         * The live study timer: closed segments plus the one being written. When the
         * segment closes, the timer switches to the exact length of the saved video.
         */
        fun creditedMsAt(nowElapsedMs: Long): Long {
            val start = currentSegmentStartedAtMs ?: return creditedMsBeforeCurrentSegment
            val end = currentSegmentStoppedAtMs ?: nowElapsedMs
            return creditedMsBeforeCurrentSegment + (end - start).coerceAtLeast(0)
        }

        val isPaused: Boolean get() = phase == RecordingPhase.PAUSED || phase == RecordingPhase.PAUSING
    }

    /** The session has ended and is waiting on the summary for Save (step 7: the recap). */
    data class Finished(
        val sessionId: Long,
        val subject: String,
        val creditedSeconds: Long,
        val segmentCount: Int,
        /** Set when the app ended the session itself (e.g. low storage). */
        val interruption: InterruptionReason?,
    ) : RecordingState
}

/**
 * Where the session's timer is. Focus time is the credited time, so a pause or a break
 * moves nothing on.
 */
data class TimerStatus(
    val plan: TimerPlan,
    /** Pomodoro: the round being worked on (1-based); during a break, the round just finished. */
    val round: Int = 1,
    /** The timed break running now, if any (a Pomodoro break, or one picked from the break menu). */
    val breakKind: BreakKind? = null,
    /** When that break ends (elapsedRealtime). */
    val breakEndsAtMs: Long? = null,
    /** A picked break's time is up: the screen says "Break complete" and waits for Resume. */
    val breakComplete: Boolean = false,
    /** Pomodoro: every round and the long break are done; the user chose to keep going. */
    val allRoundsDone: Boolean = false,
) {
    /** Countdown: focus time still to go, given the focus time so far. */
    fun countdownLeftMs(focusMs: Long): Long? =
        (plan as? TimerPlan.Countdown)?.let { (it.focusMs - focusMs).coerceAtLeast(0) }

    /** Pomodoro: focus time left in the current round. */
    fun roundLeftMs(focusMs: Long): Long? {
        val p = plan as? TimerPlan.Pomodoro ?: return null
        if (allRoundsDone || breakKind != null) return null
        return (round * p.focusMs - focusMs).coerceAtLeast(0)
    }

    fun breakLeftMs(nowElapsedMs: Long): Long? = breakEndsAtMs?.let { (it - nowElapsedMs).coerceAtLeast(0) }
}

enum class BreakKind {
    /** Pomodoro: between rounds. Ends by itself and recording carries on. */
    SHORT,

    /** Pomodoro: after the last round. When it ends, the session is complete. */
    LONG,

    /** Picked from the break menu (5/10/15 min). When it's up, waits for Resume. */
    PICKED,
}

/** Moments the user should feel (a soft vibration), sent by the engine. */
enum class TimerCue {
    /** A Pomodoro round is done: the break starts. */
    BREAK_STARTED,

    /** The break is over: recording carries on (Pomodoro), or the user can resume (picked break). */
    BREAK_ENDED,

    /** Countdown reached its time, or the Pomodoro's long break is over: the session ends. */
    SESSION_COMPLETE,
}

enum class RecordingPhase {
    /** A segment was asked to start; frames haven't arrived yet. */
    STARTING,
    RECORDING,

    /** Pause was asked; the segment is being closed. */
    PAUSING,
    PAUSED,

    /** Stop was asked; the last segment is being closed. */
    STOPPING,
}

enum class PauseReason {
    /** The pause button. */
    USER,

    /** A break: picked from the break menu, or a Pomodoro break. */
    BREAK,

    /** The app left the screen (home button, another app, screen off). */
    BACKGROUND,

    /** Something went wrong; see [RecordingState.Active.problem]. */
    PROBLEM,
}

/** Problems the recording screen explains to the user. */
enum class RecordingProblem {
    CAMERA_NOT_READY,
    PERMISSION_MISSING,

    /** Another app is using the camera. */
    CAMERA_IN_USE,

    /** The camera stopped mid-recording (e.g. taken by another app). */
    CAMERA_LOST,

    /** The recorder failed several times in a row. */
    RECORDING_FAILED,
}

/** What happened when asking to start a session. */
sealed interface StartResult {
    data class Started(val sessionId: Long) : StartResult

    /** A session is already running (e.g. the screen was re-created); it is left alone. */
    data class AlreadyRunning(val sessionId: Long) : StartResult

    /** Not enough free space to record safely; nothing was created. */
    data class LowStorage(val freeBytes: Long) : StartResult
}
