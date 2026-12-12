package com.ayan.keepup.domain.repository

/** Access to the segment video files on disk. */
interface SegmentFileStore {
    /** Opens the file and reports whether it is a playable video, and how long it is. */
    fun inspect(filePath: String): SegmentFileState

    /** Deletes the file if it exists. Returns true if nothing is left behind. */
    fun delete(filePath: String): Boolean
}

sealed interface SegmentFileState {
    data class Playable(val durationMs: Long) : SegmentFileState

    /**
     * The file exists but can't be played. Typical cause: the app was killed while
     * recording, so the MP4 never got its index ("moov box") written at the end.
     */
    data object Corrupt : SegmentFileState

    data object Missing : SegmentFileState
}
