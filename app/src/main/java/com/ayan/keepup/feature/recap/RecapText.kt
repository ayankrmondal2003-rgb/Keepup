package com.ayan.keepup.feature.recap

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.TodoItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * The words on the recap screen, as plain functions so they can be unit-tested.
 * Everything is lower-case like the mockup ("sat 12 dec · 2:10 to 4:10 pm").
 */

/** A title with one word drawn in italic sage, like "A *lovely* two hours". */
data class AccentText(val text: String, val accent: String)

private const val ACCENT = "lovely"

/** "A lovely two hours", "A lovely 45 minutes", "A lovely 1h 20m". */
fun recapTitle(creditedSeconds: Long): AccentText {
    val phrase = durationPhrase(creditedSeconds)
    // "A lovely an hour" would be wrong: a single hour drops its article.
    return AccentText("A $ACCENT ${phrase.removePrefix("an ")}", ACCENT)
}

/**
 * A duration as words: "38 seconds", "1 minute", "45 minutes", "an hour",
 * "two hours" (whole hours up to twelve), otherwise "1h 20m".
 */
fun durationPhrase(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val minutes = s / 60
    return when {
        s < 60 -> if (s == 1L) "1 second" else "$s seconds"
        minutes < 60 -> if (minutes == 1L) "1 minute" else "$minutes minutes"
        minutes % 60 == 0L && minutes / 60 in 1..12 -> {
            val hours = (minutes / 60).toInt()
            if (hours == 1) "an hour" else "${HOUR_WORDS[hours]} hours"
        }
        else -> formatStudyTime(s)
    }
}

private val HOUR_WORDS = listOf("", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")

/**
 * "sat 12 dec · 2:10 to 4:10 pm"; "… · 11:40 am to 1:10 pm" when am/pm changes;
 * just "… · 9:27 am" when it started and ended in the same minute.
 */
fun recapDateLine(startMillis: Long, endMillis: Long, zone: ZoneId): String {
    val start = Instant.ofEpochMilli(startMillis).atZone(zone)
    val end = Instant.ofEpochMilli(endMillis).atZone(zone)
    val day = DAY.format(start).lowercase(Locale.ENGLISH)
    if (clock(startMillis, zone) == clock(endMillis, zone)) return "$day · ${clock(endMillis, zone)}"
    val sameHalf = start.toLocalDate() == end.toLocalDate() && (start.hour < 12) == (end.hour < 12)
    val from = if (sameHalf) TIME.format(start) else clock(start.toInstant().toEpochMilli(), zone)
    return "$day · $from to ${clock(endMillis, zone)}"
}

/** "3:52 pm". */
fun clock(millis: Long, zone: ZoneId): String =
    "${TIME.format(Instant.ofEpochMilli(millis).atZone(zone))} ${AM_PM.format(Instant.ofEpochMilli(millis).atZone(zone)).lowercase(Locale.ENGLISH)}"

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val TIME = DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH)
private val AM_PM = DateTimeFormatter.ofPattern("a", Locale.ENGLISH)

/** The big number on the "Minimal" style: "2h 00m", "45m", or "38s" under a minute. */
fun overlayDuration(seconds: Long): String = if (seconds <= 0) "0s" else formatStudyTime(seconds)

/**
 * The butter sticker on the "Journal" style: the last to-do ticked that day before the
 * session ended ("ch. 7 notes ✓"), otherwise the subject ("physics ✓"). The whole day
 * counts because the to-do list (on Home) can't be reached while recording.
 */
fun journalSticker(todos: List<TodoItem>, dayStartMillis: Long, endMillis: Long, subject: String): String {
    val ticked = todos
        .filter { val done = it.completedAtMillis; done != null && done in dayStartMillis..endMillis }
        .maxByOrNull { it.completedAtMillis!! }
    return "${ticked?.text ?: subject} ✓"
}

