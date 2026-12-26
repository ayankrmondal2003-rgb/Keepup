package com.ayan.keepup.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Upsert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/*
 * DAOs: `suspend` functions run once on a background thread; functions returning
 * Flow re-emit automatically whenever the tables they read change.
 */

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: SessionEntity): Long

    /**
     * Updates the session itself (status, times, credit, texts) but not its media
     * columns, so it can't undo a time-lapse or thumbnail written in the meantime.
     */
    @Query(
        """
        UPDATE sessions SET subject = :subject, startTimeMillis = :startTimeMillis,
            endTimeMillis = :endTimeMillis, status = :status, interruptionReason = :interruptionReason,
            creditedSeconds = :creditedSeconds, intention = :intention, note = :note, title = :title
        WHERE id = :id
        """,
    )
    suspend fun updateCore(
        id: Long, subject: String, startTimeMillis: Long, endTimeMillis: Long?, status: String,
        interruptionReason: String?, creditedSeconds: Long, intention: String?, note: String?, title: String?,
    )

    /**
     * Updates only the media columns (thumbnail, time-lapse, template, full-video deletion).
     * `recapStyle` now holds the video template's name, `recapFrame` (once the polaroid
     * colour) the photo post template's.
     */
    @Query(
        """
        UPDATE sessions SET thumbnailPath = :thumbnailPath, timelapseStatus = :timelapseStatus,
            timelapsePath = :timelapsePath, timelapseError = :timelapseError,
            timelapseLengthSeconds = :timelapseLengthSeconds, recapStyle = :recapStyle,
            recapFrame = :recapFrame, fullVideoDeletedAtMillis = :fullVideoDeletedAtMillis
        WHERE id = :id
        """,
    )
    suspend fun updateMedia(
        id: Long, thumbnailPath: String?, timelapseStatus: String, timelapsePath: String?,
        timelapseError: String?, timelapseLengthSeconds: Int, recapStyle: String, recapFrame: String,
        fullVideoDeletedAtMillis: Long?,
    )

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun get(id: Long): SessionEntity?

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observe(id: Long): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE status IN (:statuses) ORDER BY startTimeMillis")
    suspend fun getWithStatus(statuses: List<String>): List<SessionEntity>

    @Query(
        """
        SELECT * FROM sessions
        WHERE startTimeMillis >= :fromMillis AND startTimeMillis < :toMillis
          AND status IN (:statuses)
        ORDER BY startTimeMillis DESC
        """,
    )
    fun observeStartedBetween(fromMillis: Long, toMillis: Long, statuses: List<String>): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE status IN (:statuses) AND timelapseStatus IN (:timelapseStatuses) ORDER BY startTimeMillis")
    suspend fun getWithTimelapseStatus(statuses: List<String>, timelapseStatuses: List<String>): List<SessionEntity>

    /** Sessions that still have their full video but no thumbnail yet. */
    @Query(
        """
        SELECT * FROM sessions
        WHERE status IN (:statuses) AND thumbnailPath IS NULL AND fullVideoDeletedAtMillis IS NULL
        ORDER BY startTimeMillis
        """,
    )
    suspend fun getMissingThumbnail(statuses: List<String>): List<SessionEntity>

    /** Sessions that ended before [cutoffMillis] and still have their full video. */
    @Query(
        """
        SELECT * FROM sessions
        WHERE status IN (:statuses) AND fullVideoDeletedAtMillis IS NULL
          AND endTimeMillis IS NOT NULL AND endTimeMillis < :cutoffMillis
        ORDER BY startTimeMillis
        """,
    )
    suspend fun getWithFullVideoEndedBefore(statuses: List<String>, cutoffMillis: Long): List<SessionEntity>

    /** Each subject once, most recently used first. */
    @Query("SELECT subject FROM sessions GROUP BY subject ORDER BY MAX(startTimeMillis) DESC LIMIT :limit")
    fun observeRecentSubjects(limit: Int): Flow<List<String>>
}

@Dao
interface SegmentDao {
    @Insert
    suspend fun insert(segment: SegmentEntity): Long

    @Update
    suspend fun update(segment: SegmentEntity)

    @Query("SELECT * FROM segments WHERE sessionId = :sessionId ORDER BY startElapsedMs, id")
    suspend fun forSession(sessionId: Long): List<SegmentEntity>

    @Query("SELECT * FROM segments WHERE sessionId = :sessionId ORDER BY startElapsedMs, id")
    fun observeForSession(sessionId: Long): Flow<List<SegmentEntity>>
}

@Dao
interface SessionEventDao {
    @Insert
    suspend fun insert(event: SessionEventEntity): Long

