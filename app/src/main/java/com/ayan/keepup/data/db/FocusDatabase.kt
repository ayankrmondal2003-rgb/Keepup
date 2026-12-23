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
 */
@Database(
    entities = [
        SessionEntity::class, SegmentEntity::class, SessionEventEntity::class, TodoEntity::class,
        JourneyEntity::class, GoalEntity::class, AchievementEntity::class, StreakFreezeEntity::class,
    ],
    version = 4,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun segmentDao(): SegmentDao
    abstract fun sessionEventDao(): SessionEventDao
    abstract fun todoDao(): TodoDao
    abstract fun progressDao(): ProgressDao

    companion object {
        const val NAME = "focus.db"
    }
}
