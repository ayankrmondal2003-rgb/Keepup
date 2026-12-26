package com.ayan.keepup.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.ayan.keepup.data.alerts.DataStoreGroupMemory
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.GroupMarks
import com.ayan.keepup.domain.model.Appearance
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
    fun `video quality starts at 720p and is remembered`() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val repo = DataStoreSettingsRepository(dataStore)

        assertEquals(com.ayan.keepup.domain.model.VideoQuality.HD, repo.settings.first().videoQuality)
        repo.setVideoQuality(com.ayan.keepup.domain.model.VideoQuality.FHD)
        assertEquals(com.ayan.keepup.domain.model.VideoQuality.FHD, repo.settings.first().videoQuality)
    }

    @Test
    fun `the appearance starts dark and is remembered (light L1)`() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val repo = DataStoreSettingsRepository(dataStore)

        assertEquals(Appearance.DARK, repo.settings.first().appearance)
        repo.setAppearance(Appearance.PHONE)
        assertEquals(Appearance.PHONE, repo.settings.first().appearance)
        repo.setAppearance(Appearance.LIGHT)
        assertEquals(Appearance.LIGHT, repo.settings.first().appearance)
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
        assertEquals(setOf(AlertChannel.CHEERS, AlertChannel.GROUP_UPDATES, AlertChannel.KUDOS), after.alertChannels)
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
        // Approve followers (S1) starts on.
        assertTrue(repo.settings.first().approveFollowers)
        repo.setApproveFollowers(false)
        assertFalse(repo.settings.first().approveFollowers)

        val memory = DataStoreGroupMemory(dataStore)
        memory.setAlertMarks(AlertMarks("me", 1_000L, mapOf("g1" to GroupMarks(4, 900L))))
        memory.setLastPublished("me|Ayan|20261221|300|0|0|null|true")
        memory.forget()
        assertNull(memory.alertMarks.first())
        assertNull(memory.lastPublished())
        // Settings in the same file stay.
        assertTrue(repo.settings.first().privateProfile)
    }

    @Test
    fun `the weekly wrap's settings and saved group weeks are remembered (step 19)`() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val repo = DataStoreSettingsRepository(dataStore)
        val start = repo.settings.first()
        assertTrue(start.weeklyWrapAlert)
        assertEquals(0, start.wrapNotifiedWeek)
        assertEquals(0, start.wrapSeenWeek)
        repo.setWeeklyWrapAlert(false)
        repo.setWrapNotifiedWeek(20261221)
        repo.setWrapSeenWeek(20261214)
        val after = repo.settings.first()
        assertFalse(after.weeklyWrapAlert)
        assertEquals(20261221, after.wrapNotifiedWeek)
        assertEquals(20261214, after.wrapSeenWeek)

        val memory = DataStoreGroupMemory(dataStore)
        assertTrue(memory.groupWeeks.first().isEmpty())
        val weeks = listOf(
            com.ayan.keepup.domain.model.GroupWeek("g1", "Night Owls", 20261221, "me", 20, mapOf("me" to 3600L, "maya" to 7200L), 1_000L),
            com.ayan.keepup.domain.model.GroupWeek("g2", "Quiet Room", 20261214, "me", 0, mapOf("me" to 60L), 900L),
        )
        memory.setGroupWeeks(weeks)
        assertEquals(weeks, memory.groupWeeks.first())
        assertTrue(DataStoreGroupMemory.decodeWeeks("[not json").isEmpty())
        memory.forget()
        assertTrue(memory.groupWeeks.first().isEmpty())
    }
}
