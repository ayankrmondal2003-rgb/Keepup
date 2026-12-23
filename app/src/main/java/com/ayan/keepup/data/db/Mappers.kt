package com.ayan.keepup.data.db

import android.util.Log
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionMedia
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.domain.model.PostTemplate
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
    title = title,
    media = SessionMedia(
        thumbnailPath = thumbnailPath,
        timelapseStatus = enumOrNull<TimelapseStatus>(timelapseStatus) ?: TimelapseStatus.NONE,
        timelapsePath = timelapsePath,
        timelapseError = timelapseError,
        timelapseSeconds = timelapseLengthSeconds,
        // The column held the old Recap's style names; those (and unknown ones) fall back to the default template.
        template = enumOrNull<VideoTemplate>(recapStyle) ?: VideoTemplate.DEFAULT,
        // The old polaroid colour column now holds the photo post template ("White" etc. → default).
        postTemplate = enumOrNull<PostTemplate>(recapFrame) ?: PostTemplate.DEFAULT,
        fullVideoDeletedAtMillis = fullVideoDeletedAtMillis,
    ),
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
    thumbnailPath = media.thumbnailPath,
    timelapseStatus = media.timelapseStatus.name,
    timelapsePath = media.timelapsePath,
    timelapseError = media.timelapseError,
    timelapseLengthSeconds = media.timelapseSeconds,
    recapStyle = media.template.name,
    recapFrame = media.postTemplate.name,
    fullVideoDeletedAtMillis = media.fullVideoDeletedAtMillis,
    title = title,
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
