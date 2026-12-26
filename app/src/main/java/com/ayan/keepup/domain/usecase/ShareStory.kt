package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.StoryMade
import com.ayan.keepup.domain.repository.StoryMaker
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/** How making a video to share went. */
sealed interface ShareOutcome {
    /**
     * The story video is at [path], ready to hand to Instagram or the share sheet. [in720] when a
     * 1080p session's video had to be made in 720p on this phone.
     */
    data class Ready(val path: String, val in720: Boolean = false) : ShareOutcome

    data object Failed : ShareOutcome
}

/**
 * A row of the studio's share sheet: makes the same video or photo post as "Save", into
 * a temporary shared file. That file can't be deleted straight after sharing, because the
 * receiving app (Instagram, WhatsApp…) reads it after we hand it over, maybe minutes
 * later. So shared files are deleted once they are older than [KEEP_SHARED_MS]: before
 * each new share and at app launch ([cleanUp]).
 */
class ShareStory @Inject constructor(
    private val maker: StoryMaker,
    private val files: RecordingFiles,
    private val time: TimeSource,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(request: StoryRequest, zone: ZoneId, onProgress: (Float) -> Unit = {}): ShareOutcome {
        var made = StoryMade()
        val outcome = shareFile(request.sessionId, request.sessionStartMillis, request.format.extension, zone) { path ->
            made = maker.make(request, path, onProgress)
        }
        return if (outcome is ShareOutcome.Ready && made.fellBackTo720) outcome.copy(in720 = true) else outcome
    }

    /** The same for anything made for a session (stickers too): [make] writes the file at the path it is given. */
    suspend fun shareFile(
        sessionId: Long,
        sessionStartMillis: Long,
        extension: String,
        zone: ZoneId,
        make: suspend (String) -> Unit,
    ): ShareOutcome =
        // A readable name, as the receiving app may show it ("stoic_20261212_1410.mp4").
        share(SaveStory.fileName(sessionStartMillis, zone, extension), "a $extension of session $sessionId", make)

    /** The same for something not made from one session (T9's recap cards and totals sticker), named [name]. */
    suspend fun shareNamed(name: String, make: suspend (String) -> Unit): ShareOutcome = share(name, name, make)

    private suspend fun share(name: String, what: String, make: suspend (String) -> Unit): ShareOutcome {
        cleanUp()
        val path = files.sharedStoryPath(name)
        return try {
            make(path)
            ShareOutcome.Ready(path)
        } catch (e: CancellationException) {
            files.deleteFile(path)
            throw e
        } catch (e: Exception) {
            logger.warn(TAG, "making $what to share failed", e)
            files.deleteFile(path)
            ShareOutcome.Failed
        }
    }

    /**
     * Deletes shared videos old enough that no app is still reading them (and Save's
     * temporary files left by a killed app; a running Save never takes an hour).
     */
    fun cleanUp() {
        files.deleteTemporaryStoriesOlderThan(time.currentTimeMillis() - KEEP_SHARED_MS)
    }

    companion object {
        private const val TAG = "KeepupShare"

        /** An hour is far longer than any app takes to read a shared video. */
        const val KEEP_SHARED_MS = 60 * 60 * 1_000L
    }
}
