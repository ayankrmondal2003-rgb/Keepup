package com.ayan.keepup.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Room tables. Enums are stored as their `name` strings (readable in App Inspection
 * and safe if we reorder enum entries). Mapping to domain models is in Mappers.kt.
 */

@Entity(
    tableName = "sessions",
    indices = [Index("startTimeMillis"), Index("status")],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long?,
    val status: String,
    val interruptionReason: String?,
    val creditedSeconds: Long,
    /** Added in database version 2; older rows get null. */
    val intention: String?,
    val note: String?,
    // ---- added in database version 3 (Phase 2: thumbnails, time-lapse, storage) ----
    // Written only by SessionDao.updateMedia, never by updateCore. Defaults fill old rows.
    val thumbnailPath: String? = null,
    @ColumnInfo(defaultValue = "NONE") val timelapseStatus: String = "NONE",
    val timelapsePath: String? = null,
    val timelapseError: String? = null,
    @ColumnInfo(defaultValue = "30") val timelapseLengthSeconds: Int = 30,
    @ColumnInfo(defaultValue = "Journal") val recapStyle: String = "Journal",
    @ColumnInfo(defaultValue = "White") val recapFrame: String = "White",
    val fullVideoDeletedAtMillis: Long? = null,
)

/** Deleting a session automatically deletes its segment rows (CASCADE). */
@Entity(
    tableName = "segments",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class SegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val startElapsedMs: Long,
    val endElapsedMs: Long?,
    val filePath: String,
    val finalized: Boolean,
    @ColumnInfo(defaultValue = "0") val validDurationMs: Long,
)

@Entity(
    tableName = "session_events",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class SessionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val timestampMillis: Long,
    val type: String,
    val reason: String?,
)

/** Added in database version 2. `completedAtMillis` is null while the item is not done. */
@Entity(tableName = "todo_items")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAtMillis: Long,
    val completedAtMillis: Long?,
)
