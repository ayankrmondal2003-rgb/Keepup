package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.TimelapseLength
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.model.VideoQuality
import com.ayan.keepup.domain.repository.TimelapseEngine
import com.ayan.keepup.domain.repository.TimelapseMade
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.SilentLogger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// runCurrent also runs the work in backgroundScope (advanceUntilIdle skips it).
@OptIn(ExperimentalCoroutinesApi::class)
class MakeTimelapseTest {

    /** Records calls; [gate] (if set) holds the export until completed; [failWith] makes it throw. */
    private class FakeEngine : TimelapseEngine {
        val calls = mutableListOf<Pair<List<String>, Int>>()
        val allowed = mutableListOf<Boolean>()
        var gate: CompletableDeferred<Unit>? = null
        var failWith: Exception? = null
        /** The recordings' quality; a 1080p one is made in 720p when 1080p isn't allowed or [fhdFails]. */
        var source = VideoQuality.HD
        var fhdFails = false
        override suspend fun render(
            videoPaths: List<String>,
            targetSeconds: Int,
            outPath: String,
            allowFhd: Boolean,
            onProgress: (Float) -> Unit,
        ): TimelapseMade {
            calls += videoPaths to targetSeconds
            allowed += allowFhd
            onProgress(0.5f)
            gate?.await()
            failWith?.let { throw it }
            val made = if (source == VideoQuality.FHD && allowFhd && !fhdFails) VideoQuality.FHD else VideoQuality.HD
            return TimelapseMade(source, made)
        }
    }

    private val sessions = FakeSessionRepository()
    private val files = FakeRecordingFiles()
    private val engine = FakeEngine()

    private fun TestScope.maker() = MakeTimelapse(sessions, files, engine, SilentLogger, backgroundScope)

