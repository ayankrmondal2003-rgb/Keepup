package com.ayan.keepup.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The app's SQLite database. Bump [version] and add a migration (or AutoMigration)
 * whenever an entity changes; the exported schemas in app/schemas make that testable.
 *
 * History:
 * - 1: sessions, segments, session_events
 * - 2: + sessions.intention, + todo_items. Room writes this migration itself
 *   (AutoMigration) by comparing schemas/1.json with schemas/2.json.
 * - 3: + sessions media columns (thumbnail, time-lapse status/path/error/length, recap
 *   style and frame, full-video deletion time). AutoMigration; defaults fill old rows.
 * - 4: + sessions.title, + journeys, goals, achievements, streak_freezes (Phase 4 T1). AutoMigration.
 * - 5: + synced_sessions (Part C step 14: what was synced to the account). AutoMigration.
 * - 6: + feed_choices, feed_uploads, friend_feeds, friend_cards (Tier 2 S2: the feed). AutoMigration.
 * - 7: + friend_kudos (Tier 2 S3: kudos counts on friends' cards and the user's own). AutoMigration.
 */
@Database(
    entities = [
        SessionEntity::class, SegmentEntity::class, SessionEventEntity::class, TodoEntity::class,
        JourneyEntity::class, GoalEntity::class, AchievementEntity::class, StreakFreezeEntity::class,
        SyncedSessionEntity::class,
        FeedChoiceEntity::class, FeedUploadEntity::class, FriendFeedEntity::class, FriendCardEntity::class,
        FriendKudosEntity::class,
    ],
    version = 7,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7),
    ],
)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun segmentDao(): SegmentDao
    abstract fun sessionEventDao(): SessionEventDao
    abstract fun todoDao(): TodoDao
    abstract fun progressDao(): ProgressDao
    abstract fun syncDao(): SyncDao
    abstract fun feedDao(): FeedDao

    companion object {
        const val NAME = "focus.db"
    }
}
