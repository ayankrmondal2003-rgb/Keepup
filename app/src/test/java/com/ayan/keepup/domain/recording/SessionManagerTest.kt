package com.ayan.keepup.domain.recording

import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.VideoQuality
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.domain.usecase.CreditCalculator
import com.ayan.keepup.domain.usecase.RecoverUnfinishedSessionsUseCase
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.FakeSegmentFileStore
import com.ayan.keepup.testing.FakeSegmentRecorder
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.SilentLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionManagerTest {

    private val minute = 60_000L

    /** Everything a test needs; the clock follows the test's virtual time. */
    private inner class Harness(val test: TestScope) {
        val repo = FakeSessionRepository()
        val recorder = FakeSegmentRecorder()
        val files = FakeRecordingFiles()
        val fileStore = FakeSegmentFileStore()
        val clock = object : TimeSource {
            override fun elapsedRealtimeMs() = 1_000_000 + test.testScheduler.currentTime
            override fun currentTimeMillis() = 1_765_000_000_000 + test.testScheduler.currentTime
        }
        val manager = SessionManager(
            sessions = repo,
            recorder = recorder,
            files = files,
            segmentFiles = fileStore,
            creditCalculator = CreditCalculator(),
            recoverUnfinished = RecoverUnfinishedSessionsUseCase(repo, fileStore, CreditCalculator(), clock),
            time = clock,
            log = SilentLogger,
            scope = test.backgroundScope,
            io = StandardTestDispatcher(test.testScheduler),
        )

        val state get() = manager.state.value
        val active get() = state as RecordingState.Active

        suspend fun session(id: Long = 1) = repo.getSession(id)!!
        suspend fun segments(id: Long = 1) = repo.getSegments(id)

        /** Lets queued recorder callbacks run. */
        fun settle() = test.runCurrent()

        /** Records for [ms] of virtual time, then the camera closes the file with [outcome]. */
        fun recordFor(ms: Long, outcome: SegmentOutcome = SegmentOutcome.OK, recordedMs: Long = ms) {
            test.advanceTimeBy(ms)
            recorder.finish(recordedMs, outcome)
            settle()
        }
    }

    private fun runHarness(block: suspend Harness.() -> Unit) = runTest { Harness(this).block() }

    @Test
    fun `start creates an active session and records the first segment`() = runHarness {
        val result = manager.start("chemistry", "ch. 7")
        settle()

        assertEquals(StartResult.Started(1), result)
        assertEquals(SessionStatus.ACTIVE, session().status)
        assertEquals("ch. 7", session().intention)
        // The segment row exists before any video is written, so a crash is recoverable.
        assertEquals(listOf("/rec/session_1/segment_1.mp4"), segments().map { it.filePath })
        assertEquals(RecordingPhase.RECORDING, active.phase)
        assertEquals(1, active.segmentCount)
    }

    @Test
    fun `a full segment rolls over into the next file and its time is credited at once`() = runHarness {
        manager.start("dsa", null)
        settle()
        recordFor(5 * minute, SegmentOutcome.DURATION_LIMIT)

        assertEquals(2, recorder.startedPaths.size)
        assertEquals(RecordingPhase.RECORDING, active.phase)
        assertEquals(300L, session().creditedSeconds)
        assertTrue(segments().first().finalized)
    }

    @Test
    fun `pauses never count and resume starts a new segment`() = runHarness {
        manager.start("reading", null)
        settle()
        test.advanceTimeBy(2 * minute)
        manager.pause(PauseReason.USER)
        recorder.finish(2 * minute)
        settle()
        assertEquals(RecordingPhase.PAUSED, active.phase)
        assertEquals(PauseReason.USER, active.pauseReason)

        test.advanceTimeBy(10 * minute) // the break
        manager.resume()
        settle()
        assertEquals(2, recorder.startedPaths.size)
        test.advanceTimeBy(3 * minute)
        manager.stop()
        recorder.finish(3 * minute)
        settle()

        val finished = state as RecordingState.Finished
        assertEquals(5 * 60L, finished.creditedSeconds)
        assertEquals(SessionStatus.PENDING_REVIEW, session().status)
        assertEquals(5 * 60L, session().creditedSeconds)
        assertNull(session().interruptionReason)
    }

    @Test
    fun `the live timer freezes when pause is pressed`() = runHarness {
        manager.start("chem", null)
        settle()
        test.advanceTimeBy(90_000)
        val now = { 1_000_000 + test.testScheduler.currentTime }
        assertEquals(90_000L, active.creditedMsAt(now()))

        manager.pause(PauseReason.BREAK)
        test.advanceTimeBy(5_000) // closing the file takes a moment
        assertEquals(90_000L, active.creditedMsAt(now()))
    }

    @Test
    fun `stop waits for the last segment to be saved`() = runHarness {
        manager.start("chem", null)
        settle()
        test.advanceTimeBy(minute)
        manager.stop()
        assertEquals(RecordingPhase.STOPPING, active.phase)
        assertEquals(1, recorder.stopRequests)

        recorder.finish(minute)
        settle()
        assertEquals(60L, (state as RecordingState.Finished).creditedSeconds)
    }

    @Test
    fun `stopping while paused finishes straight away`() = runHarness {
        manager.start("chem", null)
        settle()
        recordFor(minute, SegmentOutcome.SOURCE_INACTIVE) // camera went away
        fileStore.files["/rec/session_1/segment_1.mp4"] = SegmentFileState.Playable(minute)
        manager.stop()
        assertTrue(state is RecordingState.Finished)
    }

    @Test
    fun `not enough space to start creates nothing`() = runHarness {
        files.freeBytes = 100L * 1024 * 1024

        val result = manager.start("chem", null)

        assertTrue(result is StartResult.LowStorage)
        assertEquals(RecordingState.Idle, state)
        assertTrue(repo.getSessionsWithStatus(SessionStatus.entries.toSet()).isEmpty())
        assertTrue(recorder.startedPaths.isEmpty())
    }

    @Test
    fun `1080p needs 1_1 GB to start, while 720p starts with the same space`() = runHarness {
        files.freeBytes = 800L * 1024 * 1024

        assertTrue(manager.start("chem", null, quality = VideoQuality.FHD) is StartResult.LowStorage)
        assertEquals(RecordingState.Idle, state)

        assertTrue(manager.start("chem", null, quality = VideoQuality.HD) is StartResult.Started)
        settle()
        assertEquals(VideoQuality.HD, active.quality)
    }

    @Test
    fun `a 1080p session stops safely below 450 MB, where 720p would keep going`() = runHarness {
        files.freeBytes = 2L * 1024 * 1024 * 1024
        manager.start("chem", null, quality = VideoQuality.FHD)
        settle()
        assertEquals(VideoQuality.FHD, active.quality)
        test.advanceTimeBy(50_000)
        files.freeBytes = 400L * 1024 * 1024 // plenty for 720p (200 MB), too little for 1080p
        test.advanceTimeBy(10_001)
        assertEquals(RecordingPhase.STOPPING, active.phase)

        recorder.finish(minute)
        settle()
        assertEquals(InterruptionReason.LOW_STORAGE, (state as RecordingState.Finished).interruption)
        assertEquals(60L, (state as RecordingState.Finished).creditedSeconds)
    }

    @Test
    fun `running low on space mid-session stops safely and keeps the credit`() = runHarness {
        manager.start("chem", null)
        settle()
        test.advanceTimeBy(50_000)
        files.freeBytes = 150L * 1024 * 1024
        // The storage check runs every 30 s; the next one (at 60 s) notices.
        test.advanceTimeBy(10_001)
        assertEquals(RecordingPhase.STOPPING, active.phase)

        recorder.finish(minute)
        settle()
        val finished = state as RecordingState.Finished
        assertEquals(InterruptionReason.LOW_STORAGE, finished.interruption)
        assertEquals(InterruptionReason.LOW_STORAGE, session().interruptionReason)
        assertEquals(60L, finished.creditedSeconds)
        assertTrue(repo.events.any { it.type == SessionEventType.LOW_STORAGE })
    }

    @Test
    fun `the recorder running out of space ends the session`() = runHarness {
        manager.start("chem", null)
        settle()
        fileStore.files["/rec/session_1/segment_1.mp4"] = SegmentFileState.Playable(40_000)
        recordFor(40_000, SegmentOutcome.INSUFFICIENT_STORAGE)

        val finished = state as RecordingState.Finished
        assertEquals(InterruptionReason.LOW_STORAGE, finished.interruption)
        assertEquals(40L, finished.creditedSeconds)
    }

    @Test
    fun `camera taken mid-recording pauses with a message and keeps what was saved`() = runHarness {
        manager.start("chem", null)
        settle()
        // CameraX closes the file cleanly when the camera goes away; we check it.
        fileStore.files["/rec/session_1/segment_1.mp4"] = SegmentFileState.Playable(2 * minute)
        recordFor(2 * minute, SegmentOutcome.SOURCE_INACTIVE)

        assertEquals(RecordingPhase.PAUSED, active.phase)
        assertEquals(RecordingProblem.CAMERA_LOST, active.problem)
        assertEquals(120L, session().creditedSeconds)
    }

    @Test
    fun `a camera problem report pauses the recording`() = runHarness {
        manager.start("chem", null)
        settle()
        manager.reportCameraProblem(RecordingProblem.CAMERA_IN_USE)
        assertEquals(1, recorder.stopRequests)
        recorder.finish(0, SegmentOutcome.NO_DATA)
        settle()

        assertEquals(RecordingPhase.PAUSED, active.phase)
        assertEquals(RecordingProblem.CAMERA_IN_USE, active.problem)
    }

    @Test
    fun `a broken segment is deleted, earns nothing, and recording carries on`() = runHarness {
        manager.start("chem", null)
        settle()
        fileStore.files["/rec/session_1/segment_1.mp4"] = SegmentFileState.Corrupt
        recordFor(minute, SegmentOutcome.FAILED, recordedMs = 0)

        assertEquals(listOf("/rec/session_1/segment_1.mp4"), fileStore.deleted)
        assertEquals(false, segments().first().finalized)
        assertEquals(0L, session().creditedSeconds)
        assertEquals(RecordingPhase.RECORDING, active.phase)
        assertEquals(2, recorder.startedPaths.size)
    }

    @Test
    fun `repeated failures pause instead of retrying forever`() = runHarness {
        manager.start("chem", null)
        settle()
        repeat(SessionManager.MAX_CONSECUTIVE_FAILURES) { recordFor(1_000, SegmentOutcome.FAILED, recordedMs = 0) }

        assertEquals(RecordingPhase.PAUSED, active.phase)
        assertEquals(RecordingProblem.RECORDING_FAILED, active.problem)
        assertEquals(SessionManager.MAX_CONSECUTIVE_FAILURES, recorder.startedPaths.size)
    }

    @Test
    fun `a segment that can't start pauses with the reason`() = runHarness {
        recorder.nextProblem = RecorderProblem.PERMISSION_MISSING
        manager.start("chem", null)
        settle()

        assertEquals(RecordingPhase.PAUSED, active.phase)
        assertEquals(RecordingProblem.PERMISSION_MISSING, active.problem)
        assertEquals(false, segments().single().finalized)

        // Once fixed, resume works.
        manager.resume()
        settle()
        assertEquals(RecordingPhase.RECORDING, active.phase)
        assertNull(active.problem)
    }

    @Test
    fun `if the recorder never confirms the stop, the session still finishes`() = runHarness {
        manager.start("chem", null)
        settle()
        test.advanceTimeBy(minute)
        fileStore.files["/rec/session_1/segment_1.mp4"] = SegmentFileState.Playable(minute)
        manager.stop()
        test.advanceTimeBy(SessionManager.STOP_TIMEOUT_MS + 1)
        settle()

        val finished = state as RecordingState.Finished
        assertEquals(60L, finished.creditedSeconds)
        assertTrue(segments().single().finalized)
    }

    @Test
    fun `start recovers sessions left over from a crash first`() = runHarness {
        val oldId = repo.createSession(ProductivitySession(subject = "old", startTimeMillis = 1))
        repo.addSegment(RecordingSegment(sessionId = oldId, startElapsedMs = 0, filePath = "/old.mp4"))
        fileStore.files["/old.mp4"] = SegmentFileState.Playable(4 * minute)

        val result = manager.start("new", null) as StartResult.Started
        settle()

        val old = repo.getSession(oldId)!!
        assertEquals(SessionStatus.INTERRUPTED, old.status)
        assertEquals(240L, old.creditedSeconds)
        assertEquals(SessionStatus.ACTIVE, repo.getSession(result.sessionId)!!.status)
    }

    @Test
    fun `start twice keeps the running session`() = runHarness {
        manager.start("chem", null)
        settle()
        assertEquals(StartResult.AlreadyRunning(1), manager.start("chem", null))
        assertEquals(1, recorder.startedPaths.size)
    }

    @Test
    fun `hand-off returns the finished session and leaves it waiting for review`() = runHarness {
        val id = (manager.start("chem", null) as StartResult.Started).sessionId
        settle()
        test.advanceTimeBy(minute)
        manager.stop()
        recorder.finish(minute)
        settle()

        assertEquals(id, manager.handOffFinished())
        assertEquals(SessionStatus.PENDING_REVIEW, session().status)
        assertEquals(RecordingState.Idle, state)
        assertEquals(null, manager.handOffFinished()) // nothing left to hand off
    }

    // ---- timers ----

    /** 2-min rounds, 1-min short break, 2 rounds, 1-min long break (short, for tests). */
    private val pomodoro = TimerPlan.Pomodoro(focusMs = 2 * minute, shortBreakMs = minute, rounds = 2, longBreakMs = minute)

    /** Collects the engine's vibration cues. */
    private fun Harness.collectCues(): List<TimerCue> {
        val cues = mutableListOf<TimerCue>()
        test.backgroundScope.launch(UnconfinedTestDispatcher(test.testScheduler)) { manager.cues.toList(cues) }
        return cues
    }

    @Test
    fun `countdown ends the session once enough focus time is recorded, pauses extend it`() = runHarness {
        val cues = collectCues()
        manager.start("chem", null, TimerPlan.Countdown(focusMs = 3 * minute))
        settle()
        test.advanceTimeBy(minute)
        manager.pause(PauseReason.USER)
        recorder.finish(minute)
        settle()
        test.advanceTimeBy(10 * minute) // a pause: the countdown waits
        assertTrue(state is RecordingState.Active)
        manager.resume()
        settle()
        test.advanceTimeBy(2 * minute + 1_500)

        assertEquals(RecordingPhase.STOPPING, active.phase)
        assertEquals(listOf(TimerCue.SESSION_COMPLETE), cues)
        recorder.finish(2 * minute)
        settle()
        assertEquals(3 * 60L, (state as RecordingState.Finished).creditedSeconds)
        assertNull(session().interruptionReason) // a normal, complete session
    }

    @Test
    fun `pomodoro runs rounds with breaks, then the long break ends the session`() = runHarness {
        val cues = collectCues()
        manager.start("chem", null, pomodoro)
        settle()
        assertEquals(1, active.timer.round)

        // Round 1 done → short break: recording stops, nothing is credited during it.
        test.advanceTimeBy(2 * minute + 500)
        assertEquals(BreakKind.SHORT, active.timer.breakKind)
        assertEquals(PauseReason.BREAK, active.pauseReason)
        recorder.finish(2 * minute)
        settle()
        assertEquals(RecordingPhase.PAUSED, active.phase)

        // The break ends by itself and round 2 starts recording.
        test.advanceTimeBy(minute + 1_000)
        assertEquals(RecordingPhase.RECORDING, active.phase)
        assertEquals(2, active.timer.round)
        assertNull(active.timer.breakKind)
        assertEquals(2, recorder.startedPaths.size)

        // Round 2 (the last) done → long break → the session ends by itself.
        test.advanceTimeBy(2 * minute + 1_000)
        assertEquals(BreakKind.LONG, active.timer.breakKind)
        recorder.finish(2 * minute)
        settle()
        test.advanceTimeBy(minute + 1_000)

        val finished = state as RecordingState.Finished
        assertEquals(4 * 60L, finished.creditedSeconds)
        assertEquals(
            listOf(TimerCue.BREAK_STARTED, TimerCue.BREAK_ENDED, TimerCue.BREAK_STARTED, TimerCue.SESSION_COMPLETE),
            cues,
        )
    }

    @Test
    fun `rounds count focus time, so a pause holds the round`() = runHarness {
        manager.start("chem", null, pomodoro)
        settle()
        test.advanceTimeBy(minute)
        manager.pause(PauseReason.USER)
        recorder.finish(minute)
        settle()
        test.advanceTimeBy(5 * minute)
        manager.resume()
        settle()
        test.advanceTimeBy(minute - 2_000)
        assertNull(active.timer.breakKind) // only 1:58 of focus so far
        test.advanceTimeBy(3_000)
        assertEquals(BreakKind.SHORT, active.timer.breakKind)
    }

    @Test
    fun `resuming during a short break starts the next round early`() = runHarness {
        manager.start("chem", null, pomodoro)
        settle()
        test.advanceTimeBy(2 * minute + 500)
        recorder.finish(2 * minute)
        settle()
        test.advanceTimeBy(10_000)
        manager.resume()
        settle()

        assertEquals(RecordingPhase.RECORDING, active.phase)
        assertEquals(2, active.timer.round)
        assertNull(active.timer.breakEndsAtMs)
    }

    @Test
    fun `a break that ends while the app is away waits for the user`() = runHarness {
        manager.start("chem", null, pomodoro)
        settle()
        test.advanceTimeBy(2 * minute + 500)
        recorder.finish(2 * minute)
        settle()
        manager.pause(PauseReason.BACKGROUND) // left the app during the break
        test.advanceTimeBy(minute + 1_000)

        assertEquals(RecordingPhase.PAUSED, active.phase)
        assertEquals(PauseReason.BACKGROUND, active.pauseReason)
        assertEquals(2, active.timer.round)
        assertEquals(1, recorder.startedPaths.size) // nothing recorded in the background

        manager.appVisible()
        manager.resume()
        settle()
        assertEquals(2, recorder.startedPaths.size)
        assertEquals(2, active.timer.round)
    }

    @Test
    fun `resuming during the long break keeps going without more rounds`() = runHarness {
        manager.start("chem", null, pomodoro.copy(rounds = 1))
        settle()
        test.advanceTimeBy(2 * minute + 500)
        assertEquals(BreakKind.LONG, active.timer.breakKind)
        recorder.finish(2 * minute)
        settle()
        manager.resume()
        settle()
        test.advanceTimeBy(10 * minute) // no more breaks, no automatic end

        assertEquals(RecordingPhase.RECORDING, active.phase)
        assertTrue(active.timer.allRoundsDone)
    }

    @Test
    fun `a picked break pauses, says when it's over, and waits for Resume`() = runHarness {
        val cues = collectCues()
        manager.start("chem", null)
        settle()
        test.advanceTimeBy(minute)
        manager.takeBreak(5 * minute)
        recorder.finish(minute)
        settle()

        assertEquals(RecordingPhase.PAUSED, active.phase)
        assertEquals(PauseReason.BREAK, active.pauseReason)
        assertEquals(BreakKind.PICKED, active.timer.breakKind)
        assertEquals(5 * minute, active.timer.breakLeftMs(clock.elapsedRealtimeMs()))

        test.advanceTimeBy(5 * minute + 1_000)
        assertTrue(active.timer.breakComplete)
        assertEquals(listOf(TimerCue.BREAK_ENDED), cues)
        assertEquals(RecordingPhase.PAUSED, active.phase) // no automatic resume
        test.advanceTimeBy(10 * minute)
        assertEquals(1, recorder.startedPaths.size)

        manager.resume()
        settle()
        assertEquals(RecordingPhase.RECORDING, active.phase)
        assertNull(active.timer.breakKind)
        assertFalse(active.timer.breakComplete)
        assertEquals(minute, active.creditedMsBeforeCurrentSegment) // the break earned nothing
    }

    @Test
    fun `a picked break holds the pomodoro round and resuming early keeps the round`() = runHarness {
        manager.start("chem", null, pomodoro)
        settle()
        test.advanceTimeBy(minute)
        manager.takeBreak(10 * minute)
        recorder.finish(minute)
        settle()
        test.advanceTimeBy(2 * minute)
        manager.resume()
        settle()

        assertEquals(1, active.timer.round)
        assertNull(active.timer.breakKind)
        assertEquals(RecordingPhase.RECORDING, active.phase)
    }
}
