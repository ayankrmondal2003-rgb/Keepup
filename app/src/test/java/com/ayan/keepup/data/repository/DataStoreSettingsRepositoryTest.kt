package com.ayan.keepup.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.ayan.keepup.domain.model.KeepFullRecordings
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
}
