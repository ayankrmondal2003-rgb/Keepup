package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.domain.repository.SegmentFileStore
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What a cleanup did. */
data class CleanupResult(val videosRemoved: Int, val bytesFreed: Long) {
    companion object {
        val NOTHING = CleanupResult(0, 0)
    }
}

/**
 * The "keep full recordings for 1 / 3 / 7 days / forever" setting. A session's full
 * video (its segment files) is deleted only when BOTH:
 * - the session ended longer ago than the setting, and
 * - its time-lapse is finished and actually plays.
 * The time-lapse, thumbnail, credited time and the segment rows (the Clock style needs
 * their times) always stay. Runs at launch, when the setting changes and from Settings'
 * "clean up now". Blocking file work: call it on an IO dispatcher.
 */
@Singleton
class CleanUpRecordings @Inject constructor(
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
    private val files: RecordingFiles,
    private val videos: SegmentFileStore,
    private val time: TimeSource,
    private val logger: AppLogger,
) {
    // One run at a time (launch and the Settings screen may both ask).
    private val mutex = Mutex()

    suspend operator fun invoke(): CleanupResult = mutex.withLock {
        val cutoff = oldEnoughCutoff() ?: return CleanupResult.NOTHING
        var removed = 0
        var freed = 0L
        sessions.getSessionsWithFullVideoEndedBefore(cutoff).filter(::hasPlayableTimelapse).forEach { session ->
            // Files first: if the app dies in between, the next run just marks it.
            freed += files.deleteFullRecordings(session.id)
            val fresh = sessions.getSession(session.id) ?: return@forEach // discarded meanwhile
            sessions.updateMedia(session.id, fresh.media.copy(fullVideoDeletedAtMillis = time.currentTimeMillis()))
            removed++
        }
        if (removed > 0) logger.info(TAG, "removed $removed full recordings, freed $freed bytes")
        CleanupResult(removed, freed)
    }

    /**
     * How many sessions are old enough to lose their full video but keep it because their
     * time-lapse isn't made yet (it's made when their recap is opened).
     */
    suspend fun waitingForTimelapse(): Int {
        val cutoff = oldEnoughCutoff() ?: return 0
        return sessions.getSessionsWithFullVideoEndedBefore(cutoff).count { !hasPlayableTimelapse(it) }
    }

    /** Sessions that ended before this may lose their full video; null = keep forever. */
    private suspend fun oldEnoughCutoff(): Long? =
        settings.settings.first().keepFullRecordings.cutoffMillis(time.currentTimeMillis())

    private fun hasPlayableTimelapse(session: ProductivitySession): Boolean {
        val media = session.media
        val path = media.timelapsePath ?: return false
        return media.timelapseStatus == TimelapseStatus.DONE && videos.inspect(path) is SegmentFileState.Playable
    }

    private companion object {
        const val TAG = "KeepupCleanup"
    }
}
