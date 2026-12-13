package com.ayan.keepup.domain.repository

/** Where segment files go, and how much room is left for them. */
interface RecordingFiles {
    /** Absolute path for segment number [index] (1, 2, 3…) of a session. */
    fun segmentPath(sessionId: Long, index: Int): String

    /** Free bytes on the storage that holds the recordings. */
    fun freeBytes(): Long

    /** Absolute path for the session's thumbnail JPEG. */
    fun thumbnailPath(sessionId: Long): String

    /** Absolute path for the session's time-lapse MP4. */
    fun timelapsePath(sessionId: Long): String

    /** Deletes every file of a session (segments, thumbnail and time-lapse). */
    fun deleteSessionFiles(sessionId: Long)
}
