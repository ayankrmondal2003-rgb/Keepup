package com.ayan.keepup.data.alerts

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.GroupMarks
import com.ayan.keepup.domain.model.GroupWeek
import com.ayan.keepup.domain.model.KudosMarks
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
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
        val GroupWeeks = stringPreferencesKey("group_weeks")
        val KudosMarks = stringPreferencesKey("kudos_marks")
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

    override val groupWeeks: Flow<List<GroupWeek>> = dataStore.data
        .map { prefs -> prefs[Keys.GroupWeeks]?.let(::decodeWeeks).orEmpty() }
        .distinctUntilChanged()

    override suspend fun setGroupWeeks(weeks: List<GroupWeek>) {
        dataStore.edit { if (weeks.isEmpty()) it.remove(Keys.GroupWeeks) else it[Keys.GroupWeeks] = encodeWeeks(weeks) }
    }

    override val kudosMarks: Flow<KudosMarks?> = dataStore.data
        .map { prefs -> prefs[Keys.KudosMarks]?.let(::decodeKudos) }
        .distinctUntilChanged()

    override suspend fun setKudosMarks(marks: KudosMarks) {
        dataStore.edit { it[Keys.KudosMarks] = encodeKudos(marks) }
    }

    override suspend fun forget() {
        dataStore.edit {
            it.remove(Keys.AlertMarks)
            it.remove(Keys.LastPublished)
            it.remove(Keys.GroupWeeks)
            it.remove(Keys.KudosMarks)
        }
    }

    /** S3: per card, the count and the newest kudos' time the check has seen. IDs and numbers only. */
    @Serializable
    private data class KudosJson(val uid: String, val cards: Map<String, KudosCardJson> = emptyMap())

    @Serializable
    private data class KudosCardJson(val count: Int, val lastAt: Long)

    @Serializable
    private data class MarksJson(val uid: String, val notesAfter: Long, val groups: Map<String, GroupJson> = emptyMap())

    @Serializable
    private data class GroupJson(val count: Int, val joinedAfter: Long, val goalWeek: Int = 0, val goalHours: Int = 0)

    /** A group's saved week (step 19): IDs and seconds only, plus the group's own name. */
    @Serializable
    private data class WeekJson(
        val group: String,
        val name: String,
        val monday: Int,
        val uid: String,
        val goal: Int = 0,
        val seconds: Map<String, Long> = emptyMap(),
        val savedAt: Long = 0,
    )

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

        fun encodeWeeks(weeks: List<GroupWeek>): String = json.encodeToString(
            ListSerializer(WeekJson.serializer()),
            weeks.map { WeekJson(it.groupId, it.groupName, it.monday, it.uid, it.goalHours, it.seconds, it.savedAtMillis) },
        )

        /** Empty for text it can't read (the wrap then shows no group cards for those weeks). */
        fun decodeWeeks(text: String): List<GroupWeek> = try {
            json.decodeFromString(ListSerializer(WeekJson.serializer()), text)
                .map { GroupWeek(it.group, it.name, it.monday, it.uid, it.goal, it.seconds, it.savedAt) }
        } catch (_: IllegalArgumentException) {
            emptyList()
        }

        fun encodeKudos(marks: KudosMarks): String = json.encodeToString(
            KudosJson.serializer(),
            KudosJson(marks.uid, marks.cards.mapValues { (_, m) -> KudosCardJson(m.count, m.lastAtMillis) }),
        )

        /** Null for text it can't read (the next check then starts afresh, quietly). */
        fun decodeKudos(text: String): KudosMarks? = try {
            val m = json.decodeFromString(KudosJson.serializer(), text)
            KudosMarks(m.uid, m.cards.mapValues { (_, c) -> KudosMarks.KudosMark(c.count, c.lastAt) })
        } catch (_: IllegalArgumentException) {
            null
        }

        /** Null for text it can't read (then the next check starts afresh, quietly). */
        fun decode(text: String): AlertMarks? = try {
            val m = json.decodeFromString(MarksJson.serializer(), text)
            AlertMarks(m.uid, m.notesAfter, m.groups.mapValues { (_, g) -> GroupMarks(g.count, g.joinedAfter, g.goalWeek, g.goalHours) })
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
