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
 * Proves that a phone with the version-1 database (from an earlier build) upgrades
 * to version 2 without losing data. The helper builds old databases from the JSON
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

    private fun SQLiteConnection.count(table: String): Long =
        prepare("SELECT COUNT(*) FROM $table").use { it.step(); it.getLong(0) }

    private companion object {
        const val TEST_DB = "migration-test.db"
    }
}
