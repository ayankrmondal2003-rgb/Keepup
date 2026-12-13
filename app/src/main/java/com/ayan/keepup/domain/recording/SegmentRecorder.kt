package com.ayan.keepup.domain.recording

/**
 * Records one video file at a time. The app's implementation is CameraX
 * (`data/camera/CameraSegmentRecorder`); tests use a fake, which is why this is an
 * interface with no Android types in it.
 *
 * The camera must already be set up (bound to the recording screen) before
 * [startSegment] is called.
 */
interface SegmentRecorder {
    /**
     * Starts writing a new video to [filePath]. The recorder ends the file by itself
     * after [maxDurationMs] (reported as [SegmentOutcome.DURATION_LIMIT]).
     *
     * Returns null if recording is starting; [onEvent] then receives [SegmentEvent.Started]
     * and, eventually, exactly one [SegmentEvent.Finished]. Returns a problem if it
     * could not start at all (no event follows).
     */
    fun startSegment(filePath: String, maxDurationMs: Long, onEvent: (SegmentEvent) -> Unit): RecorderProblem?

    /** Asks the current segment to finish. Its [SegmentEvent.Finished] follows shortly. */
    fun stopSegment()
}

sealed interface SegmentEvent {
    /** Frames are being written. */
    data object Started : SegmentEvent

    /**
     * The file is closed.
     * @property recordedDurationMs how much video the recorder says it wrote (0 if unknown).
     * @property detail a technical note for the event log, e.g. the CameraX error code.
     */
    data class Finished(
        val recordedDurationMs: Long,
        val outcome: SegmentOutcome,
        val detail: String? = null,
    ) : SegmentEvent
}

enum class SegmentOutcome {
    /** Stopped because we asked. */
    OK,

    /** Reached the segment length (5 minutes); time for the next file. */
    DURATION_LIMIT,

    /** The camera went away: the app left the screen, or another app took the camera. */
    SOURCE_INACTIVE,

    /** The phone ran out of space. */
    INSUFFICIENT_STORAGE,

    /** Nothing usable was recorded (stopped before the first frame). */
    NO_DATA,

    /** Any other recorder or encoder error. */
    FAILED,
}

/** Why a segment could not even start. */
enum class RecorderProblem {
    /** The camera isn't set up yet (or the screen has closed it). */
    CAMERA_NOT_READY,

    /** The camera permission isn't granted. */
    PERMISSION_MISSING,

    /** The camera refused to start recording. */
    CAMERA_UNAVAILABLE,
}