    /** 1 h 12 m of focus: an 18 s time-lapse (one second per four minutes). */
    private suspend fun sessionWithVideo(): Long {
        val id = sessions.createSession(
            ProductivitySession(subject = "chem", startTimeMillis = 1, endTimeMillis = 2, status = SessionStatus.PENDING_REVIEW, creditedSeconds = 72 * 60),
        )
        // Added out of order: the engine must get them in recording order.
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 400, endElapsedMs = 500, filePath = "/b.mp4", finalized = true, validDurationMs = 100))
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 0, endElapsedMs = 300, filePath = "/a.mp4", finalized = true, validDurationMs = 300))
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 600, endElapsedMs = 600, filePath = "/lost.mp4", finalized = false, validDurationMs = 0))
        return id
    }

    private suspend fun media(id: Long) = sessions.getSession(id)!!.media

    @Test
    fun `opening the studio makes the time-lapse at its automatic length from the saved segments in order`() = runTest {
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()

        make.ensure(id)
        runCurrent()

        assertEquals(listOf(listOf("/a.mp4", "/b.mp4") to 18), engine.calls)
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
        assertEquals("/timelapses/session_$id.mp4", media(id).timelapsePath)
        assertNull(make.progress.value[id])

        make.ensure(id) // already done: nothing more
        runCurrent()
        assertEquals(1, engine.calls.size)
    }

    @Test
    fun `nothing is made while the app is hidden, and it starts when the app is back`() = runTest {
        val make = maker() // not visible yet
        val id = sessionWithVideo()

        make.request(id, 30)
        runCurrent()
        assertEquals(TimelapseStatus.MAKING, media(id).timelapseStatus)
        assertTrue(engine.calls.isEmpty())

        make.onAppVisible()
        runCurrent()
        assertEquals(listOf(listOf("/a.mp4", "/b.mp4") to 30), engine.calls)
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
    }

    @Test
    fun `leaving the app halfway stops the export and it starts again on return`() = runTest {
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()
        engine.gate = CompletableDeferred()

        make.ensure(id)
        runCurrent()
        assertEquals(0.5f, make.progress.value[id])

        make.onAppHidden()
        runCurrent()
        assertEquals(TimelapseStatus.MAKING, media(id).timelapseStatus)
        assertNull(make.progress.value[id])

        engine.gate = null
        make.onAppVisible()
        runCurrent()
        assertEquals(2, engine.calls.size)
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
    }

    @Test
    fun `a failure is saved for Retry, and Retry makes it again`() = runTest {
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()
        engine.failWith = IllegalStateException("encoder broke")

        make.ensure(id)
        runCurrent()
        assertEquals(TimelapseStatus.FAILED, media(id).timelapseStatus)
        assertEquals("encoder broke", media(id).timelapseError)

        engine.failWith = null
        make.retry(id)
        runCurrent()
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
        assertNull(media(id).timelapseError)
    }

    @Test
    fun `asking for another length while one is being made switches to the new length`() = runTest {
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()
        engine.gate = CompletableDeferred()

        make.ensure(id)
        runCurrent()
        engine.gate = null
        make.request(id, 25)
        runCurrent()

        assertEquals(listOf(18, 25), engine.calls.map { it.second })
        assertEquals(25, media(id).timelapseSeconds)
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
    }

    @Test
    fun `a 1080p session gets a 1080p time-lapse with nothing to explain`() = runTest {
        engine.source = VideoQuality.FHD
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()

        make.ensure(id)
        runCurrent()

        assertEquals(listOf(true), engine.allowed)
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
        assertNull(media(id).timelapseError)
    }

    @Test
    fun `with under 600 MB free a 1080p session's time-lapse is made in 720p and says why`() = runTest {
        engine.source = VideoQuality.FHD
        files.freeBytes = MakeTimelapse.MIN_FREE_BYTES_FHD - 1
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()

        make.ensure(id)
        runCurrent()

        assertEquals(listOf(false), engine.allowed)
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
        assertEquals(MakeTimelapse.MADE_720_FOR_SPACE, media(id).timelapseError)
    }

    @Test
    fun `a 1080p time-lapse that falls back to 720p says so, and a 720p session says nothing`() = runTest {
        engine.source = VideoQuality.FHD
        engine.fhdFails = true
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()
        make.ensure(id)
        runCurrent()
        assertEquals(MakeTimelapse.MADE_720_AFTER_FAILURE, media(id).timelapseError)

        // 720p recordings with little space: 720p as always, no note.
        engine.source = VideoQuality.HD
        files.freeBytes = MakeTimelapse.MIN_FREE_BYTES
        val other = sessionWithVideo()
        make.ensure(other)
        runCurrent()
        assertEquals(TimelapseStatus.DONE, media(other).timelapseStatus)
        assertNull(media(other).timelapseError)
    }

    @Test
    fun `low storage fails with a clear reason and never starts the export`() = runTest {
        files.freeBytes = MakeTimelapse.MIN_FREE_BYTES - 1
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()

        make.ensure(id)
        runCurrent()

        assertTrue(engine.calls.isEmpty())
        assertEquals(TimelapseStatus.FAILED, media(id).timelapseStatus)
        assertEquals(MakeTimelapse.LOW_STORAGE, media(id).timelapseError)
    }

    @Test
    fun `a session discarded during the export leaves no files behind`() = runTest {
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()
        val gate = CompletableDeferred<Unit>()
        engine.gate = gate

        make.ensure(id)
        runCurrent()
        sessions.deleteSession(id)
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf(id), files.deletedSessions)
    }

    @Test
    fun `a session without video gets no time-lapse`() = runTest {
        val make = maker().apply { onAppVisible() }
        val id = sessions.createSession(ProductivitySession(subject = "chem", startTimeMillis = 1, endTimeMillis = 2, status = SessionStatus.SAVED))

        make.ensure(id)
        runCurrent()

        assertTrue(engine.calls.isEmpty())
        assertEquals(TimelapseStatus.FAILED, media(id).timelapseStatus)
        assertEquals(MakeTimelapse.NO_VIDEO, media(id).timelapseError)
    }

    @Test
    fun `the length grows with focus time between 15 and 30 seconds`() {
        assertEquals(15, TimelapseLength.forFocus(0))
        assertEquals(15, TimelapseLength.forFocus(59 * 60))
        assertEquals(18, TimelapseLength.forFocus(72 * 60))
        assertEquals(30, TimelapseLength.forFocus(2 * 3600))
        assertEquals(30, TimelapseLength.forFocus(6 * 3600))
    }
}
