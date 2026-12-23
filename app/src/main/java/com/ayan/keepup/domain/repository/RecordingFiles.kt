package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.StorageUsage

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

    /** A temporary path for the session's video or post ("mp4"/"png"; made for Save, then deleted). */
    fun storyPath(sessionId: Long, extension: String): String

    /** A temporary path named [fileName] for something not made from one session (T9's recap cards; made for Save, then deleted). */
    fun temporaryStoryPath(fileName: String): String

    /** A path for a video or post handed to another app, named [fileName] (kept a while: see ShareStory). */
    fun sharedStoryPath(fileName: String): String

    /**
     * Deletes temporary story videos last written before [cutoffMillis] (wall clock): shared
     * ones, and any a Save left behind because the app was killed mid-way.
     */
    fun deleteTemporaryStoriesOlderThan(cutoffMillis: Long)

    /** Deletes one file, if it exists. */
    fun deleteFile(path: String)

    /** Deletes a session's full recording (its segment files only). Returns the bytes freed. */
    fun deleteFullRecordings(sessionId: Long): Long

    /** What Keepup's recordings, time-lapses and photos take up, and what's free. */
    fun storageUsage(): StorageUsage

    /** Deletes every file of a session (segments, thumbnail and time-lapse). */
    fun deleteSessionFiles(sessionId: Long)
}
