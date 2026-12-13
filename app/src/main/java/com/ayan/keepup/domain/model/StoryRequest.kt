package com.ayan.keepup.domain.model

/** Everything the shareable story video shows (see the Recap and `StoryCardPainter`). */
data class StoryRequest(
    val sessionId: Long,
    /** The finished time-lapse to put in the polaroid. */
    val timelapsePath: String,
    /** "sat 12 dec · 2:10 to 4:10 pm" */
    val dateLine: String,
    /** "A lovely two hours", with [titleAccent] in italic. */
    val title: String,
    val titleAccent: String,
    /** "2h 00m · exam prep · day 7 in a row" */
    val statsLine: String,
    val caption: String,
    val style: RecapStyle,
    val frame: RecapFrame,
    val minimalText: String,
    val journalText: String,
    /** Clock style: time of day for a position (ms) in the time-lapse, e.g. "3:52 pm". */
    val clockTextAt: (Long) -> String,
    /** Used for the saved file's name, e.g. keepup_20261212_1410.mp4. */
    val sessionStartMillis: Long,
)
