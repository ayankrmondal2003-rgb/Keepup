package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.domain.repository.SegmentFileStore
import com.ayan.keepup.domain.repository.SessionRepository
import javax.inject.Inject

/**
 * Runs once when the app process starts. Any session still marked [SessionStatus.ACTIVE]
 * at that moment can't really be recording (we just started), so the previous
 * process died mid-session. For each one we:
 *
 * 1. Check every segment file on disk:
 *    - playable → mark finalized and trust the duration found in the file (unless
 *      CameraX already reported a valid duration for it);
 *    - corrupt or missing → mark invalid and delete what's left of the file.
 * 2. Compute the credit from the surviving segments.
 * 3. Mark the session [SessionStatus.INTERRUPTED] with reason PROCESS_DIED (keeping
 *    an earlier reason if one was already recorded), set an estimated end time,
 *    and log a RECOVERED event.
 *
 * No user confirmation is needed: partial credit is granted automatically.
 *
 * Sessions left in [SessionStatus.PENDING_REVIEW] (stopped, but the app died on the
 * summary screen before Save/Discard) are kept and marked SAVED.
 */
class RecoverUnfinishedSessionsUseCase @Inject constructor(
    private val sessions: SessionRepository,
    private val files: SegmentFileStore,
    private val creditCalculator: CreditCalculator,
    private val time: TimeSource,
) {

    data class RecoveredSession(val sessionId: Long, val creditedSeconds: Long, val validSegments: Int)

    data class Result(
        val recovered: List<RecoveredSession>,
        val autoSavedSessionIds: List<Long>,
    )

    suspend operator fun invoke(): Result {
        val recovered = sessions.getSessionsWithStatus(setOf(SessionStatus.ACTIVE)).map { recover(it) }

        val autoSaved = sessions.getSessionsWithStatus(setOf(SessionStatus.PENDING_REVIEW)).map { session ->
            sessions.updateSession(session.copy(status = SessionStatus.SAVED))
            sessions.logEvent(
                SessionEvent(
                    sessionId = session.id,
                    timestampMillis = time.currentTimeMillis(),
                    type = SessionEventType.SAVED,
                    reason = "auto-saved on launch (left on summary screen)",
                ),
            )
            session.id
        }
        return Result(recovered, autoSaved)
    }

    private suspend fun recover(session: ProductivitySession): RecoveredSession {
        val checkedSegments = sessions.getSegments(session.id).map { segment ->
            val checked = checkSegment(segment)
            if (checked != segment) sessions.updateSegment(checked)
            checked
        }

        val creditedSeconds = creditCalculator.creditedSeconds(checkedSegments)
        val reason = session.interruptionReason ?: InterruptionReason.PROCESS_DIED
        sessions.updateSession(
            session.copy(
                status = SessionStatus.INTERRUPTED,
                interruptionReason = reason,
                endTimeMillis = session.endTimeMillis ?: estimateEndTime(session, creditedSeconds),
                creditedSeconds = creditedSeconds,
            ),
        )
        val validCount = checkedSegments.count { it.finalized && it.validDurationMs > 0 }
        sessions.logEvent(
            SessionEvent(
                sessionId = session.id,
                timestampMillis = time.currentTimeMillis(),
                type = SessionEventType.RECOVERED,
                reason = "$reason; $validCount of ${checkedSegments.size} segments playable; credited ${creditedSeconds}s",
            ),
        )
        return RecoveredSession(session.id, creditedSeconds, validCount)
    }

    private fun checkSegment(segment: RecordingSegment): RecordingSegment =
        when (val state = files.inspect(segment.filePath)) {
            is SegmentFileState.Playable -> {
                // Prefer the duration CameraX reported when it finalized the file; it is
                // exact. Otherwise use what the file itself says.
                val duration = if (segment.finalized && segment.validDurationMs > 0) {
                    minOf(segment.validDurationMs, state.durationMs)
                } else {
                    state.durationMs
                }
                segment.copy(
                    finalized = duration > 0,
                    validDurationMs = duration,
                    endElapsedMs = segment.endElapsedMs ?: (segment.startElapsedMs + duration),
                )
            }
            SegmentFileState.Corrupt, SegmentFileState.Missing -> {
                files.delete(segment.filePath)
                segment.copy(finalized = false, validDurationMs = 0)
            }
        }

    /**
     * We don't know exactly when the process died. The best wall-clock hint is the
     * last event we logged for this session (segments are logged as they finish).
     * The session also lasted at least as long as the video we recovered.
     */
    private suspend fun estimateEndTime(session: ProductivitySession, creditedSeconds: Long): Long {
        val lastEvent = sessions.getEvents(session.id).maxOfOrNull { it.timestampMillis } ?: session.startTimeMillis
        return maxOf(lastEvent, session.startTimeMillis + creditedSeconds * 1000)
    }
}
