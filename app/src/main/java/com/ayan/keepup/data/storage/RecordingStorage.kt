package com.ayan.keepup.data.storage

import android.content.Context
import android.os.StatFs
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where recordings live: app-specific internal storage
 * (`/data/data/<package>/files/recordings/session_<id>/`).
 * No storage permission is needed, other apps can't read it, and Android deletes it
 * when the app is uninstalled.
 */
@Singleton
class RecordingStorage @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val rootDir: File get() = File(context.filesDir, "recordings").apply { mkdirs() }

    fun sessionDir(sessionId: Long): File = File(rootDir, "session_$sessionId").apply { mkdirs() }

    /** e.g. `session_12/segment_003.mp4`. */
    fun newSegmentFile(sessionId: Long, index: Int): File =
        File(sessionDir(sessionId), "segment_%03d.mp4".format(index))

    /** Deletes every file of a session (used by Discard). */
    fun deleteSessionFiles(sessionId: Long): Boolean = File(rootDir, "session_$sessionId").deleteRecursively()

    /** Free bytes on the partition that holds the recordings. */
    fun freeBytes(): Long = StatFs(rootDir.path).availableBytes
}
