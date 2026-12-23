package com.ayan.keepup.data.repository

import com.ayan.keepup.data.db.SegmentDao
import com.ayan.keepup.data.db.SessionDao
import com.ayan.keepup.data.db.SessionEventDao
import com.ayan.keepup.data.db.toDomain
import com.ayan.keepup.data.db.toEntity
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.SessionMedia
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** [SessionRepository] backed by Room. */
class RoomSessionRepository @Inject constructor(
    private val sessionDao: SessionDao,
    private val segmentDao: SegmentDao,
    private val eventDao: SessionEventDao,
) : SessionRepository {

    override suspend fun createSession(session: ProductivitySession): Long =
        sessionDao.insert(session.copy(id = 0).toEntity())

    override suspend fun getSession(id: Long): ProductivitySession? = sessionDao.get(id)?.toDomain()

    override fun observeSession(id: Long): Flow<ProductivitySession?> =
        sessionDao.observe(id).map { it?.toDomain() }

    override suspend fun updateSession(session: ProductivitySession) = with(session) {
        sessionDao.updateCore(
            id, subject, startTimeMillis, endTimeMillis, status.name, interruptionReason?.name,
            creditedSeconds, intention, note, title,
        )
    }

    override suspend fun updateMedia(sessionId: Long, media: SessionMedia) = with(media) {
        sessionDao.updateMedia(
            sessionId, thumbnailPath, timelapseStatus.name, timelapsePath, timelapseError,
            timelapseSeconds, template.name, postTemplate.name, fullVideoDeletedAtMillis,
        )
    }

    override suspend fun getSessionsWithTimelapseStatus(statuses: Set<TimelapseStatus>): List<ProductivitySession> =
        sessionDao.getWithTimelapseStatus(counted, statuses.map { it.name }).map { it.toDomain() }

    override suspend fun getSessionsMissingThumbnail(): List<ProductivitySession> =
        sessionDao.getMissingThumbnail(counted).map { it.toDomain() }

    override suspend fun getSessionsWithFullVideoEndedBefore(cutoffMillis: Long): List<ProductivitySession> =
        sessionDao.getWithFullVideoEndedBefore(counted, cutoffMillis).map { it.toDomain() }

    private val counted = CountedSessionStatuses.map { it.name }

    override suspend fun deleteSession(id: Long) = sessionDao.delete(id)

    override suspend fun getSessionsWithStatus(statuses: Set<SessionStatus>): List<ProductivitySession> =
        sessionDao.getWithStatus(statuses.map { it.name }).map { it.toDomain() }

    override fun observeSessionsStartedBetween(
        fromMillis: Long,
        toMillis: Long,
        statuses: Set<SessionStatus>,
    ): Flow<List<ProductivitySession>> =
        sessionDao.observeStartedBetween(fromMillis, toMillis, statuses.map { it.name })
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeRecentSubjects(limit: Int): Flow<List<String>> = sessionDao.observeRecentSubjects(limit)

    override suspend fun addSegment(segment: RecordingSegment): Long =
        segmentDao.insert(segment.copy(id = 0).toEntity())

    override suspend fun updateSegment(segment: RecordingSegment) = segmentDao.update(segment.toEntity())

    override suspend fun getSegments(sessionId: Long): List<RecordingSegment> =
        segmentDao.forSession(sessionId).map { it.toDomain() }

    override fun observeSegments(sessionId: Long): Flow<List<RecordingSegment>> =
        segmentDao.observeForSession(sessionId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun logEvent(event: SessionEvent) {
        eventDao.insert(event.copy(id = 0).toEntity())
    }

    override suspend fun getEvents(sessionId: Long): List<SessionEvent> =
        eventDao.forSession(sessionId).map { it.toDomain() }
}
