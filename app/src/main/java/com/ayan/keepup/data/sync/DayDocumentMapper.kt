package com.ayan.keepup.data.sync

import com.ayan.keepup.domain.model.DayDocument
import com.ayan.keepup.domain.model.SyncedEntry

/**
 * A day document as Firestore stores it (field names as in `firestore.rules`). Whole numbers are
 * written as Long, so Firestore keeps them as integers (the rules check `is int`).
 */
object DayDocumentMapper {

    fun write(day: DayDocument): Map<String, Any> = mapOf(
        "totalSeconds" to day.totalSeconds,
        "sessionCount" to day.sessionCount.toLong(),
        "lastEnd" to day.lastEnd,
        "changed" to day.changed,
        "sessions" to day.sessions.mapValues { (_, entry) ->
            mapOf(
                "start" to entry.start,
                "end" to entry.end,
                "credited" to entry.credited,
                "category" to entry.category,
                "tz" to entry.tzMinutes.toLong(),
            )
        },
    )

    /** Throws when the document isn't shaped as the rules allow (it can't be, unless edited by hand). */
    fun read(data: Map<String, Any?>): DayDocument {
        val sessions = (data["sessions"] as? Map<*, *>).orEmpty().map { (key, value) ->
            val fields = value as Map<*, *>
            key as String to SyncedEntry(
                start = fields.long("start"),
                end = fields.long("end"),
                credited = fields.long("credited"),
                category = fields["category"] as String,
                tzMinutes = fields.long("tz").toInt(),
            )
        }.toMap()
        return DayDocument(
            totalSeconds = data.long("totalSeconds"),
            sessionCount = data.long("sessionCount").toInt(),
            lastEnd = data.long("lastEnd"),
            sessions = sessions,
            changed = data["changed"] as? String ?: "",
        )
    }

    private fun Map<*, *>.long(name: String): Long = (this[name] as Number).toLong()
}
