package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.AchievementRepository
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import java.time.ZoneId
import javax.inject.Inject

/**
 * What the Time-lapse studio does with a finished session: keep it, give it a category,
 * or throw it away.
 * A session that is still recording (ACTIVE) is never touched.
 */
class ReviewSession @Inject constructor(
    private val sessions: SessionRepository,
    private val files: RecordingFiles,
    private val time: TimeSource,
    private val settings: SettingsRepository,
    private val achievements: AchievementRepository,
) {
    /**
     * Sets the session's category (stored as its subject) and remembers it as the last
     * used, so the next session starts with it. Blank names are ignored.
     */
    suspend fun setCategory(sessionId: Long, category: String) {
        val name = category.trim().take(MAX_CATEGORY_LENGTH)
        if (name.isEmpty()) return
        val session = sessions.getSession(sessionId) ?: return
        if (session.subject != name) sessions.updateSession(session.copy(subject = name))
        settings.setLastSubject(name)
    }

    /**
     * Sets the session's own title (T3). Blank, or the same as the automatic one, clears it, so the
     * automatic title ("Evening Study") keeps following the category.
     */
    suspend fun setTitle(sessionId: Long, title: String, zone: ZoneId) {
        val session = sessions.getSession(sessionId) ?: return
        val clean = title.trim().replace(WHITESPACE, " ").take(MAX_TITLE_LENGTH)
        val own = clean.takeUnless { it.isEmpty() || it == SessionTitler.automatic(session.startTimeMillis, session.subject, zone) }
        if (session.title != own) sessions.updateSession(session.copy(title = own))
    }

    /** Sets the session's note (T3): one short line shown on templates, posts and the Line sticker. Blank removes it. */
    suspend fun setNote(sessionId: Long, note: String) {
        val session = sessions.getSession(sessionId) ?: return
        val clean = note.trim().replace(WHITESPACE, " ").take(MAX_NOTE_LENGTH).ifEmpty { null }
        if (session.note != clean) sessions.updateSession(session.copy(note = clean))
    }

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
        achievements.removeFor(sessionId) // what it earned goes with it (T6)
        return true
    }

    companion object {
        /** Long enough for "Organic chemistry", short enough for a chip and a template. */
        const val MAX_CATEGORY_LENGTH = 24

        /** "Late Night Organic Chemistry Revision" fits; templates shrink long ones to their width. */
        const val MAX_TITLE_LENGTH = 40

        /** Up to three short lines on a video template. */
        const val MAX_NOTE_LENGTH = 80

        private val WHITESPACE = Regex("\\s+")
    }
}
