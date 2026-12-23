package com.ayan.keepup.domain.model

/**
 * A badge, milestone or record that has been earned and celebrated (Phase 4 T6), stored so a badge
 * is never "un-earned" when a session is deleted and each is celebrated only once. [key] names it
 * ("hours_10", "record_longest_session"); [earnedAtMillis] = the start of the session that earned it.
 */
data class Achievement(
    val key: String,
    val earnedAtMillis: Long,
    val sessionId: Long?,
    /** A record's value when it was set (seconds, days, count); 0 for badges. */
    val value: Long = 0,
)
