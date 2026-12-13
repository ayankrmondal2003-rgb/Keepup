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
 */
@Database(
    entities = [SessionEntity::class, SegmentEntity::class, SessionEventEntity::class, TodoEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun segmentDao(): SegmentDao
    abstract fun sessionEventDao(): SessionEventDao
    abstract fun todoDao(): TodoDao

    companion object {
        const val NAME = "focus.db"
    }
}
