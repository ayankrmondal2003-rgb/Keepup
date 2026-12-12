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
    val note: String?,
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
