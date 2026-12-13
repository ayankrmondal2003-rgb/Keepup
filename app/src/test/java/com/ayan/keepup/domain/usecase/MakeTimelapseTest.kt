package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.TimelapseLength
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.repository.TimelapseEngine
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
        var gate: CompletableDeferred<Unit>? = null
        var failWith: Exception? = null
        override suspend fun render(videoPaths: List<String>, targetSeconds: Int, outPath: String, onProgress: (Float) -> Unit) {
            calls += videoPaths to targetSeconds
            onProgress(0.5f)
            gate?.await()
            failWith?.let { throw it }
        }
    }

    private val sessions = FakeSessionRepository()
    private val files = FakeRecordingFiles()
    private val engine = FakeEngine()

    private fun TestScope.maker() = MakeTimelapse(sessions, files, engine, SilentLogger, backgroundScope)

    private suspend fun sessionWithVideo(): Long {
        val id = sessions.createSession(ProductivitySession(subject = "chem", startTimeMillis = 1, endTimeMillis = 2, status = SessionStatus.PENDING_REVIEW))
        // Added out of order: the engine must get them in recording order.
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 400, endElapsedMs = 500, filePath = "/b.mp4", finalized = true, validDurationMs = 100))
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 0, endElapsedMs = 300, filePath = "/a.mp4", finalized = true, validDurationMs = 300))
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 600, endElapsedMs = 600, filePath = "/lost.mp4", finalized = false, validDurationMs = 0))
        return id
    }

    private suspend fun media(id: Long) = sessions.getSession(id)!!.media

    @Test
    fun `opening a recap makes a 30 s time-lapse from the saved segments in order`() = runTest {
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()

        make.ensure(id)
        runCurrent()

        assertEquals(listOf(listOf("/a.mp4", "/b.mp4") to 30), engine.calls)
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

        make.request(id, TimelapseLength.S60)
        runCurrent()
        assertEquals(TimelapseStatus.MAKING, media(id).timelapseStatus)
        assertTrue(engine.calls.isEmpty())

        make.onAppVisible()
        runCurrent()
        assertEquals(listOf(listOf("/a.mp4", "/b.mp4") to 60), engine.calls)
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
        make.request(id, media(id).timelapseLength)
        runCurrent()
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
        assertNull(media(id).timelapseError)
    }

    @Test
    fun `picking another length while one is being made switches to the new length`() = runTest {
        val make = maker().apply { onAppVisible() }
        val id = sessionWithVideo()
        engine.gate = CompletableDeferred()

        make.ensure(id)
        runCurrent()
        engine.gate = null
        make.request(id, TimelapseLength.S45)
        runCurrent()

        assertEquals(listOf(30, 45), engine.calls.map { it.second })
        assertEquals(TimelapseLength.S45, media(id).timelapseLength)
        assertEquals(TimelapseStatus.DONE, media(id).timelapseStatus)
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
}
