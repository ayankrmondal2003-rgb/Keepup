package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SessionRepository
import javax.inject.Inject

/**
 * What the recap screen does with a finished session: keep it or throw it away.
 * A session that is still recording (ACTIVE) is never touched.
 */
class ReviewSession @Inject constructor(
    private val sessions: SessionRepository,
    private val files: RecordingFiles,
    private val time: TimeSource,
) {
    /**
     * Keeps the session. PENDING_REVIEW becomes SAVED; an INTERRUPTED (recovered)
     * session keeps that status so Home can still show its warning.
     */
    suspend fun save(sessionId: Long) {
        val session = sessions.getSession(sessionId) ?: return
        if (session.status != SessionStatus.PENDING_REVIEW) return // already saved, recovered or still running
        sessions.updateSession(session.copy(status = SessionStatus.SAVED))
        sessions.logEvent(SessionEvent(sessionId = sessionId, timestampMillis = time.currentTimeMillis(), type = SessionEventType.SAVED))
    }

    /**
     * Deletes the session, its segments and events (Room cascades) and its video files.
     * Its time stops counting. Returns false if the session is still recording.
     */
    suspend fun discard(sessionId: Long): Boolean {
        val session = sessions.getSession(sessionId) ?: return true
        if (session.status == SessionStatus.ACTIVE) return false
        files.deleteSessionFiles(sessionId)
        sessions.deleteSession(sessionId)
        return true
    }
}
