package com.ayan.keepup.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Proves that a phone with an older database (from an earlier build) upgrades
 * to the current version without losing data. The helper builds old databases from the JSON
 * schemas exported to app/schemas, then checks the result matches the new schema.
 *
 * Uses the helper's driver mode (it opens the file directly with [AndroidSQLiteDriver]);
 * the older mode trips over Windows file paths when run on a PC.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {

    private val dbFile = ApplicationProvider.getApplicationContext<android.content.Context>().getDatabasePath(TEST_DB)

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = InstrumentationRegistry.getInstrumentation(),
        file = dbFile,
        driver = AndroidSQLiteDriver(),
        databaseClass = FocusDatabase::class,
    )

    @Test
    fun `version 1 to 2 keeps sessions and adds intention and to-dos`() {
        helper.createDatabase(1).apply {
            execSQL(
                """
                INSERT INTO sessions (id, subject, startTimeMillis, endTimeMillis, status, interruptionReason, creditedSeconds, note)
                VALUES (1, 'chem', 1000, 2000, 'SAVED', NULL, 3600, 'good one')
                """,
            )
            close()
        }

        // Runs the auto-migration and fails if any table differs from schemas/2.json.
        val db = helper.runMigrationsAndValidate(2)
        try {
            db.prepare("SELECT subject, creditedSeconds, status, note, intention FROM sessions WHERE id = 1").use {
                assertTrue(it.step())
                assertEquals("chem", it.getText(0))
                assertEquals(3600L, it.getLong(1))
                assertEquals("SAVED", it.getText(2))
                assertEquals("good one", it.getText(3))
                assertTrue("old rows have no intention", it.isNull(4))
            }

            db.execSQL("INSERT INTO todo_items (text, createdAtMillis, completedAtMillis) VALUES ('new table works', 1, NULL)")
            assertEquals(1L, db.count("todo_items"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `version 2 to 3 keeps sessions and gives them empty media`() {
        helper.createDatabase(2).apply {
            execSQL(
                """
                INSERT INTO sessions (id, subject, startTimeMillis, endTimeMillis, status, interruptionReason, creditedSeconds, intention, note)
                VALUES (7, 'physics', 1000, 2000, 'INTERRUPTED', 'PROCESS_DIED', 365, 'ch. 7', NULL)
                """,
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(3)
        try {
            db.prepare(
                """
                SELECT subject, creditedSeconds, interruptionReason, intention, thumbnailPath, timelapseStatus,
                       timelapsePath, timelapseLengthSeconds, recapStyle, recapFrame, fullVideoDeletedAtMillis
                FROM sessions WHERE id = 7
                """,
            ).use {
                assertTrue(it.step())
                assertEquals("physics", it.getText(0))
                assertEquals(365L, it.getLong(1))
                assertEquals("PROCESS_DIED", it.getText(2))
                assertEquals("ch. 7", it.getText(3))
                assertTrue(it.isNull(4))
                assertEquals("NONE", it.getText(5))
                assertTrue(it.isNull(6))
                assertEquals(30L, it.getLong(7))
                assertEquals("Journal", it.getText(8))
                assertEquals("White", it.getText(9))
                assertTrue("full video still there", it.isNull(10))
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `version 3 to 4 keeps sessions without a title and adds the Tier 1 tables`() {
        helper.createDatabase(3).apply {
            execSQL(
                """
                INSERT INTO sessions (id, subject, startTimeMillis, endTimeMillis, status, interruptionReason, creditedSeconds,
                    intention, note, timelapseStatus, timelapseLengthSeconds, recapStyle, recapFrame)
                VALUES (18, 'physics', 1000, 18000, 'SAVED', NULL, 17, NULL, 'mine', 'DONE', 15, 'Halo', 'Ledger')
                """,
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(4)
        try {
            db.prepare("SELECT subject, creditedSeconds, note, timelapseStatus, recapStyle, title FROM sessions WHERE id = 18").use {
                assertTrue(it.step())
                assertEquals("physics", it.getText(0))
                assertEquals(17L, it.getLong(1))
                assertEquals("mine", it.getText(2))
                assertEquals("DONE", it.getText(3))
                assertEquals("Halo", it.getText(4))
                assertTrue("old sessions get the automatic title", it.isNull(5))
            }
            db.execSQL("INSERT INTO journeys (name, startEpochDay, examEpochDay) VALUES ('JEE prep', 20400, NULL)")
            db.execSQL("INSERT INTO goals (period, category, targetMinutes) VALUES ('WEEK', NULL, 1200)")
            db.execSQL("INSERT INTO achievements (key, earnedAtMillis, sessionId, value) VALUES ('first_session', 1, 18, 0)")
            db.execSQL("INSERT INTO streak_freezes (month, epochDay) VALUES ('2026-12', 20443)")
            db.prepare("SELECT archived FROM journeys").use { assertTrue(it.step()); assertEquals(0L, it.getLong(0)) }
            listOf("journeys", "goals", "achievements", "streak_freezes").forEach { assertEquals(1L, db.count(it)) }
        } finally {
            db.close()
        }
    }

    @Test
    fun `version 4 to 5 keeps sessions and adds the sync table`() {
        helper.createDatabase(4).apply {
            execSQL(
                """
                INSERT INTO sessions (id, subject, startTimeMillis, endTimeMillis, status, interruptionReason, creditedSeconds,
                    intention, note, timelapseStatus, timelapseLengthSeconds, recapStyle, recapFrame, title)
                VALUES (18, 'physics', 1000, 18000, 'SAVED', NULL, 17, NULL, 'mine', 'DONE', 15, 'Halo', 'Ledger', 'My title')
                """,
            )
            execSQL("INSERT INTO achievements (key, earnedAtMillis, sessionId, value) VALUES ('first_session', 1, 18, 0)")
            close()
        }

        val db = helper.runMigrationsAndValidate(5)
        try {
            db.prepare("SELECT subject, creditedSeconds, title FROM sessions WHERE id = 18").use {
                assertTrue(it.step())
                assertEquals("physics", it.getText(0))
                assertEquals(17L, it.getLong(1))
                assertEquals("My title", it.getText(2))
            }
            assertEquals(1L, db.count("achievements"))
            assertEquals(0L, db.count("synced_sessions"))
            db.execSQL(
                "INSERT INTO synced_sessions (uid, sessionKey, day, category, creditedSeconds, refused) " +
                    "VALUES ('u1', '1000', 20261213, 'physics', 17, NULL)",
            )
            assertEquals(1L, db.count("synced_sessions"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `version 5 to 6 keeps sessions and adds the feed tables`() {
        helper.createDatabase(5).apply {
            execSQL(
                """
                INSERT INTO sessions (id, subject, startTimeMillis, endTimeMillis, status, interruptionReason, creditedSeconds,
                    intention, note, timelapseStatus, timelapseLengthSeconds, recapStyle, recapFrame, title)
                VALUES (18, 'physics', 1000, 18000, 'SAVED', NULL, 17, NULL, 'mine', 'DONE', 15, 'Halo', 'Ledger', NULL)
                """,
            )
            execSQL(
                "INSERT INTO synced_sessions (uid, sessionKey, day, category, creditedSeconds, refused) " +
                    "VALUES ('u1', '1000', 20261213, 'physics', 17, NULL)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(6)
        try {
            assertEquals(1L, db.count("sessions"))
            assertEquals(1L, db.count("synced_sessions"))
            db.execSQL("INSERT INTO feed_choices (sessionId, shared) VALUES (18, 0)")
            db.execSQL("INSERT INTO feed_uploads (uid, sessionId, cardId, contentKey) VALUES ('u1', 18, 'abc', 'k')")
            db.execSQL("INSERT INTO friend_feeds (viewerUid, ownerUid, name, rev) VALUES ('u1', 'u2', 'Ana', 3)")
            db.execSQL(
                "INSERT INTO friend_cards (viewerUid, ownerUid, cardId, rev, day, part, title, category, focusSeconds, pauses, " +
                    "breakMinutes, blocks) VALUES ('u1', 'u2', 'c1', 3, 20261226, 'evening', 'Evening Study', 'Study', 3600, 1, 5, '100')",
            )
            assertEquals(1L, db.count("feed_choices"))
            assertEquals(1L, db.count("friend_cards"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `version 6 to 7 keeps the feed and adds the kudos table`() {
        helper.createDatabase(6).apply {
            execSQL("INSERT INTO friend_feeds (viewerUid, ownerUid, name, rev) VALUES ('u1', 'u2', 'Ana', 3)")
            execSQL(
                "INSERT INTO friend_cards (viewerUid, ownerUid, cardId, rev, day, part, title, category, focusSeconds, pauses, " +
                    "breakMinutes, blocks) VALUES ('u1', 'u2', 'c1', 3, 20261226, 'evening', 'Evening Study', 'Study', 3600, 1, 5, '100')",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(7)
        try {
            assertEquals(1L, db.count("friend_cards"))
            assertEquals(0L, db.count("friend_kudos"))
            db.execSQL("INSERT INTO friend_kudos (viewerUid, ownerUid, cardId, count, given) VALUES ('u1', 'u2', 'c1', 3, 1)")
            assertEquals(1L, db.count("friend_kudos"))
        } finally {
            db.close()
        }
    }

    private fun SQLiteConnection.count(table: String): Long =
        prepare("SELECT COUNT(*) FROM $table").use { it.step(); it.getLong(0) }

    private companion object {
        const val TEST_DB = "migration-test.db"
    }
}
