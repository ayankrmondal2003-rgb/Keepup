package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.Gallery
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.StoryMade
import com.ayan.keepup.domain.repository.StoryMaker
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/** How saving to the gallery went. */
sealed interface SaveOutcome {
    /**
     * Saved; [location] is where to find it, e.g. "Movies/Stoic". [in720] when a 1080p session's
     * video had to be made in 720p on this phone.
     */
    data class Saved(val location: String, val in720: Boolean = false) : SaveOutcome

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
        var made = StoryMade()
        val outcome = saveFile(request.sessionId, request.sessionStartMillis, request.format.extension, zone) { temp ->
            made = maker.make(request, temp, onProgress)
        }
        return if (outcome is SaveOutcome.Saved && made.fellBackTo720) outcome.copy(in720 = true) else outcome
    }

    /**
     * The same for anything made for a session (stickers too): [make] writes the file at the path
     * it is given; "mp4" goes to Movies/Stoic, anything else to Pictures/Stoic.
     */
    suspend fun saveFile(
        sessionId: Long,
        sessionStartMillis: Long,
        extension: String,
        zone: ZoneId,
        make: suspend (String) -> Unit,
    ): SaveOutcome = save(
        temp = files.storyPath(sessionId, extension),
        name = fileName(sessionStartMillis, zone, extension),
        what = "a $extension of session $sessionId",
        make = make,
    )

    /**
     * The same for something not made from one session (T9's recap cards and totals sticker):
     * [name] is the gallery file's name with its extension ("stoic_recap_2026_12_3.png").
     */
    suspend fun saveNamed(name: String, make: suspend (String) -> Unit): SaveOutcome =
        save(temp = files.temporaryStoryPath(name), name = name, what = name, make = make)

    private suspend fun save(temp: String, name: String, what: String, make: suspend (String) -> Unit): SaveOutcome {
        if (gallery.needsPermission()) return SaveOutcome.NeedsPermission
        return try {
            make(temp)
            val location = if (name.endsWith(".mp4")) gallery.saveVideo(temp, name) else gallery.saveImage(temp, name)
            SaveOutcome.Saved(location)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.warn(TAG, "saving $what failed", e)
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
