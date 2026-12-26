package com.ayan.keepup.domain.recording

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.VideoQuality
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.domain.repository.SegmentFileStore
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.CreditCalculator
import com.ayan.keepup.domain.usecase.RecoverUnfinishedSessionsUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import com.ayan.keepup.domain.model.TimerPlan
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The recording engine: runs one study session from start to stop.
 *
 * - Video is recorded in **segments**: a new file every [SEGMENT_LENGTH_MS] and on
 *   every resume. Each segment is saved in the database *before* recording starts,
 *   so if the app dies, recovery on the next launch knows which files to check.
 * - **Pause** closes the current segment; **resume** starts a new one. Pauses never count.
 * - **Credited time** is recalculated (with [CreditCalculator]) every time a segment
 *   closes and stored on the session straight away.
 * - **Problems** (camera taken, recorder errors) pause the session and say why;
 *   **low storage** stops it safely. Everything is written to the session's event log.
 *
 * Pure Kotlin (no Android imports), so it is unit-tested on the JVM with a fake recorder.
 * Every change happens inside [mutex], so recorder callbacks and button presses
 * can't interleave halfway through an update.
 */
@Singleton
class SessionManager @Inject constructor(
    private val sessions: SessionRepository,
    private val recorder: SegmentRecorder,
    private val files: RecordingFiles,
    private val segmentFiles: SegmentFileStore,
    private val creditCalculator: CreditCalculator,
    private val recoverUnfinished: RecoverUnfinishedSessionsUseCase,
    private val time: TimeSource,
    private val log: AppLogger,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    private val _state = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    private val mutex = Mutex()

    /** The running session; only touched while holding [mutex]. */
    private var live: LiveSession? = null
    private var storageWatch: Job? = null
    private var timerWatch: Job? = null

    private val _cues = MutableSharedFlow<TimerCue>(extraBufferCapacity = 8)

    /** Moments to mark with a soft vibration (break starts/ends, the session completes). */
    val cues: SharedFlow<TimerCue> = _cues.asSharedFlow()

    private class LiveSession(
        val sessionId: Long,
        val subject: String,
        val intention: String?,
        val timer: TimerPlan,
        val quality: VideoQuality,
    ) {
        var phase = RecordingPhase.STARTING
        var pauseReason: PauseReason? = null
        var problem: RecordingProblem? = null
        var creditedMs = 0L
        var segmentCount = 0
        var currentSegmentId: Long? = null
        var currentStartedAt: Long? = null
        var currentStoppedAt: Long? = null
        var consecutiveFailures = 0

        /** Why the app (not the user) is stopping the session, if it is. */
        var stopReason: InterruptionReason? = null

        // ---- timer (see [checkTimerLocked]) ----
        var round = 1
        var breakKind: BreakKind? = null
        var breakEndsAt: Long? = null
        var breakComplete = false
        var allRoundsDone = false

        /** The app is in the background: a break that ends now waits for the user instead. */
        var away = false

        /** Focus time so far: closed segments plus the one being written. */
        fun focusMs(nowElapsedMs: Long): Long {
            val start = currentStartedAt ?: return creditedMs
            return creditedMs + ((currentStoppedAt ?: nowElapsedMs) - start).coerceAtLeast(0)
        }
    }

    // ---- launch recovery ----

    private val recovery: Deferred<Unit> = scope.async(start = CoroutineStart.LAZY) {
        try {
            val result = withContext(io) { recoverUnfinished() }
            if (result.recovered.isNotEmpty() || result.autoSavedSessionIds.isNotEmpty()) {
                log.info(TAG, "Recovered ${result.recovered} and auto-saved ${result.autoSavedSessionIds}")
            }
        } catch (e: Exception) {
            // Never block the app on this; it is tried again on the next launch.
            log.warn(TAG, "Recovery failed", e)
        }
    }

    /**
     * Call once when the app starts (from the Application). Any session still marked
     * active in the database belongs to a process that died, and is finalized now.
     */
    fun recoverOnLaunch() {
        recovery.start()
    }

    /** Suspends until launch recovery has finished (e.g. before making thumbnails). */
    suspend fun awaitRecovery() {
        recovery.start()
        recovery.await()
    }

    // ---- commands (from the recording screen) ----

    /**
     * Starts a session with [timer] (Stopwatch if not given). The camera must already be
     * bound. Credited time works the same with every timer.
     */
    suspend fun start(
        subject: String,
        intention: String?,
        timer: TimerPlan = TimerPlan.Stopwatch,
        /** The quality the camera is bound at; 1080p needs more free space ([VideoQuality]). */
        quality: VideoQuality = VideoQuality.HD,
    ): StartResult {
        // Recovery must finish first, or it could mistake this new session for a dead one.
        recovery.start()
        recovery.await()
        return mutex.withLock {
            live?.let { return@withLock StartResult.AlreadyRunning(it.sessionId) }

            val free = files.freeBytes()
            if (free < quality.minFreeBytesToStart) {
                log.warn(TAG, "Not starting: only ${free / MB} MB free")
                return@withLock StartResult.LowStorage(free)
            }

            val id = sessions.createSession(
                ProductivitySession(subject = subject, startTimeMillis = time.currentTimeMillis(), intention = intention),
            )
            logEvent(id, SessionEventType.SESSION_STARTED, "free=${free / MB}MB timer=$timer quality=${quality.label}")
            live = LiveSession(id, subject, intention, timer, quality)
            startStorageWatch(id)
            // Every session can have timed breaks (the break menu), so the timer always runs.
            startTimerWatch(id)
            startSegmentLocked()
            StartResult.Started(id)
        }
    }

    suspend fun pause(reason: PauseReason) = mutex.withLock {
        val s = live ?: return@withLock
        // Leaving the app during a timed break: the break keeps running, but when it ends
        // we wait for the user instead of recording in the background.
        if (reason == PauseReason.BACKGROUND) s.away = true
        pauseLocked(s, reason)
    }

    private suspend fun pauseLocked(s: LiveSession, reason: PauseReason, detail: String? = null) {
        if (s.phase != RecordingPhase.STARTING && s.phase != RecordingPhase.RECORDING) return
        s.phase = RecordingPhase.PAUSING
        s.pauseReason = reason
        s.currentStoppedAt = time.elapsedRealtimeMs()
        val type = if (reason == PauseReason.BACKGROUND) SessionEventType.APP_BACKGROUNDED else SessionEventType.PAUSED
        logEvent(s.sessionId, type, reason.name + (detail?.let { " ($it)" } ?: ""))
        publish()
        recorder.stopSegment()
    }

    /**
     * A break picked from the break menu: recording pauses (nothing recorded, no credit)
     * for [lengthMs]. When the time is up the user feels a soft vibration and the screen
     * shows "Break complete"; recording carries on only when they tap Resume.
     */
    suspend fun takeBreak(lengthMs: Long) = mutex.withLock {
        val s = live ?: return@withLock
        if (s.phase != RecordingPhase.STARTING && s.phase != RecordingPhase.RECORDING) return@withLock
        s.breakKind = BreakKind.PICKED
        s.breakEndsAt = time.elapsedRealtimeMs() + lengthMs
        s.breakComplete = false
        pauseLocked(s, PauseReason.BREAK, "picked ${lengthMs / 60_000} min")
    }

    /** The recording screen is visible again (the user still resumes by tapping). */
    suspend fun appVisible() = mutex.withLock {
        val s = live ?: return@withLock
        if (s.away) logEvent(s.sessionId, SessionEventType.APP_FOREGROUNDED, null)
        s.away = false
    }

    suspend fun resume() = mutex.withLock {
        val s = live ?: return@withLock
        if (s.phase != RecordingPhase.PAUSED) return@withLock
        // Resuming during a timed break ends it early: the next round starts now, or after
        // the last round's long break, the user simply keeps going (no more rounds).
        if (s.breakKind == BreakKind.LONG) s.allRoundsDone = true
        clearBreak(s)
        resumeLocked(s)
    }

    private suspend fun resumeLocked(s: LiveSession) {
        logEvent(s.sessionId, SessionEventType.RESUMED, s.pauseReason?.name)
        s.pauseReason = null
        s.problem = null
        s.consecutiveFailures = 0
        startSegmentLocked()
    }

    /** A timed break is over (or cut short): after a short one, the next round begins. */
    private fun clearBreak(s: LiveSession) {
        if (s.breakKind == BreakKind.SHORT) s.round++
        s.breakKind = null
        s.breakEndsAt = null
        s.breakComplete = false
    }

    /** Ends the session. The state becomes [RecordingState.Finished] once the last segment is saved. */
    suspend fun stop() = mutex.withLock { stopLocked(reason = null) }

    /**
     * The camera reported a problem (e.g. another app opened it). If we're recording,
     * pause and tell the user; they can resume once it's free again.
     */
    suspend fun reportCameraProblem(problem: RecordingProblem) = mutex.withLock {
        val s = live ?: return@withLock
        if (s.phase == RecordingPhase.STARTING || s.phase == RecordingPhase.RECORDING) {
            s.problem = problem
            s.phase = RecordingPhase.PAUSING
            s.pauseReason = PauseReason.PROBLEM
            s.currentStoppedAt = time.elapsedRealtimeMs()
            logEvent(s.sessionId, SessionEventType.ERROR, "camera: $problem")
            publish()
            recorder.stopSegment()
        }
    }

    /**
     * Hands the finished session over to the recap screen and goes back to idle, ready
     * for the next session. The session stays PENDING_REVIEW (its time already counts);
     * the recap then saves or discards it ([com.ayan.keepup.domain.usecase.ReviewSession]).
     *
     * @return the finished session's id, or null if nothing had finished.
     */
    suspend fun handOffFinished(): Long? = mutex.withLock {
        val finished = _state.value as? RecordingState.Finished ?: return@withLock null
        _state.value = RecordingState.Idle
        finished.sessionId
    }

    // ---- segments ----

    private suspend fun startSegmentLocked() {
        val s = live ?: return
        val free = files.freeBytes()
        if (free < s.quality.minFreeBytesToContinue) {
            logEvent(s.sessionId, SessionEventType.LOW_STORAGE, "free=${free / MB}MB")
            finishLocked(InterruptionReason.LOW_STORAGE)
            return
        }

        val index = s.segmentCount + 1
        val path = files.segmentPath(s.sessionId, index)
        val now = time.elapsedRealtimeMs()
        // Saved first, so a crash from here on is recoverable.
        val segmentId = sessions.addSegment(RecordingSegment(sessionId = s.sessionId, startElapsedMs = now, filePath = path))
        s.segmentCount = index
        s.currentSegmentId = segmentId
        s.currentStartedAt = null
        s.currentStoppedAt = null
        s.phase = RecordingPhase.STARTING
        logEvent(s.sessionId, SessionEventType.SEGMENT_STARTED, "#$index")

        val problem = recorder.startSegment(path, SEGMENT_LENGTH_MS) { event ->
            // Recorder callbacks arrive on their own; queue them behind the lock.
            scope.launch { mutex.withLock { onSegmentEvent(segmentId, event) } }
        }
        if (problem != null) {
            sessions.updateSegment(RecordingSegment(segmentId, s.sessionId, now, now, path, finalized = false))
            segmentFiles.delete(path)
            logEvent(s.sessionId, SessionEventType.SEGMENT_FAILED, "#$index could not start: $problem")
            s.currentSegmentId = null
            s.phase = RecordingPhase.PAUSED
            s.pauseReason = PauseReason.PROBLEM
            s.problem = when (problem) {
                RecorderProblem.CAMERA_NOT_READY -> RecordingProblem.CAMERA_NOT_READY
                RecorderProblem.PERMISSION_MISSING -> RecordingProblem.PERMISSION_MISSING
                RecorderProblem.CAMERA_UNAVAILABLE -> RecordingProblem.CAMERA_IN_USE
            }
        }
        publish()
    }

    private suspend fun onSegmentEvent(segmentId: Long, event: SegmentEvent) {
        val s = live ?: return
        if (s.currentSegmentId != segmentId) return // a late event from an old segment
        when (event) {
            SegmentEvent.Started -> {
                val now = time.elapsedRealtimeMs()
                s.currentStartedAt = now
                if (s.phase == RecordingPhase.STARTING) s.phase = RecordingPhase.RECORDING
                // Frames started now, a moment after we asked: store the real start.
                findSegment(s.sessionId, segmentId)?.let { sessions.updateSegment(it.copy(startElapsedMs = now)) }
                publish()
            }
            is SegmentEvent.Finished -> onSegmentFinished(s, segmentId, event)
        }
    }

    private suspend fun onSegmentFinished(s: LiveSession, segmentId: Long, event: SegmentEvent.Finished) {
        val segment = findSegment(s.sessionId, segmentId) ?: return
        val validMs = validDurationOf(segment, event)
        if (validMs == 0L) segmentFiles.delete(segment.filePath)
        sessions.updateSegment(
            segment.copy(endElapsedMs = time.elapsedRealtimeMs(), finalized = validMs > 0, validDurationMs = validMs),
        )
        logEvent(
            s.sessionId,
            if (validMs > 0) SessionEventType.SEGMENT_FINALIZED else SessionEventType.SEGMENT_FAILED,
            "#${s.segmentCount} ${validMs}ms ${event.outcome}" + (event.detail?.let { " ($it)" } ?: ""),
        )

        // Store the credit now, so it's safe even if the app dies a second later.
        s.creditedMs = creditCalculator.creditedMillis(sessions.getSegments(s.sessionId))
        sessions.getSession(s.sessionId)?.let { sessions.updateSession(it.copy(creditedSeconds = s.creditedMs / 1000)) }
        s.currentSegmentId = null
        s.currentStartedAt = null
        s.currentStoppedAt = null
        if (validMs >= HEALTHY_SEGMENT_MS) s.consecutiveFailures = 0

        when (s.phase) {
            RecordingPhase.STOPPING -> finishLocked(s.stopReason)
            RecordingPhase.PAUSING -> {
                s.phase = RecordingPhase.PAUSED
                publish()
            }
            // The segment ended without being asked to.
            RecordingPhase.STARTING, RecordingPhase.RECORDING -> when (event.outcome) {
                SegmentOutcome.DURATION_LIMIT, SegmentOutcome.OK -> startSegmentLocked()
                SegmentOutcome.INSUFFICIENT_STORAGE -> {
                    logEvent(s.sessionId, SessionEventType.LOW_STORAGE, "recorder ran out of space")
                    finishLocked(InterruptionReason.LOW_STORAGE)
                }
                SegmentOutcome.SOURCE_INACTIVE -> pausedByProblem(s, RecordingProblem.CAMERA_LOST)
                SegmentOutcome.NO_DATA, SegmentOutcome.FAILED -> {
                    s.consecutiveFailures++
                    if (s.consecutiveFailures < MAX_CONSECUTIVE_FAILURES) {
                        startSegmentLocked() // usually a one-off hiccup: carry on with a new file
                    } else {
                        pausedByProblem(s, RecordingProblem.RECORDING_FAILED)
                    }
                }
            }
            RecordingPhase.PAUSED -> publish()
        }
    }

    /**
     * How much of a closed segment counts. A clean finish reports its own length;
     * otherwise we open the file and see what survived.
     */
    private suspend fun validDurationOf(segment: RecordingSegment, event: SegmentEvent.Finished): Long {
        val clean = event.outcome == SegmentOutcome.OK || event.outcome == SegmentOutcome.DURATION_LIMIT
        if (clean && event.recordedDurationMs > 0) return event.recordedDurationMs
        return when (val file = withContext(io) { segmentFiles.inspect(segment.filePath) }) {
            is SegmentFileState.Playable ->
                if (event.recordedDurationMs > 0) minOf(event.recordedDurationMs, file.durationMs) else file.durationMs
            SegmentFileState.Corrupt, SegmentFileState.Missing -> 0L
        }
    }

    private fun pausedByProblem(s: LiveSession, problem: RecordingProblem) {
        s.phase = RecordingPhase.PAUSED
        s.pauseReason = PauseReason.PROBLEM
        s.problem = problem
        publish()
    }

    // ---- stopping ----

    private suspend fun stopLocked(reason: InterruptionReason?) {
        val s = live ?: return
        if (reason != null && s.stopReason == null) s.stopReason = reason
        when (s.phase) {
            RecordingPhase.PAUSED -> finishLocked(s.stopReason)
            RecordingPhase.STARTING, RecordingPhase.RECORDING, RecordingPhase.PAUSING -> {
                if (s.phase != RecordingPhase.PAUSING) s.currentStoppedAt = time.elapsedRealtimeMs()
                val wasPausing = s.phase == RecordingPhase.PAUSING
                s.phase = RecordingPhase.STOPPING
                publish()
                if (!wasPausing) recorder.stopSegment()
                // Safety net: if the recorder never confirms, finish anyway.
                val id = s.sessionId
                scope.launch {
                    delay(STOP_TIMEOUT_MS)
                    mutex.withLock {
                        val current = live
                        if (current?.sessionId == id && current.phase == RecordingPhase.STOPPING) {
                            logEvent(id, SessionEventType.ERROR, "recorder did not confirm the stop")
                            finishLocked(current.stopReason)
                        }
                    }
                }
            }
            RecordingPhase.STOPPING -> Unit
        }
    }

    private suspend fun finishLocked(reason: InterruptionReason?) {
        val s = live ?: return
        storageWatch?.cancel()
        storageWatch = null
        timerWatch?.cancel()
        timerWatch = null

        // A segment still open here (the recorder never confirmed) gets checked on disk,
        // exactly like recovery does after a crash.
        val segments = sessions.getSegments(s.sessionId).map { segment ->
            if (segment.endElapsedMs != null) return@map segment
            val durationMs = when (val file = withContext(io) { segmentFiles.inspect(segment.filePath) }) {
                is SegmentFileState.Playable -> file.durationMs
                else -> 0L
            }
            if (durationMs == 0L) segmentFiles.delete(segment.filePath)
            segment.copy(endElapsedMs = time.elapsedRealtimeMs(), finalized = durationMs > 0, validDurationMs = durationMs)
                .also { sessions.updateSegment(it) }
        }
        val creditedSeconds = creditCalculator.creditedSeconds(segments)
        sessions.getSession(s.sessionId)?.let { session ->
            sessions.updateSession(
                session.copy(
                    status = SessionStatus.PENDING_REVIEW,
                    endTimeMillis = time.currentTimeMillis(),
                    creditedSeconds = creditedSeconds,
                    interruptionReason = reason ?: session.interruptionReason,
                ),
            )
        }
        logEvent(s.sessionId, SessionEventType.SESSION_STOPPED, "credited ${creditedSeconds}s" + (reason?.let { "; $it" } ?: ""))
        live = null
        _state.value = RecordingState.Finished(s.sessionId, s.subject, creditedSeconds, s.segmentCount, reason)
    }

    /** While a session runs, checks free space every [STORAGE_CHECK_INTERVAL_MS] and stops safely if it runs low. */
    private fun startStorageWatch(sessionId: Long) {
        storageWatch?.cancel()
        storageWatch = scope.launch {
            while (true) {
                delay(STORAGE_CHECK_INTERVAL_MS)
                mutex.withLock {
                    val s = live ?: return@withLock
                    if (s.sessionId != sessionId) return@withLock
                    val free = files.freeBytes()
                    if (free < s.quality.minFreeBytesToContinue) {
                        logEvent(sessionId, SessionEventType.LOW_STORAGE, "free=${free / MB}MB")
                        stopLocked(InterruptionReason.LOW_STORAGE)
                    }
                }
            }
        }
    }

    // ---- timers (Countdown and Pomodoro) ----

    /** Checks the timer every [TIMER_TICK_MS] while a timed session runs. */
    private fun startTimerWatch(sessionId: Long) {
        timerWatch?.cancel()
        timerWatch = scope.launch {
            while (true) {
                delay(TIMER_TICK_MS)
                mutex.withLock {
                    val s = live ?: return@withLock
                    if (s.sessionId == sessionId) checkTimerLocked(s)
                }
            }
        }
    }

    /**
     * Moves the timer on. Rounds and countdowns run on focus time (what is being recorded),
     * so a pause stops them; breaks run on the clock.
     * - Countdown: enough focus time → the session ends gently.
     * - Pomodoro: a round's focus time is done → a timed break (a pause: nothing recorded,
     *   no credit); short between rounds, long after the last. A short break ends by itself
     *   and recording carries on; the long break ends the session.
     */
    private suspend fun checkTimerLocked(s: LiveSession) {
        val now = time.elapsedRealtimeMs()
        // A picked break: when its time is up (and its segment has closed), say so once
        // and wait for the user. The Pomodoro rounds don't move meanwhile (no focus time).
        if (s.breakKind == BreakKind.PICKED) {
            val end = s.breakEndsAt
            if (!s.breakComplete && end != null && s.phase == RecordingPhase.PAUSED && now >= end) {
                s.breakComplete = true
                _cues.tryEmit(TimerCue.BREAK_ENDED)
                publish()
            }
            return
        }
        when (val plan = s.timer) {
            TimerPlan.Stopwatch -> Unit
            is TimerPlan.Countdown ->
                if (s.phase == RecordingPhase.RECORDING && s.focusMs(now) >= plan.focusMs) {
                    log.info(TAG, "session ${s.sessionId}: countdown done")
                    _cues.tryEmit(TimerCue.SESSION_COMPLETE)
                    stopLocked(reason = null)
                }
            is TimerPlan.Pomodoro -> {
                val breakEnd = s.breakEndsAt
                when {
                    // A break is over once its segment has closed and the time is up.
                    breakEnd != null -> if (s.phase == RecordingPhase.PAUSED && now >= breakEnd) endBreakLocked(s)
                    s.allRoundsDone -> Unit
                    s.phase == RecordingPhase.RECORDING && s.focusMs(now) >= s.round * plan.focusMs -> {
                        val last = s.round >= plan.rounds
                        s.breakKind = if (last) BreakKind.LONG else BreakKind.SHORT
                        s.breakEndsAt = now + if (last) plan.longBreakMs else plan.shortBreakMs
                        _cues.tryEmit(TimerCue.BREAK_STARTED)
                        pauseLocked(s, PauseReason.BREAK, "round ${s.round} of ${plan.rounds} done")
                    }
                }
            }
        }
    }

    private suspend fun endBreakLocked(s: LiveSession) {
        if (s.breakKind == BreakKind.LONG) {
            // Every round and the long break are done: the session is complete.
            log.info(TAG, "session ${s.sessionId}: pomodoro complete")
            _cues.tryEmit(TimerCue.SESSION_COMPLETE)
            stopLocked(reason = null)
            return
        }
        clearBreak(s)
        if (s.away) {
            // Not recording in the background: wait for the user, like any pause while away.
            s.pauseReason = PauseReason.BACKGROUND
            publish()
        } else {
            _cues.tryEmit(TimerCue.BREAK_ENDED)
            resumeLocked(s)
        }
    }

    // ---- helpers ----

    private fun publish() {
        val s = live ?: return
        _state.value = RecordingState.Active(
            sessionId = s.sessionId,
            subject = s.subject,
            intention = s.intention,
            phase = s.phase,
            creditedMsBeforeCurrentSegment = s.creditedMs,
            currentSegmentStartedAtMs = s.currentStartedAt,
            currentSegmentStoppedAtMs = s.currentStoppedAt,
            pauseReason = s.pauseReason,
            problem = s.problem,
            segmentCount = s.segmentCount,
            timer = TimerStatus(s.timer, s.round, s.breakKind, s.breakEndsAt, s.breakComplete, s.allRoundsDone),
            quality = s.quality,
        )
    }

    private suspend fun findSegment(sessionId: Long, segmentId: Long): RecordingSegment? =
        sessions.getSegments(sessionId).firstOrNull { it.id == segmentId }

    private suspend fun logEvent(sessionId: Long, type: SessionEventType, reason: String?) {
        sessions.logEvent(SessionEvent(sessionId = sessionId, timestampMillis = time.currentTimeMillis(), type = type, reason = reason))
        log.info(TAG, "session $sessionId: $type ${reason.orEmpty()}")
    }

    companion object {
        private const val TAG = "KeepupSession"
        private const val MB = 1024L * 1024L

        /** A new file every 5 minutes (decision log). */
        const val SEGMENT_LENGTH_MS = 5 * 60 * 1000L

        /** About 2 hours of 720p video at our bitrate (1080p: [VideoQuality.FHD]'s limits). */
        val MIN_FREE_BYTES_TO_START = VideoQuality.HD.minFreeBytesToStart

        /** Below this we stop safely rather than risk filling the phone. */
        val MIN_FREE_BYTES_TO_CONTINUE = VideoQuality.HD.minFreeBytesToContinue
        const val STORAGE_CHECK_INTERVAL_MS = 30_000L

        /** After this many failed segments in a row, pause and tell the user instead of retrying. */
        const val MAX_CONSECUTIVE_FAILURES = 3

        /** A segment at least this long means the recorder is healthy again. */
        const val HEALTHY_SEGMENT_MS = 10_000L
        const val STOP_TIMEOUT_MS = 5_000L

        /** How often a Countdown/Pomodoro checks whether a round, break or countdown is over. */
        const val TIMER_TICK_MS = 1_000L
    }
}
