package com.ayan.keepup.feature.studio

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.RecordingSegment

/*
 * Words about a finished session (the discard dialog, the warning card), kept from the
 * old Recap screen as plain functions so they stay unit-tested.
 */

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
 * The warning card in the studio, or null when there's nothing to warn about. Shown when
 * something other than the user ended the session, or when part of the video was lost.
 */
fun sessionWarning(reason: InterruptionReason?, creditedSeconds: Long, segments: List<RecordingSegment>): String? {
    val kept = durationPhrase(creditedSeconds)
    val cause = when (reason) {
        InterruptionReason.LOW_STORAGE -> "Your phone was running out of space, so we stopped after $kept."
        InterruptionReason.PROCESS_DIED -> "Stoic closed while recording, so the session ended after $kept."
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
