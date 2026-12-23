package com.ayan.keepup.domain.model

import java.time.Instant
import java.time.ZoneOffset

/**
 * One session as it is synced to the account (Part C step 14): times, focus time and category
 * only. Never the video, photos, title, note or journey.
 *
 * @property start wall-clock start (epoch ms). Also its [key]: two sessions never start in the
 *   same millisecond, and a retry of the same session finds itself already there.
 * @property credited focus time in seconds (camera-verified, as on the phone).
 * @property tzMinutes the phone's UTC offset when it started, so the server can check its [day].
 */
data class SyncedEntry(
    val start: Long,
    val end: Long,
    val credited: Long,
    val category: String,
    val tzMinutes: Int,
) {
    val key: String get() = start.toString()

    /** The day it started on in the phone's time zone then, as yyyymmdd (its day document's ID). */
    val day: Int get() = dayNumber(start, tzMinutes)

    companion object {
        fun dayNumber(startMillis: Long, tzMinutes: Int): Int {
            val date = Instant.ofEpochMilli(startMillis + tzMinutes * 60_000L).atOffset(ZoneOffset.UTC).toLocalDate()
            return date.year * 10_000 + date.monthValue * 100 + date.dayOfMonth
        }
    }
}

/**
 * One user's day in Firestore (`stats/{uid}/days/{yyyymmdd}`): the sessions that started on it
 * and their total. [lastEnd] is when the latest added session ended: a new one must start after
 * it. [changed] names the session the last write touched (the security rules need it).
 */
data class DayDocument(
    val totalSeconds: Long = 0,
    val sessionCount: Int = 0,
    val lastEnd: Long = 0,
    val sessions: Map<String, SyncedEntry> = emptyMap(),
    val changed: String = "",
)

/** Why a session can never be synced (checked by the app first, and again by the rules). */
enum class SyncRefusal {
    /** It starts before the end of a session already synced for that day. */
    OVERLAPS,

    /** The day's total would pass 24 hours. */
    OVER_A_DAY,

    /** The day already holds the most sessions a day document takes. */
    TOO_MANY_IN_A_DAY,

    /** Its times, focus time or category don't make sense (for example it ends in the future). */
    NOT_VALID,
}

/**
 * What this phone knows an account's day documents hold for one session (Room table
 * `synced_sessions`): uploaded with this [category], or [refused] (never retried).
 */
data class SyncRecord(
    val key: String,
    val day: Int,
    val category: String,
    val credited: Long,
    val refused: SyncRefusal? = null,
)

/** Why syncing stopped for now; it is tried again later. */
enum class SyncProblem {
    /** No connection. */
    OFFLINE,

    /** The Firestore database isn't there (not created in the console yet). */
    NO_DATABASE,

    /** The server said no although the app found the change valid (rules not published yet?). */
    NOT_ALLOWED,

    /** Anything else. */
    FAILED,
}

/** The result of one write to a day document. */
sealed interface StoreOutcome {
    /** Done, or it was already so (a retry). */
    data object Applied : StoreOutcome

    /** The session to change isn't on the server (any more): upload it again. */
    data object Missing : StoreOutcome

    data class Refused(val why: SyncRefusal) : StoreOutcome

    data class Unavailable(val problem: SyncProblem) : StoreOutcome
}

enum class SyncPhase {
    /** This build has no Firebase project. */
    NOT_AVAILABLE,
    SIGNED_OUT,
    SYNCING,
    UP_TO_DATE,

    /** Stopped by a [SyncProblem]; tried again later. */
    WAITING,
}

/**
 * For Settings: [pending] changes still to send, [synced] sessions on the account, [refused]
 * sessions that can't be synced.
 */
data class SyncStatus(
    val phase: SyncPhase,
    val pending: Int = 0,
    val synced: Int = 0,
    val refused: Int = 0,
    val problem: SyncProblem? = null,
)
