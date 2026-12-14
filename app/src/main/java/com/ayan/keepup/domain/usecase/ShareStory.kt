package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.StoryMaker
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/** How making a video to share went. */
sealed interface ShareOutcome {
    /** The story video is at [path], ready to hand to Instagram or the share sheet. */
    data class Ready(val path: String) : ShareOutcome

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
        cleanUp()
        // A readable name, as the receiving app may show it ("stoic_20261212_1410.mp4").
        val path = files.sharedStoryPath(SaveStory.fileName(request.sessionStartMillis, zone, request.format.extension))
        return try {
            maker.make(request, path, onProgress)
            ShareOutcome.Ready(path)
        } catch (e: CancellationException) {
            files.deleteFile(path)
            throw e
        } catch (e: Exception) {
            logger.warn(TAG, "making the story of session ${request.sessionId} to share failed", e)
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
