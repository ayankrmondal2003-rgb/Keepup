package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.testing.FakeSegmentFileStore
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.FakeTimeSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoverUnfinishedSessionsUseCaseTest {

    private val repo = FakeSessionRepository()
    private val files = FakeSegmentFileStore()
    private val time = FakeTimeSource(wallClockMs = 50_000_000)
    private val recover = RecoverUnfinishedSessionsUseCase(repo, files, CreditCalculator(), time)

    private val startWallClock = 10_000_000L

    private suspend fun session(
        status: SessionStatus = SessionStatus.ACTIVE,
        reason: InterruptionReason? = null,
        endTime: Long? = null,
    ) = repo.createSession(
        ProductivitySession(
            subject = "chem", startTimeMillis = startWallClock, status = status,
            interruptionReason = reason, endTimeMillis = endTime, intention = "finish ch. 7",
        ),
    )

    private suspend fun segment(
        sessionId: Long,
        startS: Long,
        endS: Long?,
        file: SegmentFileState,
        finalized: Boolean = endS != null,
        videoS: Long = if (finalized && endS != null) endS - startS else 0,
    ): Long {
        val path = "s$sessionId/seg_$startS.mp4"
        files.files[path] = file
        return repo.addSegment(
            RecordingSegment(
                sessionId = sessionId, startElapsedMs = startS * 1000, endElapsedMs = endS?.let { it * 1000 },
                filePath = path, finalized = finalized, validDurationMs = videoS * 1000,
            ),
        )
    }

    @Test
    fun `killed mid-session - playable segments credited, corrupt last one dropped`() = runTest {
        val id = session()
        segment(id, 0, 300, SegmentFileState.Playable(300_000))
        segment(id, 300, 600, SegmentFileState.Playable(300_000))
        segment(id, 600, null, SegmentFileState.Corrupt) // being written when the app died

        val result = recover()

        val recovered = repo.getSession(id)!!
        assertEquals(SessionStatus.INTERRUPTED, recovered.status)
        assertEquals(InterruptionReason.PROCESS_DIED, recovered.interruptionReason)
        assertEquals(600, recovered.creditedSeconds)
        assertEquals("finish ch. 7", recovered.intention) // nothing else is lost

        val last = repo.getSegments(id).last()
        assertFalse(last.finalized)
        assertEquals(0, last.validDurationMs)
        assertEquals(listOf("s$id/seg_600.mp4"), files.deleted)

        assertEquals(listOf(RecoverUnfinishedSessionsUseCase.RecoveredSession(id, 600, 2)), result.recovered)
        assertTrue(repo.events.any { it.sessionId == id && it.type == SessionEventType.RECOVERED })
    }

    @Test
    fun `last segment that is actually playable is rescued using the file's duration`() = runTest {
        val id = session()
        segment(id, 0, 300, SegmentFileState.Playable(300_000))
        // Not finalized in the database, but the file turned out complete (e.g. the
        // process died just after CameraX finished writing it).
        segment(id, 300, null, SegmentFileState.Playable(95_000))

        recover()

        val last = repo.getSegments(id).last()
        assertTrue(last.finalized)
        assertEquals(95_000, last.validDurationMs)
        assertEquals(395_000L, last.endElapsedMs) // filled in from the duration
        assertEquals(395, repo.getSession(id)!!.creditedSeconds)
    }

    @Test
    fun `CameraX duration is trusted over a longer file duration`() = runTest {
        val id = session()
        segment(id, 0, 300, SegmentFileState.Playable(310_000), videoS = 290)

        recover()

        assertEquals(290_000, repo.getSegments(id).single().validDurationMs)
        assertEquals(290, repo.getSession(id)!!.creditedSeconds)
    }

    @Test
    fun `missing file is treated like a corrupt one`() = runTest {
        val id = session()
        segment(id, 0, 300, SegmentFileState.Playable(300_000))
        segment(id, 300, 600, SegmentFileState.Missing)

        recover()

        assertEquals(300, repo.getSession(id)!!.creditedSeconds)
        assertFalse(repo.getSegments(id).last().finalized)
    }

    @Test
    fun `nothing playable - session still closed with zero credit`() = runTest {
        val id = session()
        segment(id, 0, null, SegmentFileState.Corrupt)

        val result = recover()

        val recovered = repo.getSession(id)!!
        assertEquals(SessionStatus.INTERRUPTED, recovered.status)
        assertEquals(0, recovered.creditedSeconds)
        assertEquals(0, result.recovered.single().validSegments)
    }

    @Test
    fun `session with no segments at all is closed with zero credit`() = runTest {
        val id = session()
        recover()
        assertEquals(SessionStatus.INTERRUPTED, repo.getSession(id)!!.status)
        assertEquals(0, repo.getSession(id)!!.creditedSeconds)
    }

    @Test
    fun `an earlier interruption reason is kept`() = runTest {
        val id = session(reason = InterruptionReason.LOW_STORAGE)
        recover()
        assertEquals(InterruptionReason.LOW_STORAGE, repo.getSession(id)!!.interruptionReason)
    }

    @Test
    fun `end time is the last logged event when that is latest`() = runTest {
        val id = session()
        segment(id, 0, 60, SegmentFileState.Playable(60_000))
        repo.logEvent(SessionEvent(sessionId = id, timestampMillis = startWallClock + 900_000, type = SessionEventType.PAUSED))

        recover()

        assertEquals(startWallClock + 900_000, repo.getSession(id)!!.endTimeMillis)
    }

    @Test
    fun `end time is at least start plus recovered video`() = runTest {
        val id = session()
        segment(id, 0, 300, SegmentFileState.Playable(300_000)) // no events logged

        recover()

        assertEquals(startWallClock + 300_000, repo.getSession(id)!!.endTimeMillis)
    }

    @Test
    fun `an existing end time is not overwritten`() = runTest {
        val id = session(endTime = startWallClock + 42)
        recover()
        assertEquals(startWallClock + 42, repo.getSession(id)!!.endTimeMillis)
    }

    @Test
    fun `session left on the recap screen is auto-saved untouched`() = runTest {
        val id = session(status = SessionStatus.PENDING_REVIEW)
        segment(id, 0, 300, SegmentFileState.Playable(300_000))

        val result = recover()

        assertEquals(SessionStatus.SAVED, repo.getSession(id)!!.status)
        assertNull(repo.getSession(id)!!.interruptionReason)
        assertEquals(listOf(id), result.autoSavedSessionIds)
        assertTrue(files.deleted.isEmpty())
        assertTrue(repo.events.any { it.sessionId == id && it.type == SessionEventType.SAVED })
    }

    @Test
    fun `saved and already interrupted sessions are left alone`() = runTest {
        val saved = session(status = SessionStatus.SAVED)
        val interrupted = session(status = SessionStatus.INTERRUPTED, reason = InterruptionReason.CAMERA_UNAVAILABLE)
        val before = listOf(repo.getSession(saved), repo.getSession(interrupted))

        val result = recover()

        assertEquals(before, listOf(repo.getSession(saved), repo.getSession(interrupted)))
        assertTrue(result.recovered.isEmpty())
        assertTrue(result.autoSavedSessionIds.isEmpty())
        assertTrue(repo.events.isEmpty())
    }

    @Test
    fun `running recovery twice changes nothing the second time`() = runTest {
        val id = session()
        segment(id, 0, 300, SegmentFileState.Playable(300_000))
        recover()
        val afterFirst = repo.getSession(id)

        val second = recover()

        assertEquals(afterFirst, repo.getSession(id))
        assertTrue(second.recovered.isEmpty())
    }
}