    @Query("SELECT * FROM session_events WHERE sessionId = :sessionId ORDER BY timestampMillis, id")
    suspend fun forSession(sessionId: Long): List<SessionEventEntity>
}

@Dao
interface TodoDao {
    @Insert
    suspend fun insert(todo: TodoEntity): Long

    @Query("SELECT * FROM todo_items ORDER BY createdAtMillis, id")
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("UPDATE todo_items SET completedAtMillis = :completedAtMillis WHERE id = :id")
    suspend fun setCompletedAt(id: Long, completedAtMillis: Long?)

    @Query("DELETE FROM todo_items WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Phase 4 Tier 1: journeys, goals, celebrated achievements and streak freezes. */
@Dao
interface ProgressDao {
    @Insert suspend fun insertJourney(journey: JourneyEntity): Long
    @Update suspend fun updateJourney(journey: JourneyEntity)
    @Query("SELECT * FROM journeys WHERE archived = 0 ORDER BY startEpochDay DESC")
    fun observeActiveJourneys(): Flow<List<JourneyEntity>>

    @Upsert suspend fun upsertGoal(goal: GoalEntity): Long
    @Query("DELETE FROM goals WHERE id = :id") suspend fun deleteGoal(id: Long)
    @Query("SELECT * FROM goals ORDER BY id") fun observeGoals(): Flow<List<GoalEntity>>

    /** Keeps the first time a badge was earned; records go through [upsertAchievement]. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAchievement(achievement: AchievementEntity): Long
    @Upsert suspend fun upsertAchievement(achievement: AchievementEntity)
    @Query("SELECT * FROM achievements ORDER BY earnedAtMillis DESC") fun observeAchievements(): Flow<List<AchievementEntity>>
    @Query("SELECT * FROM achievements") suspend fun getAchievements(): List<AchievementEntity>
    @Query("DELETE FROM achievements WHERE sessionId = :sessionId") suspend fun deleteAchievementsOf(sessionId: Long)

    /** Fails quietly (returns -1) when the month's freeze is already used. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertStreakFreeze(freeze: StreakFreezeEntity): Long
    @Query("SELECT * FROM streak_freezes") fun observeStreakFreezes(): Flow<List<StreakFreezeEntity>>
}

/** Part C step 14: what this phone has synced to each account. */
@Dao
interface SyncDao {
    @Query("SELECT * FROM synced_sessions WHERE uid = :uid ORDER BY sessionKey")
    suspend fun forAccount(uid: String): List<SyncedSessionEntity>

    @Query("SELECT * FROM synced_sessions WHERE uid = :uid ORDER BY sessionKey")
    fun observeAccount(uid: String): Flow<List<SyncedSessionEntity>>

    @Upsert suspend fun upsert(row: SyncedSessionEntity)

    @Query("DELETE FROM synced_sessions WHERE uid = :uid AND sessionKey = :key")
    suspend fun delete(uid: String, key: String)

    @Query("DELETE FROM synced_sessions WHERE uid = :uid")
    suspend fun deleteAccount(uid: String)
}

/** The feed (Tier 2 S2): the studio's choices, this phone's uploads and friends' cards. */
@Dao
interface FeedDao {
    @Query("SELECT * FROM feed_choices")
    fun observeChoices(): Flow<List<FeedChoiceEntity>>

    @Upsert suspend fun upsertChoice(row: FeedChoiceEntity)

    @Query("SELECT * FROM feed_uploads WHERE uid = :uid")
    suspend fun uploads(uid: String): List<FeedUploadEntity>

    @Upsert suspend fun upsertUploads(rows: List<FeedUploadEntity>)

    @Query("DELETE FROM feed_uploads WHERE uid = :uid AND sessionId IN (:sessionIds)")
    suspend fun deleteUploads(uid: String, sessionIds: List<Long>)

    @Query("DELETE FROM feed_uploads WHERE uid = :uid")
    suspend fun clearUploads(uid: String)

    @Transaction
    suspend fun saveUploads(uid: String, saved: List<FeedUploadEntity>, removed: List<Long>) {
        if (saved.isNotEmpty()) upsertUploads(saved)
        removed.chunked(500).forEach { deleteUploads(uid, it) }
    }

    @Query("SELECT * FROM friend_cards WHERE viewerUid = :viewer")
    fun observeFriendCards(viewer: String): Flow<List<FriendCardEntity>>

    @Query("SELECT * FROM friend_feeds WHERE viewerUid = :viewer")
    fun observeFriendFeeds(viewer: String): Flow<List<FriendFeedEntity>>

    @Query("SELECT * FROM friend_feeds WHERE viewerUid = :viewer")
    suspend fun friendFeeds(viewer: String): List<FriendFeedEntity>

    @Query("SELECT * FROM friend_cards WHERE viewerUid = :viewer AND ownerUid = :owner")
    suspend fun friendCards(viewer: String, owner: String): List<FriendCardEntity>

    @Upsert suspend fun upsertFriendFeed(row: FriendFeedEntity)

    @Upsert suspend fun upsertFriendCards(rows: List<FriendCardEntity>)

    @Query("DELETE FROM friend_cards WHERE viewerUid = :viewer AND ownerUid = :owner AND cardId IN (:ids)")
    suspend fun deleteFriendCards(viewer: String, owner: String, ids: List<String>)

    @Transaction
    suspend fun applyFriend(feed: FriendFeedEntity, upserts: List<FriendCardEntity>, deleted: List<String>) {
        deleted.chunked(500).forEach {
            deleteFriendCards(feed.viewerUid, feed.ownerUid, it)
            deleteFriendKudos(feed.viewerUid, feed.ownerUid, it)
        }
        if (upserts.isNotEmpty()) upsertFriendCards(upserts)
        upsertFriendFeed(feed)
    }

    @Query("DELETE FROM friend_cards WHERE viewerUid = :viewer AND ownerUid = :owner")
    suspend fun deleteOwnerCards(viewer: String, owner: String)

    @Query("DELETE FROM friend_feeds WHERE viewerUid = :viewer AND ownerUid = :owner")
    suspend fun deleteOwnerFeed(viewer: String, owner: String)

    @Transaction
    suspend fun dropFriend(viewer: String, owner: String) {
        deleteOwnerCards(viewer, owner)
        deleteOwnerFeed(viewer, owner)
        deleteOwnerKudos(viewer, owner)
    }

    @Query("DELETE FROM friend_cards WHERE viewerUid != :viewer")
    suspend fun deleteCardsExcept(viewer: String)

    @Query("DELETE FROM friend_feeds WHERE viewerUid != :viewer")
    suspend fun deleteFeedsExcept(viewer: String)

    @Query("DELETE FROM friend_cards")
    suspend fun deleteAllCards()

    @Query("DELETE FROM friend_feeds")
    suspend fun deleteAllFeeds()

    // ---- Kudos (S3) ----

    @Query("SELECT * FROM friend_kudos WHERE viewerUid = :viewer")
    fun observeFriendKudos(viewer: String): Flow<List<FriendKudosEntity>>

    @Query("SELECT * FROM friend_kudos WHERE viewerUid = :viewer")
    suspend fun friendKudos(viewer: String): List<FriendKudosEntity>

    @Upsert suspend fun upsertFriendKudos(rows: List<FriendKudosEntity>)

    @Query("DELETE FROM friend_kudos WHERE viewerUid = :viewer AND ownerUid = :owner AND cardId IN (:ids)")
    suspend fun deleteFriendKudos(viewer: String, owner: String, ids: List<String>)

    @Query("DELETE FROM friend_kudos WHERE viewerUid = :viewer AND ownerUid = :owner")
    suspend fun deleteOwnerKudos(viewer: String, owner: String)

    @Query("DELETE FROM friend_kudos WHERE viewerUid != :viewer")
    suspend fun deleteKudosExcept(viewer: String)

    @Query("DELETE FROM friend_kudos")
    suspend fun deleteAllKudos()

    /** Counts as just read for [owner]: each kept card gets its count; whether the viewer gave one stays. */
    @Transaction
    suspend fun applyKudosCounts(viewer: String, owner: String, counts: Map<String, Int>) {
        val given = friendKudos(viewer).filter { it.ownerUid == owner && it.given }.map { it.cardId }.toSet()
        val rows = friendCards(viewer, owner).map { FriendKudosEntity(viewer, owner, it.cardId, counts[it.cardId] ?: 0, it.cardId in given) }
        deleteOwnerKudos(viewer, owner)
        if (rows.isNotEmpty()) upsertFriendKudos(rows)
    }

    /** The server's list of what the viewer gave: every kept card is marked to match (counts stay). */
    @Transaction
    suspend fun markGiven(viewer: String, given: Set<Pair<String, String>>) {
        val kept = friendKudos(viewer).associateBy { it.ownerUid to it.cardId }
        val rows = friendFeeds(viewer).flatMap { feed -> friendCards(viewer, feed.ownerUid) }.map { card ->
            val key = card.ownerUid to card.cardId
            FriendKudosEntity(viewer, card.ownerUid, card.cardId, kept[key]?.count ?: 0, key in given)
        }
        if (rows.isNotEmpty()) upsertFriendKudos(rows)
    }
}
