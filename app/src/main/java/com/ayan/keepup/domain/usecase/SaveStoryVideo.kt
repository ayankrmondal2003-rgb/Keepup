package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.Gallery
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.StoryMaker
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/** How saving to the gallery went. */
sealed interface SaveOutcome {
    /** Saved; [location] is where to find it, e.g. "Movies/Keepup". */
    data class Saved(val location: String) : SaveOutcome

    /** Android 8–9 without the storage permission: ask for it first. */
    data object NeedsPermission : SaveOutcome

    data object Failed : SaveOutcome
}

/**
 * "Save video" on the Recap: makes the story video (time-lapse in the polaroid, with the
 * chosen style and frame) in a temporary file, copies it into the gallery, then deletes
 * the temporary file. The session's own files are only read.
 */
class SaveStoryVideo @Inject constructor(
    private val maker: StoryMaker,
    private val gallery: Gallery,
    private val files: RecordingFiles,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(request: StoryRequest, zone: ZoneId, onProgress: (Float) -> Unit = {}): SaveOutcome {
        if (gallery.needsPermission()) return SaveOutcome.NeedsPermission
        val temp = files.storyPath(request.sessionId)
        return try {
            maker.make(request, temp, onProgress)
            SaveOutcome.Saved(gallery.saveVideo(temp, fileName(request.sessionStartMillis, zone)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.warn(TAG, "saving the story of session ${request.sessionId} failed", e)
            SaveOutcome.Failed
        } finally {
            files.deleteFile(temp)
        }
    }

    companion object {
        private const val TAG = "KeepupSave"
        private val NAME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")

        /** "keepup_20261212_1410.mp4": when the session started, so files sort by date. */
        fun fileName(startMillis: Long, zone: ZoneId): String =
            "keepup_${NAME.format(Instant.ofEpochMilli(startMillis).atZone(zone))}.mp4"
    }
}
