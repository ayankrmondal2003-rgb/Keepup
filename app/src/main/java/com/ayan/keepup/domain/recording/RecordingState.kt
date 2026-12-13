package com.ayan.keepup.domain.recording

import com.ayan.keepup.domain.model.InterruptionReason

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

    /** The cup button: "on a break". */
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
