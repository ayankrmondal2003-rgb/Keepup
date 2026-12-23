package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.DayDocument
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.SyncRefusal
import com.ayan.keepup.domain.model.SyncedEntry
import java.time.Instant
import java.time.ZoneId

/** What one write to a day document should do. */
sealed interface DayChange {
    /** Write this whole document. */
    data class Write(val document: DayDocument) : DayChange

    /** It is already as wanted (for example a retry after a write that did arrive). */
    data object NothingToDo : DayChange

    /** The session to change isn't in the document. */
    data object Missing : DayChange

    data class Refused(val why: SyncRefusal) : DayChange
}

/**
 * The same checks as `firestore.rules` (Part C step 14), made by the app before it writes, so a
 * session the rules would refuse is marked as refused instead of being retried forever, and a
 * "permission denied" from the server always means something unexpected (rules not published).
 * Keep the two in step.
 */
object DayRules {
    const val MAX_DAY_SECONDS = 24 * 60 * 60L
    const val MAX_SESSIONS_A_DAY = 200
    const val MAX_CATEGORY_LENGTH = 40

    /** 1 Jan 2024 (UTC): nothing earlier is a real Stoic session. */
    const val EARLIEST_START_MS = 1_704_067_200_000L

    /** A session may end up to 10 minutes "in the future" (the phone's clock against the server's). */
    const val CLOCK_LEEWAY_MS = 10 * 60_000L

    /** Focus time may pass the wall-clock span by a minute (the two clocks drift a little). */
    const val CREDIT_LEEWAY_MS = 60_000L

    val TZ_RANGE_MINUTES = -720..840

    /** Problems with the session on its own, before looking at its day. */
    fun problemWith(entry: SyncedEntry, nowMillis: Long): SyncRefusal? = when {
        entry.start < EARLIEST_START_MS || entry.end <= entry.start -> SyncRefusal.NOT_VALID
        entry.end > nowMillis + CLOCK_LEEWAY_MS -> SyncRefusal.NOT_VALID
        entry.tzMinutes !in TZ_RANGE_MINUTES -> SyncRefusal.NOT_VALID
        entry.credited < 1 || entry.credited * 1000 > entry.end - entry.start + CREDIT_LEEWAY_MS -> SyncRefusal.NOT_VALID
        entry.category.isEmpty() || entry.category.length > MAX_CATEGORY_LENGTH -> SyncRefusal.NOT_VALID
        else -> null
    }

    /** Adds [entry] to its [day] (or, when it is already there with another category, changes that). */
    fun add(day: DayDocument, entry: SyncedEntry, nowMillis: Long): DayChange {
        day.sessions[entry.key]?.let { there ->
            return if (there.category == entry.category) DayChange.NothingToDo else recategorize(day, entry.key, entry.category)
        }
        problemWith(entry, nowMillis)?.let { return DayChange.Refused(it) }
        return when {
            entry.start < day.lastEnd -> DayChange.Refused(SyncRefusal.OVERLAPS)
            day.totalSeconds + entry.credited > MAX_DAY_SECONDS -> DayChange.Refused(SyncRefusal.OVER_A_DAY)
            day.sessions.size >= MAX_SESSIONS_A_DAY -> DayChange.Refused(SyncRefusal.TOO_MANY_IN_A_DAY)
            else -> DayChange.Write(
                DayDocument(
                    totalSeconds = day.totalSeconds + entry.credited,
                    sessionCount = day.sessionCount + 1,
                    lastEnd = entry.end,
                    sessions = day.sessions + (entry.key to entry),
                    changed = entry.key,
                ),
            )
        }
    }

    /** Takes a session out of its day (a session discarded on the phone). [DayDocument.lastEnd] stays. */
    fun remove(day: DayDocument, key: String): DayChange {
        val there = day.sessions[key] ?: return DayChange.NothingToDo
        return DayChange.Write(
            day.copy(
                totalSeconds = day.totalSeconds - there.credited,
                sessionCount = day.sessionCount - 1,
                sessions = day.sessions - key,
                changed = key,
            ),
        )
    }

    /** Changes only a session's category (picked again in the studio). */
    fun recategorize(day: DayDocument, key: String, category: String): DayChange {
        val there = day.sessions[key] ?: return DayChange.Missing
        if (there.category == category) return DayChange.NothingToDo
        if (category.isEmpty() || category.length > MAX_CATEGORY_LENGTH) return DayChange.Refused(SyncRefusal.NOT_VALID)
        return DayChange.Write(day.copy(sessions = day.sessions + (key to there.copy(category = category)), changed = key))
    }
}

/** One change to bring the account in line with the phone. */
sealed interface SyncOp {
    val key: String

    /** Upload a session the account doesn't have yet. */
    data class Add(val entry: SyncedEntry) : SyncOp {
        override val key get() = entry.key
    }

    /** A synced session's category was changed on the phone. */
    data class Recategorize(val entry: SyncedEntry) : SyncOp {
        override val key get() = entry.key
    }

    /** A synced session was discarded on the phone. */
    data class Remove(val record: SyncRecord) : SyncOp {
        override val key get() = record.key
    }

    /** A refused session was discarded: only this phone's note of it goes. */
    data class Forget(val record: SyncRecord) : SyncOp {
        override val key get() = record.key
    }
}

/** Works out what to send, from the phone's sessions and what was sent before (JVM-tested). */
object SyncPlanner {
    /**
     * Sessions the account gets. Not ACTIVE ones (still recording) nor PENDING_REVIEW (the studio
     * is open right after Stop, and Discard there is common): they sync once kept. The launch
     * recovery keeps a session whose studio was never closed.
     */
    val SYNCED_STATUSES: Set<SessionStatus> = setOf(SessionStatus.SAVED, SessionStatus.INTERRUPTED)

    /** What [session] looks like on the account, or null when it isn't synced (no focus time, not kept). */
    fun entryFor(session: ProductivitySession, zone: ZoneId): SyncedEntry? {
        if (session.status !in SYNCED_STATUSES) return null
        val end = session.endTimeMillis ?: return null
        if (session.creditedSeconds < 1) return null
        val offset = zone.rules.getOffset(Instant.ofEpochMilli(session.startTimeMillis))
        return SyncedEntry(
            start = session.startTimeMillis,
            end = end,
            credited = session.creditedSeconds,
            category = syncCategory(session.subject),
            tzMinutes = offset.totalSeconds / 60,
        )
    }

    /** The category as synced: trimmed, single spaces, at most 40 characters, never empty. */
    fun syncCategory(subject: String): String =
        subject.trim().replace(Regex("\\s+"), " ").take(DayRules.MAX_CATEGORY_LENGTH).trim().ifEmpty { "Other" }

    /**
     * Discarded sessions first, then category changes, then new sessions oldest first (a day's
     * sessions must arrive in order: each must start after the last one's end).
     */
    fun plan(sessions: List<ProductivitySession>, records: List<SyncRecord>, zone: ZoneId): List<SyncOp> {
        val entries = sessions.mapNotNull { entryFor(it, zone) }.associateBy { it.key }
        val known = records.associateBy { it.key }
        val removals = records.mapNotNull { record ->
            when {
                record.key in entries -> null
                record.refused != null -> SyncOp.Forget(record)
                else -> SyncOp.Remove(record)
            }
        }
        val changes = records.mapNotNull { record ->
            val entry = entries[record.key] ?: return@mapNotNull null
            if (record.refused == null && entry.category != record.category) SyncOp.Recategorize(entry) else null
        }
        val additions = entries.values.filter { it.key !in known }.sortedBy { it.start }.map { SyncOp.Add(it) }
        return removals + changes + additions
    }
}
