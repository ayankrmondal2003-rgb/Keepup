package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.domain.model.TimelapseLength
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.TimelapseEngine
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Makes sessions' time-lapses, only while Stoic is on screen (the owner's choice: no
 * background service). The state lives in the database (`SessionMedia.timelapseStatus`):
 *
 * - MAKING: wanted and not finished. If the app is left (or killed) halfway, the half-made
 *   file is thrown away and the export starts again when the app is back on screen.
 * - DONE: `timelapsePath` plays. FAILED: shown with a Retry button.
 *
 * The recordings are only read, so a failed time-lapse never costs the original video.
 * One export runs at a time (the phone has one hardware video encoder to share).
 */
@Singleton
class MakeTimelapse @Inject constructor(
    private val sessions: SessionRepository,
    private val files: RecordingFiles,
    private val engine: TimelapseEngine,
    private val logger: AppLogger,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val _progress = MutableStateFlow<Map<Long, Float>>(emptyMap())

    /** 0..1 for each session whose time-lapse is being made right now. */
    val progress: StateFlow<Map<Long, Float>> = _progress.asStateFlow()

    private val jobs = mutableMapOf<Long, Job>() // guarded by synchronized(jobs)
    private val encoder = Mutex()

    @Volatile
    private var visible = false

    /** The app came on screen: carry on with any unfinished time-lapses. */
    fun onAppVisible() {
        visible = true
        scope.launch { resumePending() }
    }

    /** The app left the screen: stop exporting (the sessions stay MAKING and restart later). */
    fun onAppHidden() {
        visible = false
        synchronized(jobs) { jobs.keys.toList() }.forEach(::cancel)
    }

    /**
     * The Time-lapse studio opened: start the session's time-lapse if it never had one. Its
     * length is automatic: it grows with the session's focus time ([TimelapseLength.forFocus]).
     */
    suspend fun ensure(sessionId: Long) {
        val session = sessions.getSession(sessionId) ?: return
        when (session.media.timelapseStatus) {
            TimelapseStatus.NONE -> if (session.media.hasFullVideo) request(sessionId, TimelapseLength.forFocus(session.creditedSeconds))
            TimelapseStatus.MAKING -> launchIfVisible(sessionId)
            TimelapseStatus.DONE, TimelapseStatus.FAILED -> Unit
        }
    }

    /** "Try again" after a failure: makes the time-lapse again at its length. */
    suspend fun retry(sessionId: Long) {
        val session = sessions.getSession(sessionId) ?: return
        request(sessionId, session.media.timelapseSeconds)
    }

    /** Makes a time-lapse of [seconds], unless that one is already done or being made. */
    suspend fun request(sessionId: Long, seconds: Int) {
        val session = sessions.getSession(sessionId) ?: return
        val media = session.media
        if (media.timelapseSeconds == seconds && media.timelapseStatus == TimelapseStatus.DONE) return
        if (media.timelapseSeconds == seconds && media.timelapseStatus == TimelapseStatus.MAKING && isRunning(sessionId)) return
        if (!media.hasFullVideo) return // the full video was cleaned up: nothing to make it from
        cancel(sessionId)
        sessions.updateMedia(sessionId, media.copy(timelapseStatus = TimelapseStatus.MAKING, timelapseSeconds = seconds, timelapseError = null))
        launchIfVisible(sessionId)
    }

    /** Stops making this session's time-lapse (e.g. it is being discarded). */
    fun cancel(sessionId: Long) {
        synchronized(jobs) { jobs.remove(sessionId) }?.cancel()
        _progress.update { it - sessionId }
    }

    private suspend fun resumePending() {
        sessions.getSessionsWithTimelapseStatus(setOf(TimelapseStatus.MAKING)).forEach { launchIfVisible(it.id) }
    }

    private fun isRunning(sessionId: Long): Boolean = synchronized(jobs) { jobs[sessionId]?.isActive == true }

    private fun launchIfVisible(sessionId: Long) {
        if (!visible) return
        synchronized(jobs) {
            if (jobs[sessionId]?.isActive == true) return
            // Created lazily, so it's in the map before it can finish and remove itself.
            val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
                try {
                    encoder.withLock { make(sessionId) }
                } finally {
                    synchronized(jobs) { if (jobs[sessionId] === coroutineContext[Job]) jobs.remove(sessionId) }
                    _progress.update { it - sessionId }
                }
            }
            jobs[sessionId] = job
            job.start()
        }
    }

    private suspend fun make(sessionId: Long) {
        val session = sessions.getSession(sessionId) ?: return
        if (session.media.timelapseStatus != TimelapseStatus.MAKING) return
        val length = session.media.timelapseSeconds
        val paths = sessions.getSegments(sessionId)
            .filter { it.finalized && it.validDurationMs > 0 }
            .sortedWith(compareBy({ it.startElapsedMs }, { it.id }))
            .map { it.filePath }
        if (paths.isEmpty()) return fail(sessionId, NO_VIDEO)
        val free = files.freeBytes()
        if (free < MIN_FREE_BYTES) return fail(sessionId, LOW_STORAGE)
        // A 1080p time-lapse needs more room; with less, it's made in 720p (the owner, 26 Dec 2026).
        val allowFhd = free >= MIN_FREE_BYTES_FHD

        _progress.update { it + (sessionId to 0f) }
        val out = files.timelapsePath(sessionId)
        val made = try {
            engine.render(paths, length, out, allowFhd) { p -> _progress.update { it + (sessionId to p) } }
        } catch (e: CancellationException) {
            throw e // left the app or picked another length: stays MAKING
        } catch (e: Exception) {
            logger.warn(TAG, "time-lapse for session $sessionId failed", e)
            return fail(sessionId, e.message ?: e.javaClass.simpleName)
        }

        // Re-read: the session may have been discarded, or another length picked, meanwhile.
        val fresh = sessions.getSession(sessionId)
        if (fresh == null) {
            files.deleteSessionFiles(sessionId)
            return
        }
        if (fresh.media.timelapseStatus != TimelapseStatus.MAKING || fresh.media.timelapseSeconds != length) return
        val note = when {
            made.source == made.made -> null
            !allowFhd -> MADE_720_FOR_SPACE
            else -> MADE_720_AFTER_FAILURE
        }
        sessions.updateMedia(sessionId, fresh.media.copy(timelapseStatus = TimelapseStatus.DONE, timelapsePath = out, timelapseError = note))
        logger.info(TAG, "time-lapse for session $sessionId done (${length}s, ${made.made.label} from ${made.source.label})")
    }

    private suspend fun fail(sessionId: Long, error: String) {
        val fresh = sessions.getSession(sessionId) ?: return
        sessions.updateMedia(sessionId, fresh.media.copy(timelapseStatus = TimelapseStatus.FAILED, timelapseError = error))
    }

    companion object {
        private const val TAG = "KeepupTimelapse"

        /** Room for the temporary keyframe file (up to ~110 MB for an hour) plus the result. */
        const val MIN_FREE_BYTES = 300L * 1024 * 1024

        /** The same for a 1080p time-lapse (about twice the keyframes and the result). */
        const val MIN_FREE_BYTES_FHD = 600L * 1024 * 1024

        /**
         * Kept in `timelapseError` of a DONE time-lapse (nothing else reads it then), so the studio
         * can say why a 1080p session's time-lapse is 720p. No database change.
         */
        const val MADE_720_FOR_SPACE = "made in 720p: space"
        const val MADE_720_AFTER_FAILURE = "made in 720p: failed"

        /** Stored in `timelapseError` so the studio can say something more helpful. */
        const val LOW_STORAGE = "low storage"
        const val NO_VIDEO = "no video"
    }
}
