package com.ayan.keepup.data.storage

import android.content.Context
import android.os.StatFs
import com.ayan.keepup.domain.repository.RecordingFiles
import dagger.hilt.android.qualifiers.ApplicationContext
import com.ayan.keepup.domain.model.StorageUsage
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
    @param:ApplicationContext private val context: Context,
) : RecordingFiles {
    val rootDir: File get() = File(context.filesDir, "recordings").apply { mkdirs() }

    fun sessionDir(sessionId: Long): File = File(rootDir, "session_$sessionId").apply { mkdirs() }

    /** e.g. `session_12/segment_003.mp4`. */
    fun newSegmentFile(sessionId: Long, index: Int): File =
        File(sessionDir(sessionId), "segment_%03d.mp4".format(index))

    override fun segmentPath(sessionId: Long, index: Int): String = newSegmentFile(sessionId, index).absolutePath

    /** Thumbnails live apart from the segments, so deleting old full videos keeps them. */
    val thumbnailDir: File get() = File(context.filesDir, "thumbnails").apply { mkdirs() }

    override fun thumbnailPath(sessionId: Long): String = File(thumbnailDir, "session_$sessionId.jpg").absolutePath

    /** Time-lapses also live apart from the segments, for the same reason. */
    val timelapseDir: File get() = File(context.filesDir, "timelapses").apply { mkdirs() }

    override fun timelapsePath(sessionId: Long): String = File(timelapseDir, "session_$sessionId.mp4").absolutePath

    /** Story videos are temporary: in the cache, which Android may also clear. */
    override fun storyPath(sessionId: Long, extension: String): String = temporaryStoryPath("session_$sessionId.$extension")

    override fun temporaryStoryPath(fileName: String): String =
        File(File(context.cacheDir, "stories").apply { mkdirs() }, fileName).absolutePath

    override fun sharedStoryPath(fileName: String): String =
        File(File(context.cacheDir, "shared").apply { mkdirs() }, fileName).absolutePath

    override fun deleteTemporaryStoriesOlderThan(cutoffMillis: Long) {
        listOf("shared", "stories").forEach { folder ->
            File(context.cacheDir, folder).listFiles()?.forEach { if (it.lastModified() < cutoffMillis) it.delete() }
        }
    }

    override fun deleteFullRecordings(sessionId: Long): Long {
        val dir = File(rootDir, "session_$sessionId")
        val bytes = dir.sizeOnDisk()
        dir.deleteRecursively()
        return bytes
    }

    override fun storageUsage(): StorageUsage = StorageUsage(
        fullRecordingsBytes = rootDir.sizeOnDisk(),
        timelapsesBytes = timelapseDir.sizeOnDisk(),
        photosBytes = thumbnailDir.sizeOnDisk(),
        freeBytes = freeBytes(),
    )

    /** Total size of the files in a folder (and its sub-folders). */
    private fun File.sizeOnDisk(): Long = walkTopDown().filter { it.isFile }.sumOf { it.length() }

    override fun deleteFile(path: String) {
        File(path).delete()
    }

    /** Deletes every file of a session (used by Discard): segments, thumbnail and time-lapse. */
    override fun deleteSessionFiles(sessionId: Long) {
        File(rootDir, "session_$sessionId").deleteRecursively()
        File(thumbnailPath(sessionId)).delete()
        File(timelapsePath(sessionId)).delete()
        File(timelapsePath(sessionId) + ".tmp").delete() // one that was being made
    }

    /** Free bytes on the partition that holds the recordings. */
    override fun freeBytes(): Long = StatFs(rootDir.path).availableBytes
}
