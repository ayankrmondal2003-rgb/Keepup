package com.ayan.keepup.feature.studio

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.TemplateContent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One row of the Studio list: "Evening session" / "Dec 14 · physics" / "2h 00m". */
data class StudioRow(val sessionId: Long, val title: String, val subtitle: String, val value: String)

private val DAY_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

/** "Morning" 5–12 h, "Afternoon" 12–17 h, "Evening" 17–21 h, else "Night" (start time). */
fun partOfDay(hour: Int): String = when (hour) {
    in 5..11 -> "Morning"
    in 12..16 -> "Afternoon"
    in 17..20 -> "Evening"
    else -> "Night"
}

/** Newest first; titles from the start time, subtitles with the day and the subject. */
fun studioRows(sessions: List<ProductivitySession>, zone: ZoneId): List<StudioRow> =
    sessions.sortedByDescending { it.startTimeMillis }.map { session ->
        val start = Instant.ofEpochMilli(session.startTimeMillis).atZone(zone)
        StudioRow(
            sessionId = session.id,
            title = "${partOfDay(start.hour)} session",
            subtitle = listOf(start.format(DAY_FORMAT), session.subject.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" · "),
            value = formatStudyTime(session.creditedSeconds),
        )
    }

// ---- Time-lapse studio ----

/** The categories offered first in the studio (owner's decision 8); the user can add their own. */
val DEFAULT_CATEGORIES = listOf("Study", "Deep work", "Reading", "Other")

private val DATE_LABEL = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** "Evening study", "Morning deep work", "Night physics": part of day + the category in lower case. */
fun sessionLabel(startMillis: Long, category: String, zone: ZoneId): String {
    val hour = Instant.ofEpochMilli(startMillis).atZone(zone).hour
    val what = category.trim().ifEmpty { DEFAULT_CATEGORIES.first() }
    return "${partOfDay(hour)} ${what.lowercase(Locale.ENGLISH)}"
}

/** Under "Time-lapse studio": "Evening study · May 24". */
fun studioSubtitle(startMillis: Long, category: String, zone: ZoneId): String =
    "${sessionLabel(startMillis, category, zone)} · ${Instant.ofEpochMilli(startMillis).atZone(zone).format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))}"

/**
 * The category chips: the defaults, then the session's own, then the user's other ones
 * (most recent first), each once (ignoring case).
 */
fun categoryChoices(current: String, recent: List<String>): List<String> {
    // The session's own spelling wins over an older one that differs only in case.
    val all = DEFAULT_CATEGORIES + current.trim() + recent.map { it.trim() }
    return all.filter { it.isNotEmpty() }.distinctBy { it.lowercase(Locale.ENGLISH) }
}

/** Everything the video templates write, from the session. */
fun templateContent(startMillis: Long, creditedSeconds: Long, category: String, pauses: Int, breakMinutes: Int, zone: ZoneId): TemplateContent {
    val hours = creditedSeconds / 3600
    val minutes = (creditedSeconds / 60) % 60
    val seconds = creditedSeconds % 60
    return TemplateContent(
        sessionLabel = sessionLabel(startMillis, category, zone),
        category = category.trim().ifEmpty { DEFAULT_CATEGORIES.first() },
        dateLabel = Instant.ofEpochMilli(startMillis).atZone(zone).format(DATE_LABEL),
        focusShort = formatStudyTime(creditedSeconds),
        focusClock = "%02d:%02d:%02d".format(hours, minutes, seconds),
        flipHours = "%02d".format(hours),
        flipMinutes = "%02d".format(minutes),
        pauses = pauses,
        breakMinutes = breakMinutes,
    )
}

/** The pill next to the title: "18s clip" (the time-lapse's real length). */
fun clipLabel(seconds: Int): String = "${seconds}s clip"
