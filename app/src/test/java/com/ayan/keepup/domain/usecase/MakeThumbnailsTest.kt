package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.ThumbnailExtractor
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.FakeSessionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MakeThumbnailsTest {

    /** Pretends to grab frames; files listed in [broken] have no readable frame. */
    private class FakeExtractor : ThumbnailExtractor {
        val broken = mutableSetOf<String>()
        val calls = mutableListOf<Triple<String, Long, String>>()
        var beforeReturning: () -> Unit = {}
        override fun extract(videoPath: String, timeMs: Long, outPath: String): Boolean {
            calls += Triple(videoPath, timeMs, outPath)
            beforeReturning()
            return videoPath !in broken
        }
    }

    private val sessions = FakeSessionRepository()
    private val files = FakeRecordingFiles()
    private val extractor = FakeExtractor()
    private val make = MakeThumbnails(sessions, files, extractor)

    private fun segment(sessionId: Long, path: String, durationMs: Long, finalized: Boolean = true) =
        RecordingSegment(sessionId = sessionId, startElapsedMs = 0, endElapsedMs = durationMs, filePath = path, finalized = finalized, validDurationMs = durationMs)

    private suspend fun session(status: SessionStatus = SessionStatus.SAVED) =
        sessions.createSession(ProductivitySession(subject = "chem", startTimeMillis = 1, endTimeMillis = 2, status = status))

    @Test
    fun `the frame comes from the middle of the longest saved segment`() {
        val frame = pickThumbnailFrame(
            listOf(
                segment(1, "/a.mp4", 300_000),
                segment(1, "/b.mp4", 400_000, finalized = false), // never finished: skipped
                segment(1, "/c.mp4", 65_000),
            ),
        )
        assertEquals(ThumbnailFrame("/a.mp4", 150_000), frame)
        assertNull(pickThumbnailFrame(emptyList()))
        assertNull(pickThumbnailFrame(listOf(segment(1, "/empty.mp4", 0))))
    }

    @Test
    fun `finished sessions get a thumbnail once, active ones never`() = runTest {
        val saved = session()
        sessions.addSegment(segment(saved, "/s1.mp4", 60_000))
        val active = session(SessionStatus.ACTIVE)
        sessions.addSegment(segment(active, "/s2.mp4", 60_000))

        assertEquals(1, make())
        assertEquals("/thumbs/session_$saved.jpg", sessions.getSession(saved)!!.media.thumbnailPath)
        assertEquals(Triple("/s1.mp4", 30_000L, "/thumbs/session_$saved.jpg"), extractor.calls.single())
        assertNull(sessions.getSession(active)!!.media.thumbnailPath)

        // Already done: nothing to do the second time.
        assertEquals(0, make())
        assertEquals(1, extractor.calls.size)
    }

    @Test
    fun `no readable video means no thumbnail, and it is tried again later`() = runTest {
        val id = session()
        sessions.addSegment(segment(id, "/broken.mp4", 60_000))
        extractor.broken += "/broken.mp4"

        assertEquals(0, make())
        assertNull(sessions.getSession(id)!!.media.thumbnailPath)

        val noVideo = session()
        assertEquals(0, make())
        assertEquals(listOf("/broken.mp4", "/broken.mp4"), extractor.calls.map { it.first }) // never for noVideo
        assertNull(sessions.getSession(noVideo)!!.media.thumbnailPath)
    }

    @Test
    fun `a session discarded while its thumbnail was made leaves no file behind`() = runTest {
        val id = session()
        sessions.addSegment(segment(id, "/s.mp4", 60_000))
        extractor.beforeReturning = { kotlinx.coroutines.runBlocking { sessions.deleteSession(id) } }

        assertEquals(0, make())
        assertEquals(listOf(id), files.deletedSessions)
    }
}
