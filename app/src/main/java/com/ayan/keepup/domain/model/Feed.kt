package com.ayan.keepup.domain.model

/*
 * The feed of friends' sessions (Tier 2 step S2). Firestore layout and rules: `firestore.rules`,
 * section "Feed". A card never holds a clock time: only the day and the part of the day the session
 * started in. Nothing from the session's photo or video and never its note.
 */

/** The parts of the day the automatic titles use (SessionTitler), with the hour each starts at. */
enum class DayPart(val key: String, val label: String, val startHour: Int) {
    LATE_NIGHT("latenight", "Late Night", 0),
    MORNING("morning", "Morning", 5),
    AFTERNOON("afternoon", "Afternoon", 12),
    EVENING("evening", "Evening", 17),
    NIGHT("night", "Night", 21);

    companion object {
        fun ofHour(hour: Int): DayPart = entries.last { hour >= it.startHour }

        fun ofKey(key: String?): DayPart? = entries.firstOrNull { it.key == key }
    }
}

/**
 * One shared session, `feeds/{uid}/cards/{id}`. [id] is random (never the start time); [rev] is the
 * feed's revision when it was last written. [day] = yyyymmdd of the start, [blocks] = 12 shares of
 * focus (0..1) from start to finish.
 */
data class FeedCard(
    val id: String,
    val rev: Long,
    val day: Int,
    val part: DayPart,
    val title: String,
    val category: String,
    val focusSeconds: Long,
    val pauses: Int,
    val breakMinutes: Int,
    val blocks: List<Float>,
) {
    /** Everything followers see, to tell whether an uploaded card is still current. */
    val contentKey: String
        get() = listOf(day, part.key, title, category, focusSeconds, pauses, breakMinutes, blocks.joinToString(",") { percentOf(it).toString() })
            .joinToString("|")

    companion object {
        const val BLOCK_COUNT = 12
        const val MAX_TEXT = 40

        /** A block as stored: whole percent. */
        fun percentOf(share: Float): Int = Math.round(share.coerceIn(0f, 1f) * 100f)
    }
}

/**
 * A person's feed header, `feeds/{uid}`: the name followers see, the revision (raised on every
 * change) and every card's ID → the revision it was written at. Followers read this one document
 * to learn what is new, changed or gone.
 */
data class FeedHeader(val name: String, val rev: Long, val cards: Map<String, Long>)

/**
 * A card from someone the user follows, as kept on this phone: with how many people gave it kudos
 * and whether the user is one of them (S3).
 */
data class FriendCard(
    val owner: String,
    val ownerName: String,
    val card: FeedCard,
    val kudos: Int = 0,
    val kudosGiven: Boolean = false,
)

/**
 * Kudos (Tier 2 S3). Firestore: `feeds/{author}/cards/{cardId}/kudos/{giver}` (read by the author and
 * the giver only) and the counts in `feeds/{author}/tally/kudos`, not in the header: a phone still on
 * 0.7.0 writes the header whole and would erase them. See `firestore.rules`, "Kudos".
 */
data class KudosRef(val author: String, val cardId: String)

/** One person's kudos on one of the user's own cards: only the author sees who gave it. */
data class KudosPerson(val uid: String, val name: String, val atMillis: Long)

/** What the background check last saw of the user's kudos: per card, the count and the newest kudos' time. */
data class KudosMarks(val uid: String, val cards: Map<String, KudosMark>) {
    data class KudosMark(val count: Int, val lastAtMillis: Long)
}

/** What this phone uploaded for a session: its card's ID and [contentKey][FeedCard.contentKey]. */
data class FeedUpload(val sessionId: Long, val cardId: String, val contentKey: String)

/** The last refresh of friends' cards. */
data class FeedStatus(
    val refreshing: Boolean = false,
    /** Epoch ms of the last refresh that reached Firebase; 0 = none in this run. */
    val lastSuccessMillis: Long = 0L,
    /** The last refresh couldn't reach Firebase. */
    val offline: Boolean = false,
)
