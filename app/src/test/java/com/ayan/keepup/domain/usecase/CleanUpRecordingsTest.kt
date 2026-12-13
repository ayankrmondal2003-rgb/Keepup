package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionMedia
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.FakeSegmentFileStore
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.FakeSettingsRepository
import com.ayan.keepup.testing.FakeTimeSource
import com.ayan.keepup.testing.SilentLogger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanUpRecordingsTest {
    private val day = 24 * 60 * 60 * 1_000L
    private val now = 100 * day

    private val sessions = FakeSessionRepository()
    private val settings = FakeSettingsRepository(UserSettings(keepFullRecordings = KeepFullRecordings.THREE_DAYS))
    private val files = FakeRecordingFiles()
    private val videos = FakeSegmentFileStore()
    private val time = FakeTimeSource(wallClockMs = now)
    private val cleanUp = CleanUpRecordings(sessions, settings, files, videos, time, SilentLogger)

    /** A saved session that ended [daysAgo] days ago, [bytes] of full video, with or without a working time-lapse. */
    private suspend fun session(daysAgo: Double, timelapse: TimelapseStatus = TimelapseStatus.DONE, playable: Boolean = true, bytes: Long = 100): Long {
        val end = now - (daysAgo * day).toLong()
        val id = sessions.createSession(
            ProductivitySession(subject = "chem", startTimeMillis = end - 3_600_000, endTimeMillis = end, status = SessionStatus.SAVED),
        )
        val path = "/timelapses/session_$id.mp4"
        sessions.updateMedia(id, SessionMedia(timelapseStatus = timelapse, timelapsePath = path.takeIf { timelapse == TimelapseStatus.DONE }))
        if (playable) videos.files[path] = SegmentFileState.Playable(30_000)
        files.fullRecordingBytes[id] = bytes
        return id
    }

    @Test
    fun `only full videos older than the setting go, and their time-lapse, photo and time stay`() = runTest {
        val old = session(daysAgo = 4.0, bytes = 300)
        val recent = session(daysAgo = 2.0)

        assertEquals(CleanupResult(videosRemoved = 1, bytesFreed = 300), cleanUp())

        assertEquals(listOf(old), files.deletedFullRecordings)
        val kept = sessions.getSession(old)!!
        assertEquals(now, kept.media.fullVideoDeletedAtMillis)
        assertEquals(TimelapseStatus.DONE, kept.media.timelapseStatus)
        assertNotNull(kept.media.timelapsePath)
        assertTrue(files.deletedSessions.isEmpty()) // never the whole session
        assertNull(sessions.getSession(recent)!!.media.fullVideoDeletedAtMillis)
    }

    @Test
    fun `a full video stays until its time-lapse is done and plays`() = runTest {
        session(daysAgo = 10.0, timelapse = TimelapseStatus.NONE)
        session(daysAgo = 10.0, timelapse = TimelapseStatus.MAKING)
        session(daysAgo = 10.0, timelapse = TimelapseStatus.FAILED)
        session(daysAgo = 10.0, playable = false) // DONE, but the file is missing or broken

        assertEquals(CleanupResult.NOTHING, cleanUp())
        assertTrue(files.deletedFullRecordings.isEmpty())
        assertEquals(4, cleanUp.waitingForTimelapse())
    }

    @Test
    fun `forever keeps everything`() = runTest {
        session(daysAgo = 365.0)
        settings.setKeepFullRecordings(KeepFullRecordings.FOREVER)

        assertEquals(CleanupResult.NOTHING, cleanUp())
        assertEquals(0, cleanUp.waitingForTimelapse())
    }

    @Test
    fun `a shorter setting removes more, and a second run finds nothing left`() = runTest {
        session(daysAgo = 1.5)
        session(daysAgo = 0.5)
        settings.setKeepFullRecordings(KeepFullRecordings.ONE_DAY)

        assertEquals(1, cleanUp().videosRemoved)
        assertEquals(CleanupResult.NOTHING, cleanUp())
    }
}
