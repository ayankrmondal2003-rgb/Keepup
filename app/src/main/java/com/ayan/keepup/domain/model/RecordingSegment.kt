package com.ayan.keepup.domain.model

/**
 * One video file of a session. A new segment starts every 5 minutes and on every
 * resume, so a session is a list of segments with gaps (pauses) between them.
 *
 * @property startElapsedMs / [endElapsedMs] `SystemClock.elapsedRealtime()` values.
 *   [endElapsedMs] is null while the segment is still being written.
 * @property finalized true once the file is known to be a complete, playable video
 *   (CameraX finished writing it, or recovery checked it).
 * @property validDurationMs how much video the file really contains. This is what
 *   earns credit, not the clock times (a segment can start late or end early).
 */
data class RecordingSegment(
    val id: Long = 0,
    val sessionId: Long,
    val startElapsedMs: Long,
    val endElapsedMs: Long? = null,
    val filePath: String,
    val finalized: Boolean = false,
    val validDurationMs: Long = 0,
)
