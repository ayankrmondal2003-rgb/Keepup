package com.ayan.keepup.domain.repository

/** Where segment files go, and how much room is left for them. */
interface RecordingFiles {
    /** Absolute path for segment number [index] (1, 2, 3…) of a session. */
    fun segmentPath(sessionId: Long, index: Int): String

    /** Free bytes on the storage that holds the recordings. */
    fun freeBytes(): Long

    /** Deletes every file of a session. */
    fun deleteSessionFiles(sessionId: Long)
}
