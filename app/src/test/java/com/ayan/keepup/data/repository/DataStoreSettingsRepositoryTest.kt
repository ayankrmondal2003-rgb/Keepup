package com.ayan.keepup.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.ayan.keepup.data.alerts.DataStoreGroupMemory
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.GroupMarks
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.QuietHours
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** DataStore runs on the plain JVM: these tests write a real preferences file in a temp folder. */
class DataStoreSettingsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `keep-full-recordings setting defaults to 3 days and is remembered`() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val repo = DataStoreSettingsRepository(dataStore)

        assertEquals(KeepFullRecordings.THREE_DAYS, repo.settings.first().keepFullRecordings)
        repo.setKeepFullRecordings(KeepFullRecordings.FOREVER)
        assertEquals(KeepFullRecordings.FOREVER, repo.settings.first().keepFullRecordings)
    }

    @Test
    fun `notification settings start on and are remembered (step 16)`() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val repo = DataStoreSettingsRepository(dataStore)

        val start = repo.settings.first()
        assertEquals(AlertChannel.entries.toSet(), start.alertChannels)
        assertEquals(QuietHours(on = true, fromMinutes = 22 * 60, untilMinutes = 7 * 60), start.quietHours)
        assertFalse(start.notificationsPromptDone)
        assertFalse(start.notificationsAsked)

        repo.setAlertChannel(AlertChannel.NUDGES, false)
        repo.setQuietHours(QuietHours(on = false, fromMinutes = 23 * 60 + 30, untilMinutes = 6 * 60))
        repo.setNotificationsPromptDone()
        repo.setNotificationsAsked()
        val after = repo.settings.first()
        assertEquals(setOf(AlertChannel.CHEERS, AlertChannel.GROUP_UPDATES), after.alertChannels)
        assertEquals(QuietHours(on = false, fromMinutes = 23 * 60 + 30, untilMinutes = 6 * 60), after.quietHours)
        assertTrue(after.notificationsPromptDone)
        assertTrue(after.notificationsAsked)

        repo.setAlertChannel(AlertChannel.NUDGES, true)
        assertEquals(AlertChannel.entries.toSet(), repo.settings.first().alertChannels)
    }

    @Test
    fun `alert marks and the last published line survive a restart (step 16)`() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val memory = DataStoreGroupMemory(dataStore)
        assertNull(memory.alertMarks.first())
        val marks = AlertMarks("me", 1_000L, mapOf("g1" to GroupMarks(4, 900L, 20261221, 60), "g2" to GroupMarks(1, 50L)))
        memory.setAlertMarks(marks)
        memory.setLastPublished("me|Ayan|20261221|300|20261224|300|null")
        assertEquals(marks, memory.alertMarks.first())
        assertEquals("me|Ayan|20261221|300|20261224|300|null", memory.lastPublished())
        memory.setLastPublished(null)
        assertNull(memory.lastPublished())
        // Unreadable text starts afresh instead of crashing.
        assertNull(DataStoreGroupMemory.decode("{not json"))
        assertEquals(marks, DataStoreGroupMemory.decode(DataStoreGroupMemory.encode(marks)))
    }

    @Test
    fun `the private profile starts off and is remembered, and a deleted account's memory is forgotten (step 18)`() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val repo = DataStoreSettingsRepository(dataStore)
        assertFalse(repo.settings.first().privateProfile)
        repo.setPrivateProfile(true)
        assertTrue(repo.settings.first().privateProfile)

        val memory = DataStoreGroupMemory(dataStore)
        memory.setAlertMarks(AlertMarks("me", 1_000L, mapOf("g1" to GroupMarks(4, 900L))))
        memory.setLastPublished("me|Ayan|20261221|300|0|0|null|true")
        memory.forget()
        assertNull(memory.alertMarks.first())
        assertNull(memory.lastPublished())
        // Settings in the same file stay.
        assertTrue(repo.settings.first().privateProfile)
    }
}
