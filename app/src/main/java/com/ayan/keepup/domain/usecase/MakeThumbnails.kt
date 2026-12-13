package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.ThumbnailExtractor
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Which frame becomes a session's thumbnail: the middle of its longest saved segment. */
data class ThumbnailFrame(val filePath: String, val timeMs: Long)

fun pickThumbnailFrame(segments: List<RecordingSegment>): ThumbnailFrame? =
    segments.filter { it.finalized && it.validDurationMs > 0 }
        .maxByOrNull { it.validDurationMs }
        ?.let { ThumbnailFrame(it.filePath, it.validDurationMs / 2) }

/**
 * Gives every finished session that still has its video a thumbnail (a small JPEG of
 * one frame) for the Home polaroids and the Recap. Runs at launch (after crash recovery)
 * and when a recap opens; sessions that already have one are skipped, so calling it
 * often is cheap. Blocking file work: call it on an IO dispatcher.
 */
@Singleton
class MakeThumbnails @Inject constructor(
    private val sessions: SessionRepository,
    private val files: RecordingFiles,
    private val extractor: ThumbnailExtractor,
) {
    // One run at a time, so two callers never work on the same session.
    private val mutex = Mutex()

    /** Returns how many thumbnails were made. */
    suspend operator fun invoke(): Int = mutex.withLock {
        sessions.getSessionsMissingThumbnail().count { makeFor(it) }
    }

    private suspend fun makeFor(session: ProductivitySession): Boolean {
        val frame = pickThumbnailFrame(sessions.getSegments(session.id)) ?: return false
        val out = files.thumbnailPath(session.id)
        if (!extractor.extract(frame.filePath, frame.timeMs, out)) return false

        // Re-read: the session may have been discarded, or its media changed, meanwhile.
        val fresh = sessions.getSession(session.id)
        if (fresh == null) {
            files.deleteSessionFiles(session.id) // don't leave an orphan thumbnail
            return false
        }
        sessions.updateMedia(session.id, fresh.media.copy(thumbnailPath = out))
        return true
    }
}
