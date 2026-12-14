package com.ayan.keepup.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ayan.keepup.data.repository.RoomSessionRepository
import com.ayan.keepup.data.repository.RoomTodoRepository
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionMedia
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.testing.FakeTimeSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Runs the real Room code (SQL, foreign keys, mappers) against an in-memory SQLite
 * database. Robolectric provides the Android pieces Room needs on the JVM.
 */
@RunWith(RobolectricTestRunner::class)
class FocusDatabaseTest {

    private lateinit var db: FocusDatabase
    private lateinit var sessions: RoomSessionRepository
    private lateinit var todos: RoomTodoRepository
    private val time = FakeTimeSource(wallClockMs = 1_000)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FocusDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        sessions = RoomSessionRepository(db.sessionDao(), db.segmentDao(), db.sessionEventDao())
        todos = RoomTodoRepository(db.todoDao(), time)
    }

    @After
    fun tearDown() = db.close()

    private fun session(start: Long, status: SessionStatus = SessionStatus.SAVED) =
        ProductivitySession(subject = "chem", startTimeMillis = start, status = status)

    // ---- sessions ----

    @Test
    fun `session round-trips with every field`() = runTest {
        val original = ProductivitySession(
            subject = "dsa", startTimeMillis = 100, endTimeMillis = 7_300_100,
            status = SessionStatus.INTERRUPTED, interruptionReason = InterruptionReason.LOW_STORAGE,
            creditedSeconds = 7_200, intention = "20 problems", note = "tough one",
        )
        val id = sessions.createSession(original)
        assertEquals(original.copy(id = id), sessions.getSession(id))
    }

    @Test
    fun `update and observe a session`() = runTest {
        val id = sessions.createSession(session(0, SessionStatus.ACTIVE))
        sessions.updateSession(sessions.getSession(id)!!.copy(status = SessionStatus.PENDING_REVIEW, creditedSeconds = 60))
        val observed = sessions.observeSession(id).first()!!
        assertEquals(SessionStatus.PENDING_REVIEW, observed.status)
        assertEquals(60, observed.creditedSeconds)
    }

    @Test
    fun `filter sessions by status`() = runTest {
        sessions.createSession(session(1, SessionStatus.ACTIVE))
        sessions.createSession(session(2, SessionStatus.SAVED))
        sessions.createSession(session(3, SessionStatus.PENDING_REVIEW))

        val found = sessions.getSessionsWithStatus(setOf(SessionStatus.ACTIVE, SessionStatus.PENDING_REVIEW))
        assertEquals(listOf(1L, 3L), found.map { it.startTimeMillis })
    }

    @Test
    fun `sessions started in a time range, newest first, by status`() = runTest {
        sessions.createSession(session(99))                           // before the range
        sessions.createSession(session(100))                          // first moment: included
        sessions.createSession(session(150, SessionStatus.ACTIVE))    // wrong status
        sessions.createSession(session(180, SessionStatus.INTERRUPTED))
        sessions.createSession(session(200))                          // end is exclusive

        val today = sessions.observeSessionsStartedBetween(
            100, 200, setOf(SessionStatus.SAVED, SessionStatus.INTERRUPTED),
        ).first()
        assertEquals(listOf(180L, 100L), today.map { it.startTimeMillis })
    }

    @Test
    fun `recent subjects are distinct, newest first, limited`() = runTest {
        listOf("chem" to 1L, "dsa" to 2L, "chem" to 3L, "reading" to 4L).forEach { (subject, start) ->
            sessions.createSession(ProductivitySession(subject = subject, startTimeMillis = start))
        }
        assertEquals(listOf("reading", "chem"), sessions.observeRecentSubjects(limit = 2).first())
        assertEquals(listOf("reading", "chem", "dsa"), sessions.observeRecentSubjects(limit = 10).first())
    }

    @Test
    fun `an unknown status string falls back to interrupted instead of crashing`() = runTest {
        val id = db.sessionDao().insert(
            SessionEntity(subject = "x", startTimeMillis = 0, endTimeMillis = null, status = "FROM_THE_FUTURE",
                interruptionReason = "ALSO_UNKNOWN", creditedSeconds = 0, intention = null, note = null),
        )
        val loaded = sessions.getSession(id)!!
        assertEquals(SessionStatus.INTERRUPTED, loaded.status)
        assertNull(loaded.interruptionReason)
    }

    // ---- segments and events ----

    @Test
    fun `segments come back in recording order`() = runTest {
        val id = sessions.createSession(session(0))
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 600, filePath = "c"))
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 0, filePath = "a"))
        sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 300, filePath = "b"))

        assertEquals(listOf("a", "b", "c"), sessions.getSegments(id).map { it.filePath })
        assertEquals(listOf("a", "b", "c"), sessions.observeSegments(id).first().map { it.filePath })
    }

    @Test
    fun `segment update is saved`() = runTest {
        val id = sessions.createSession(session(0))
        val segId = sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 0, filePath = "a"))
        sessions.updateSegment(
            RecordingSegment(id = segId, sessionId = id, startElapsedMs = 0, endElapsedMs = 300_000,
                filePath = "a", finalized = true, validDurationMs = 299_500),
        )
        val saved = sessions.getSegments(id).single()
        assertTrue(saved.finalized)
        assertEquals(299_500, saved.validDurationMs)
    }

    @Test
    fun `events are logged in time order`() = runTest {
        val id = sessions.createSession(session(0))
        sessions.logEvent(SessionEvent(sessionId = id, timestampMillis = 20, type = SessionEventType.PAUSED))
        sessions.logEvent(SessionEvent(sessionId = id, timestampMillis = 10, type = SessionEventType.SESSION_STARTED, reason = "rear camera"))

        val events = sessions.getEvents(id)
        assertEquals(listOf(SessionEventType.SESSION_STARTED, SessionEventType.PAUSED), events.map { it.type })
        assertEquals("rear camera", events.first().reason)
    }

    @Test
    fun `deleting a session also deletes its segments and events`() = runTest {
        val keep = sessions.createSession(session(0))
        val gone = sessions.createSession(session(1))
        for (id in listOf(keep, gone)) {
            sessions.addSegment(RecordingSegment(sessionId = id, startElapsedMs = 0, filePath = "f$id"))
            sessions.logEvent(SessionEvent(sessionId = id, timestampMillis = 0, type = SessionEventType.SESSION_STARTED))
        }

        sessions.deleteSession(gone)

        assertNull(sessions.getSession(gone))
        assertTrue(sessions.getSegments(gone).isEmpty())
        assertTrue(sessions.getEvents(gone).isEmpty())
        assertEquals(1, sessions.getSegments(keep).size)
        assertEquals(1, sessions.getEvents(keep).size)
    }

    // ---- to-dos ----

    @Test
    fun `to-dos are added trimmed, oldest first, and blank text is ignored`() = runTest {
        time.wallClockMs = 10
        todos.addTodo("  ch. 7 notes ")
        time.wallClockMs = 20
        todos.addTodo("20 problems")
        val blank = todos.addTodo("   ")

        assertNull(blank)
        val list = todos.observeTodos().first()
        assertEquals(listOf("ch. 7 notes", "20 problems"), list.map { it.text })
        assertEquals(listOf(10L, 20L), list.map { it.createdAtMillis })
        assertTrue(list.none { it.isDone })
    }

    @Test
    fun `ticking records when, unticking clears it`() = runTest {
        val id = todos.addTodo("revise formulas")!!

        time.wallClockMs = 5_000
        todos.setDone(id, true)
        assertEquals(5_000L, todos.observeTodos().first().single().completedAtMillis)

        todos.setDone(id, false)
        val item = todos.observeTodos().first().single()
        assertNull(item.completedAtMillis)
        assertTrue(!item.isDone)
    }

    @Test
    fun `deleting a to-do removes only that one`() = runTest {
        val a = todos.addTodo("a")!!
        todos.addTodo("b")
        todos.deleteTodo(a)
        assertEquals(listOf("b"), todos.observeTodos().first().map { it.text })
    }

    // ---- media (Phase 2) ----

    @Test
    fun `media round-trips and new sessions start without any`() = runTest {
        val id = sessions.createSession(session(start = 100))
        assertEquals(SessionMedia(), sessions.getSession(id)!!.media)

        val media = SessionMedia(
            thumbnailPath = "/thumbs/1.jpg", timelapseStatus = TimelapseStatus.DONE, timelapsePath = "/tl/1.mp4",
            timelapseSeconds = 18, template = VideoTemplate.Flip, postTemplate = PostTemplate.Stamp,
            fullVideoDeletedAtMillis = 9_000,
        )
        sessions.updateMedia(id, media)
        assertEquals(media, sessions.getSession(id)!!.media)
    }

    @Test
    fun `updating the session and updating its media never undo each other`() = runTest {
        val id = sessions.createSession(session(start = 100, status = SessionStatus.PENDING_REVIEW))
        val loadedBeforeExport = sessions.getSession(id)!! // e.g. the recap read it earlier

        // The time-lapse finishes in the meantime...
        sessions.updateMedia(id, SessionMedia(timelapseStatus = TimelapseStatus.DONE, timelapsePath = "/tl.mp4"))
        // ...then the recap saves the copy it loaded before.
        sessions.updateSession(loadedBeforeExport.copy(status = SessionStatus.SAVED))

        val after = sessions.getSession(id)!!
        assertEquals(SessionStatus.SAVED, after.status)
        assertEquals(TimelapseStatus.DONE, after.media.timelapseStatus)
        assertEquals("/tl.mp4", after.media.timelapsePath)

        // And a media write with an old session copy doesn't undo the status.
        sessions.updateMedia(id, after.media.copy(thumbnailPath = "/t.jpg"))
        assertEquals(SessionStatus.SAVED, sessions.getSession(id)!!.status)
    }

    @Test
    fun `finds sessions by time-lapse status, missing thumbnails and old full videos`() = runTest {
        val making = sessions.createSession(session(start = 100).copy(endTimeMillis = 1_000))
        sessions.updateMedia(making, SessionMedia(timelapseStatus = TimelapseStatus.MAKING))
        val done = sessions.createSession(session(start = 200).copy(endTimeMillis = 5_000))
        sessions.updateMedia(done, SessionMedia(thumbnailPath = "/t.jpg", timelapseStatus = TimelapseStatus.DONE))
        val cleaned = sessions.createSession(session(start = 300).copy(endTimeMillis = 1_000))
        sessions.updateMedia(cleaned, SessionMedia(fullVideoDeletedAtMillis = 2_000))
        sessions.createSession(session(start = 400, status = SessionStatus.ACTIVE)) // still recording: never listed

        assertEquals(listOf(making), sessions.getSessionsWithTimelapseStatus(setOf(TimelapseStatus.MAKING)).map { it.id })
        // "cleaned" has no thumbnail but no full video either, so there is nothing to take one from.
        assertEquals(listOf(making), sessions.getSessionsMissingThumbnail().map { it.id })
        assertEquals(listOf(making), sessions.getSessionsWithFullVideoEndedBefore(cutoffMillis = 2_000).map { it.id })
        assertEquals(listOf(making, done), sessions.getSessionsWithFullVideoEndedBefore(cutoffMillis = 6_000).map { it.id })
    }

    @Test
    fun `old recap styles and frame colours read as the default templates`() = runTest {
        val id = sessions.createSession(session(start = 100))
        db.openHelper.writableDatabase.execSQL("UPDATE sessions SET recapStyle = 'Journal', recapFrame = 'Lilac' WHERE id = $id")
        assertEquals(VideoTemplate.Halo, sessions.getSession(id)!!.media.template)
        assertEquals(PostTemplate.Ledger, sessions.getSession(id)!!.media.postTemplate)
    }
}
