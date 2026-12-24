package com.ayan.keepup.data.alerts

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.GroupMarks
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * [GroupMemoryRepository] in the settings DataStore file (Part C step 16): the alert marks as a
 * small JSON text (group IDs, counts and times; no names), and the last published member line.
 */
class DataStoreGroupMemory @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : GroupMemoryRepository {

    private object Keys {
        val AlertMarks = stringPreferencesKey("group_alert_marks")
        val LastPublished = stringPreferencesKey("group_last_published")
    }

    override val alertMarks: Flow<AlertMarks?> = dataStore.data
        .map { prefs -> prefs[Keys.AlertMarks]?.let(::decode) }
        .distinctUntilChanged()

    override suspend fun setAlertMarks(marks: AlertMarks) {
        dataStore.edit { it[Keys.AlertMarks] = encode(marks) }
    }

    override suspend fun lastPublished(): String? = dataStore.data.first()[Keys.LastPublished]

    override suspend fun setLastPublished(stamp: String?) {
        dataStore.edit { if (stamp == null) it.remove(Keys.LastPublished) else it[Keys.LastPublished] = stamp }
    }

    override suspend fun forget() {
        dataStore.edit {
            it.remove(Keys.AlertMarks)
            it.remove(Keys.LastPublished)
        }
    }

    @Serializable
    private data class MarksJson(val uid: String, val notesAfter: Long, val groups: Map<String, GroupJson> = emptyMap())

    @Serializable
    private data class GroupJson(val count: Int, val joinedAfter: Long, val goalWeek: Int = 0, val goalHours: Int = 0)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun encode(marks: AlertMarks): String = json.encodeToString(
            MarksJson.serializer(),
            MarksJson(
                marks.uid,
                marks.notesAfter,
                marks.groups.mapValues { (_, g) -> GroupJson(g.memberCount, g.joinedAfter, g.goalWeek, g.goalHours) },
            ),
        )

        /** Null for text it can't read (then the next check starts afresh, quietly). */
        fun decode(text: String): AlertMarks? = try {
            val m = json.decodeFromString(MarksJson.serializer(), text)
            AlertMarks(m.uid, m.notesAfter, m.groups.mapValues { (_, g) -> GroupMarks(g.count, g.joinedAfter, g.goalWeek, g.goalHours) })
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
