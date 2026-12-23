package com.ayan.keepup.domain.model

/**
 * A milestone or a new record that one session reached (Phase 4 T4), ready to show on the
 * studio's milestone card and the Milestone sticker.
 */
data class MilestoneCard(
    /** The milestone's or record's key ([com.ayan.keepup.domain.usecase.Milestone.key], [com.ayan.keepup.domain.usecase.RecordKind.key]). */
    val key: String,
    val kind: Kind,
    /** The badge's text: "1st", "2h", "10h", "7". Empty for a record, whose badge is a star. */
    val badge: String,
    /** "First 2-hour session". */
    val title: String,
    /** "2h 14m of focus in one session". */
    val detail: String,
    /** A record's new value (seconds, days, sessions; the earliest start as seconds of the day), stored when celebrated (T6). */
    val value: Long = 0,
) {
    enum class Kind { MILESTONE, RECORD }
}
