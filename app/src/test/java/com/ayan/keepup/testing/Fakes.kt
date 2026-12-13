package com.ayan.keepup.testing

import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.domain.repository.SegmentFileStore
import com.ayan.keepup.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/*
 * Simple in-memory stand-ins for the real (Room / file system / clock) implementations,
 * so domain logic can be tested on the plain JVM in milliseconds.
 */

class FakeTimeSource(var elapsedMs: Long = 0, var wallClockMs: Long = 0) : TimeSource {
    override fun elapsedRealtimeMs() = elapsedMs
    override fun currentTimeMillis() = wallClockMs
}

/** Files are described by a map from path to state; anything not in the map is Missing. */
class FakeSegmentFileStore(files: Map<String, SegmentFileState> = emptyMap()) : SegmentFileStore {
    val files = files.toMutableMap()
    val deleted = mutableListOf<String>()

    override fun inspect(filePath: String): SegmentFileState = files[filePath] ?: SegmentFileState.Missing

    override fun delete(filePath: String): Boolean {
        deleted += filePath
        files.remove(filePath)
        return true
    }
}

class FakeSessionRepository : SessionRepository {
    private val sessions = MutableStateFlow<Map<Long, ProductivitySession>>(emptyMap())
    private val segments = MutableStateFlow<Map<Long, RecordingSegment>>(emptyMap())
    val events = mutableListOf<SessionEvent>()
    private var nextId = 1L

    override suspend fun createSession(session: ProductivitySession): Long {
        val id = nextId++
        sessions.value += id to session.copy(id = id)
        return id
    }

    override suspend fun getSession(id: Long) = sessions.value[id]
    override fun observeSession(id: Long): Flow<ProductivitySession?> = sessions.map { it[id] }
    override suspend fun updateSession(session: ProductivitySession) {
        sessions.value += session.id to session
    }

    override suspend fun deleteSession(id: Long) {
        sessions.value -= id
        segments.value = segments.value.filterValues { it.sessionId != id }
        events.removeAll { it.sessionId == id }
    }

    override suspend fun getSessionsWithStatus(statuses: Set<SessionStatus>) =
        sessions.value.values.filter { it.status in statuses }.sortedBy { it.startTimeMillis }

    override fun observeSessionsStartedBetween(fromMillis: Long, toMillis: Long, statuses: Set<SessionStatus>) =
        sessions.map { all ->
            all.values.filter { it.startTimeMillis in fromMillis until toMillis && it.status in statuses }
                .sortedByDescending { it.startTimeMillis }
        }

    override fun observeRecentSubjects(limit: Int) = sessions.map { all ->
        all.values.sortedByDescending { it.startTimeMillis }.map { it.subject }.distinct().take(limit)
    }

    override suspend fun addSegment(segment: RecordingSegment): Long {
        val id = nextId++
        segments.value += id to segment.copy(id = id)
        return id
    }

    override suspend fun updateSegment(segment: RecordingSegment) {
        segments.value += segment.id to segment
    }

    override suspend fun getSegments(sessionId: Long) =
        segments.value.values.filter { it.sessionId == sessionId }.sortedWith(compareBy({ it.startElapsedMs }, { it.id }))

    override fun observeSegments(sessionId: Long) =
        segments.map { all -> all.values.filter { it.sessionId == sessionId }.sortedBy { it.startElapsedMs } }

    override suspend fun logEvent(event: SessionEvent) {
        events += event.copy(id = nextId++)
    }

    override suspend fun getEvents(sessionId: Long) = events.filter { it.sessionId == sessionId }
}