/** Segments that hold real video, in recording order: these make the playlist. */
fun playableSegments(segments: List<RecordingSegment>): List<RecordingSegment> =
    segments.filter { it.finalized && it.validDurationMs > 0 }.sortedWith(compareBy({ it.startElapsedMs }, { it.id }))

/**
 * Wall-clock time shown in a frame: the session's start plus how far into the session
 * that segment began, plus the playback position inside it. Segments use the
 * phone's uptime clock, so they are measured from the first segment's start.
 */
fun wallClockAt(sessionStartMillis: Long, segments: List<RecordingSegment>, index: Int, positionMs: Long): Long {
    val first = segments.firstOrNull() ?: return sessionStartMillis
    val segment = segments.getOrNull(index) ?: return sessionStartMillis
    return sessionStartMillis + (segment.startElapsedMs - first.startElapsedMs) + positionMs.coerceAtLeast(0)
}

/**
 * The story's stats line under the polaroid: "2h 00m · exam prep · day 7 in a row".
 * The streak is left out unless it is at least 2 days. [showTime] is false for the
 * Minimal style, which already shows the time big on the video.
 */
fun storyStatsLine(creditedSeconds: Long, subject: String, streakDays: Int, showTime: Boolean = true): String =
    listOfNotNull(
        com.ayan.keepup.core.util.formatStudyTime(creditedSeconds).takeIf { showTime },
        subject.trim().takeIf { it.isNotEmpty() },
        if (streakDays >= 2) "day $streakDays in a row" else null,
    ).joinToString(" · ")

/**
 * Wall-clock time for a frame of the time-lapse: the time-lapse squeezes all segments
 * evenly, so [positionMs] of [timelapseMs] is the same fraction of the recorded video.
 */
fun timelapseWallClock(sessionStartMillis: Long, segments: List<RecordingSegment>, positionMs: Long, timelapseMs: Long): Long {
    val durations = segments.map { it.validDurationMs }
    val total = durations.sum()
    if (total <= 0 || timelapseMs <= 0) return sessionStartMillis
    val sourceMs = com.ayan.keepup.domain.usecase.TimelapsePlanner.sourceTimeMs(positionMs, timelapseMs, total)
    val (index, local) = com.ayan.keepup.domain.usecase.TimelapsePlanner.locate(sourceMs, durations)
        ?: (durations.lastIndex to durations.last())
    return wallClockAt(sessionStartMillis, segments, index, local)
}

/**
 * The blush warning card, or null when there's nothing to warn about. Shown when
 * something other than the user ended the session, or when part of the video was lost.
 */
fun recapWarning(reason: InterruptionReason?, creditedSeconds: Long, segments: List<RecordingSegment>): String? {
    val kept = durationPhrase(creditedSeconds)
    val cause = when (reason) {
        InterruptionReason.LOW_STORAGE -> "Your phone was running out of space, so we stopped after $kept."
        InterruptionReason.PROCESS_DIED -> "Keepup closed while recording, so the session ended after $kept."
        InterruptionReason.CAMERA_UNAVAILABLE -> "The camera stopped working, so the session ended after $kept."
        InterruptionReason.RECORDING_ERROR -> "Recording kept failing, so the session ended after $kept."
        InterruptionReason.PERMISSION_REVOKED -> "Camera access was turned off, so the session ended after $kept."
        null -> if (lostSomeVideo(segments)) "A short part of the video couldn't be saved, so it doesn't count." else return null
    }
    return "$cause Every saved minute still counts."
}

/**
 * True if a segment that ran for a noticeable time left no usable video. Very short
 * empty ones (a pause right after resuming) are normal and not worth a warning.
 */
private fun lostSomeVideo(segments: List<RecordingSegment>): Boolean = segments.any { segment ->
    val ranFor = (segment.endElapsedMs ?: segment.startElapsedMs) - segment.startElapsedMs
    (!segment.finalized || segment.validDurationMs == 0L) && ranFor > NOTICEABLE_LOSS_MS
}

private const val NOTICEABLE_LOSS_MS = 2_000L
