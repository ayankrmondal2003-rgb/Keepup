package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.FakeTimeSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewSessionTest {
    private val repo = FakeSessionRepository()
    private val files = FakeRecordingFiles()
    private val review = ReviewSession(repo, files, FakeTimeSource(wallClockMs = 5_000))

    private suspend fun session(status: SessionStatus) =
        repo.createSession(ProductivitySession(subject = "chem", startTimeMillis = 0, status = status, creditedSeconds = 600))

    @Test
    fun `save turns a pending session into a saved one and logs it`() = runTest {
        val id = session(SessionStatus.PENDING_REVIEW)
        review.save(id)
        assertEquals(SessionStatus.SAVED, repo.getSession(id)!!.status)
        assertEquals(listOf(SessionEventType.SAVED), repo.getEvents(id).map { it.type })
    }

    @Test
    fun `save keeps a recovered session marked interrupted`() = runTest {
        val id = session(SessionStatus.INTERRUPTED)
        review.save(id)
        assertEquals(SessionStatus.INTERRUPTED, repo.getSession(id)!!.status)
        assertTrue(repo.getEvents(id).isEmpty())
    }

    @Test
    fun `discard deletes the session and its files`() = runTest {
        val id = session(SessionStatus.PENDING_REVIEW)
        repo.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 0, filePath = "/rec/a.mp4"))
        assertTrue(review.discard(id))
        assertNull(repo.getSession(id))
        assertEquals(listOf(id), files.deletedSessions)
    }

    @Test
    fun `discard refuses a session that is still recording`() = runTest {
        val id = session(SessionStatus.ACTIVE)
        assertFalse(review.discard(id))
        assertEquals(SessionStatus.ACTIVE, repo.getSession(id)!!.status)
        assertTrue(files.deletedSessions.isEmpty())
    }
}
