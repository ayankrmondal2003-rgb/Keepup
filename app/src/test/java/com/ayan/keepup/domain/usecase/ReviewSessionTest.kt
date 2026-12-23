package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.testing.FakeAchievementRepository
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.FakeSettingsRepository
import kotlinx.coroutines.flow.first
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
    private val settings = FakeSettingsRepository()
    private val achievements = FakeAchievementRepository()
    private val review = ReviewSession(repo, files, FakeTimeSource(wallClockMs = 5_000), settings, achievements)

    private suspend fun session(status: SessionStatus) =
        repo.createSession(ProductivitySession(subject = "chem", startTimeMillis = 0, status = status, creditedSeconds = 600))

    @Test
    fun `an own title is trimmed and capped, and blank or automatic clears it`() = runTest {
        val utc = java.time.ZoneOffset.UTC
        val id = session(SessionStatus.SAVED) // starts at midnight UTC: "Late Night Chem"
        review.setTitle(id, "  Mock   test #3 ", utc)
        assertEquals("Mock test #3", repo.getSession(id)!!.title)
        review.setTitle(id, "x".repeat(60), utc)
        assertEquals(ReviewSession.MAX_TITLE_LENGTH, repo.getSession(id)!!.title!!.length)
        review.setTitle(id, "Late Night Chem", utc)
        assertNull(repo.getSession(id)!!.title)
        review.setTitle(id, "Mock test", utc)
        review.setTitle(id, "   ", utc)
        assertNull(repo.getSession(id)!!.title)
    }

    @Test
    fun `a note is one tidy line and capped, and blank removes it`() = runTest {
        val id = session(SessionStatus.SAVED)
        review.setNote(id, "  Finished chapter 4\n\nand two   past papers ")
        assertEquals("Finished chapter 4 and two past papers", repo.getSession(id)!!.note)
        review.setNote(id, "y".repeat(200))
        assertEquals(ReviewSession.MAX_NOTE_LENGTH, repo.getSession(id)!!.note!!.length)
        review.setNote(id, " ")
        assertNull(repo.getSession(id)!!.note)
    }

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

    @Test
    fun `a category is stored as the subject and remembered for the next session`() = runTest {
        val id = session(SessionStatus.PENDING_REVIEW)
        review.setCategory(id, "  Deep work ")
        assertEquals("Deep work", repo.getSession(id)!!.subject)
        assertEquals("Deep work", settings.settings.first().lastSubject)

        review.setCategory(id, "   ") // blank: ignored
        assertEquals("Deep work", repo.getSession(id)!!.subject)
    }
}
