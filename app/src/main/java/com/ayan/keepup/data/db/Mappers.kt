package com.ayan.keepup.data.db

import android.util.Log
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.TodoItem

/* Conversions between Room rows and domain models. */

private const val TAG = "FocusDb"

fun SessionEntity.toDomain() = ProductivitySession(
    id = id,
    subject = subject,
    startTimeMillis = startTimeMillis,
    endTimeMillis = endTimeMillis,
    // An unknown status (e.g. after a downgrade) is treated as interrupted rather than crashing.
    status = enumOrNull<SessionStatus>(status) ?: SessionStatus.INTERRUPTED,
    interruptionReason = interruptionReason?.let { enumOrNull<InterruptionReason>(it) },
    creditedSeconds = creditedSeconds,
    intention = intention,
    note = note,
)

fun ProductivitySession.toEntity() = SessionEntity(
    id = id,
    subject = subject,
    startTimeMillis = startTimeMillis,
    endTimeMillis = endTimeMillis,
    status = status.name,
    interruptionReason = interruptionReason?.name,
    creditedSeconds = creditedSeconds,
    intention = intention,
    note = note,
)

fun SegmentEntity.toDomain() = RecordingSegment(
    id = id,
    sessionId = sessionId,
    startElapsedMs = startElapsedMs,
    endElapsedMs = endElapsedMs,
    filePath = filePath,
    finalized = finalized,
    validDurationMs = validDurationMs,
)

fun RecordingSegment.toEntity() = SegmentEntity(
    id = id,
    sessionId = sessionId,
    startElapsedMs = startElapsedMs,
    endElapsedMs = endElapsedMs,
    filePath = filePath,
    finalized = finalized,
    validDurationMs = validDurationMs,
)

fun SessionEventEntity.toDomain() = SessionEvent(
    id = id,
    sessionId = sessionId,
    timestampMillis = timestampMillis,
    type = enumOrNull<SessionEventType>(type) ?: SessionEventType.ERROR,
    reason = reason,
)

fun SessionEvent.toEntity() = SessionEventEntity(
    id = id,
    sessionId = sessionId,
    timestampMillis = timestampMillis,
    type = type.name,
    reason = reason,
)

fun TodoEntity.toDomain() = TodoItem(
    id = id,
    text = text,
    createdAtMillis = createdAtMillis,
    completedAtMillis = completedAtMillis,
)

private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
    enumValues<T>().firstOrNull { it.name == name }
        ?: null.also { Log.w(TAG, "Unknown ${T::class.simpleName} value '$name'") }
