package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionMedia
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.model.CountedSessionStatuses
import kotlinx.coroutines.flow.Flow

/**
 * Storage for sessions, their segments and their event log.
 * The domain layer only sees this interface; the Room implementation lives in `data`.
 */
interface SessionRepository {
    // ---- sessions ----
    suspend fun createSession(session: ProductivitySession): Long
    suspend fun getSession(id: Long): ProductivitySession?
    fun observeSession(id: Long): Flow<ProductivitySession?>
    /** Saves the session's own fields. Its [ProductivitySession.media] is NOT written; use [updateMedia]. */
    suspend fun updateSession(session: ProductivitySession)

    /** Saves only the session's media (thumbnail, time-lapse, recap look, full-video deletion). */
    suspend fun updateMedia(sessionId: Long, media: SessionMedia)

    /** Deletes the session and (via foreign-key cascade) its segments and events. Files are not touched. */
    suspend fun deleteSession(id: Long)

    suspend fun getSessionsWithStatus(statuses: Set<SessionStatus>): List<ProductivitySession>

    /** Sessions that started in [fromMillis, toMillis), newest first, filtered by status. */
    fun observeSessionsStartedBetween(
        fromMillis: Long,
        toMillis: Long,
        statuses: Set<SessionStatus>,
    ): Flow<List<ProductivitySession>>

    /** Counted sessions (see [CountedSessionStatuses]) whose time-lapse is in one of [statuses]. */
    suspend fun getSessionsWithTimelapseStatus(statuses: Set<TimelapseStatus>): List<ProductivitySession>

    /** Counted sessions that still have their full video but no thumbnail yet. */
    suspend fun getSessionsMissingThumbnail(): List<ProductivitySession>

    /** Counted sessions that ended before [cutoffMillis] and still have their full video. */
    suspend fun getSessionsWithFullVideoEndedBefore(cutoffMillis: Long): List<ProductivitySession>

    /** Distinct subjects, most recently used first (for the subject chips on Set the mood). */
    fun observeRecentSubjects(limit: Int): Flow<List<String>>

    // ---- segments ----
    suspend fun addSegment(segment: RecordingSegment): Long
    suspend fun updateSegment(segment: RecordingSegment)
    suspend fun getSegments(sessionId: Long): List<RecordingSegment>
    fun observeSegments(sessionId: Long): Flow<List<RecordingSegment>>

    // ---- events ----
    suspend fun logEvent(event: SessionEvent)
    suspend fun getEvents(sessionId: Long): List<SessionEvent>
}
