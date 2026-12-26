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
    /** Added in database version 4 (Phase 4 T1): the user's own title; null = automatic ("Evening Study"). */
    val title: String? = null,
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

// ---- added in database version 4 (Phase 4 Tier 1) ----------------------------------------------

/** A named goal ("JEE prep"): Day N counts calendar days from [startEpochDay] (day 1). */
@Entity(tableName = "journeys")
data class JourneyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startEpochDay: Long,
    /** Optional exam / deadline for "32 days to go". */
    val examEpochDay: Long?,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
)

/** Hours to reach per week / month / year, overall ([category] null) or for one category. */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val period: String,
    val category: String?,
    val targetMinutes: Int,
)

/**
 * A badge, milestone or record already celebrated, so each is shown only once. [key] names it
 * ("hours_100", "record_longest_session"); a record can be beaten again, so it keeps the latest [value].
 */
@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val key: String,
    val earnedAtMillis: Long,
    val sessionId: Long?,
    val value: Long,
)

/** The day a month's streak freeze was used on ([month] = "2026-12"; one per month). */
@Entity(tableName = "streak_freezes")
data class StreakFreezeEntity(
    @PrimaryKey val month: String,
    val epochDay: Long,
)

/**
 * Part C step 14: a session this phone has put into an account's day documents in Firestore, with
 * the [category] sent; or tried to, when [refused] names why it can't be synced. [sessionKey] is
 * the session's start time (epoch ms, as text), [day] its day document (yyyymmdd). Kept per
 * account ([uid]): another account signing in on this phone gets the sessions too.
 */
@Entity(tableName = "synced_sessions", primaryKeys = ["uid", "sessionKey"])
data class SyncedSessionEntity(
    val uid: String,
    val sessionKey: String,
    val day: Int,
    val category: String,
    val creditedSeconds: Long,
    val refused: String?,
)

// ---- Tier 2 S2: the feed (Room v6) ----

/**
 * The studio's "Shared with followers" for a session, where the user changed it (otherwise sessions
 * that ended after sharing was turned on are shared). Goes with the session.
 */
@Entity(
    tableName = "feed_choices",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class FeedChoiceEntity(
    @PrimaryKey val sessionId: Long,
    val shared: Boolean,
)

/**
 * A card this phone put on an account's feed: the session, its card ID and what it showed. Kept
 * after the session is discarded (no foreign key), so the card can be taken off the feed.
 */
@Entity(tableName = "feed_uploads", primaryKeys = ["uid", "sessionId"])
data class FeedUploadEntity(
    val uid: String,
    val sessionId: Long,
    val cardId: String,
    val contentKey: String,
)

/** A followed person's feed header as last read by [viewerUid]: their name and the revision. */
@Entity(tableName = "friend_feeds", primaryKeys = ["viewerUid", "ownerUid"])
data class FriendFeedEntity(
    val viewerUid: String,
    val ownerUid: String,
    val name: String,
    val rev: Long,
)

/**
 * Kudos on a followed person's card as [viewerUid] last saw them (Tier 2 S3): how many people gave
 * kudos and whether the viewer is one of them. Kept apart from [FriendCardEntity], which is replaced
 * whenever the card changes.
 */
@Entity(tableName = "friend_kudos", primaryKeys = ["viewerUid", "ownerUid", "cardId"])
data class FriendKudosEntity(
    val viewerUid: String,
    val ownerUid: String,
    val cardId: String,
    val count: Int,
    val given: Boolean,
)

/** A followed person's card, kept for [viewerUid]; [blocks] = 12 whole percents, comma separated. */
@Entity(tableName = "friend_cards", primaryKeys = ["viewerUid", "ownerUid", "cardId"])
data class FriendCardEntity(
    val viewerUid: String,
    val ownerUid: String,
    val cardId: String,
    val rev: Long,
    val day: Int,
    val part: String,
    val title: String,
    val category: String,
    val focusSeconds: Long,
    val pauses: Int,
    val breakMinutes: Int,
    val blocks: String,
)
