package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * A session's title (Phase 4 T1/T3): the user's own ([ProductivitySession.title]) or an automatic
 * one from the time it started and its category, like Strava's "Morning Run":
 * "Morning Study", "Evening Deep Work", "Late Night Reading".
 */
object SessionTitler {

    fun title(session: ProductivitySession, zone: ZoneId): String =
        session.title?.trim()?.takeIf { it.isNotEmpty() } ?: automatic(session.startTimeMillis, session.subject, zone)

    fun automatic(startMillis: Long, category: String, zone: ZoneId): String {
        val hour = Instant.ofEpochMilli(startMillis).atZone(zone).hour
        return "${partOfDay(hour)} ${titleCase(category.trim().ifEmpty { DEFAULT_CATEGORY })}"
    }

    /** 5–11 Morning, 12–16 Afternoon, 17–20 Evening, 21–23 Night, 0–4 Late Night. */
    fun partOfDay(hour: Int): String = when (hour) {
        in 5..11 -> "Morning"
        in 12..16 -> "Afternoon"
        in 17..20 -> "Evening"
        in 21..23 -> "Night"
        else -> "Late Night"
    }

    /** "deep work" → "Deep Work"; words already holding capitals ("JEE") stay as typed. */
    private fun titleCase(text: String): String = text.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { word ->
        if (word.any(Char::isUpperCase)) word else word.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
    }

    private const val DEFAULT_CATEGORY = "Study"
}
