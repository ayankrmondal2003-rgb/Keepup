package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.domain.model.StoryFormat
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
    /** Saved; [location] is where to find it, e.g. "Movies/Stoic". */
    data class Saved(val location: String) : SaveOutcome

    /** Android 8–9 without the storage permission: ask for it first. */
    data object NeedsPermission : SaveOutcome

    data object Failed : SaveOutcome
}

/**
 * "Save MP4" / "Save PNG" in the studio: makes the video or photo post with the chosen
 * template in a temporary file, copies it into the gallery (Movies/Stoic or
 * Pictures/Stoic), then deletes the temporary file. The session's own files are only read.
 */
class SaveStory @Inject constructor(
    private val maker: StoryMaker,
    private val gallery: Gallery,
    private val files: RecordingFiles,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(request: StoryRequest, zone: ZoneId, onProgress: (Float) -> Unit = {}): SaveOutcome {
        if (gallery.needsPermission()) return SaveOutcome.NeedsPermission
        val temp = files.storyPath(request.sessionId, request.format.extension)
        return try {
            maker.make(request, temp, onProgress)
            val name = fileName(request.sessionStartMillis, zone, request.format.extension)
            val location = when (request.format) {
                is StoryFormat.Video -> gallery.saveVideo(temp, name)
                is StoryFormat.Post -> gallery.saveImage(temp, name)
            }
            SaveOutcome.Saved(location)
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

        /** "stoic_20261212_1410.mp4": when the session started, so files sort by date. */
        fun fileName(startMillis: Long, zone: ZoneId, extension: String): String =
            "stoic_${NAME.format(Instant.ofEpochMilli(startMillis).atZone(zone))}.$extension"
    }
}
