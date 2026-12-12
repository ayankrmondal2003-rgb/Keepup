package com.ayan.keepup.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The app's SQLite database. Bump [version] and add a migration (or AutoMigration)
 * whenever an entity changes; the exported schemas in app/schemas make that testable.
 */
@Database(
    entities = [SessionEntity::class, SegmentEntity::class, SessionEventEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun segmentDao(): SegmentDao
    abstract fun sessionEventDao(): SessionEventDao

    companion object {
        const val NAME = "focus.db"
    }
}
