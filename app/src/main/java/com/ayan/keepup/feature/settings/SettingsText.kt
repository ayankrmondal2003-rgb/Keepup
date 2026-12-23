package com.ayan.keepup.feature.settings

import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.usecase.CleanupResult
import java.util.Locale

/** "0 MB", "<1 MB", "45 MB", "1.2 GB": decimal units, like the phone's own storage screen. */
fun storageSize(bytes: Long): String = when {
    bytes <= 0 -> "0 MB"
    bytes < MB -> "<1 MB"
    bytes < GB -> "${bytes / MB} MB"
    else -> String.format(Locale.US, "%.1f GB", bytes.toDouble() / GB)
}

/** The line under "clean up now", or null when there is nothing to say. */
fun cleanupMessage(keep: KeepFullRecordings, cleaning: Boolean, result: CleanupResult?): String? = when {
    cleaning -> "Cleaning up…"
    keep == KeepFullRecordings.FOREVER -> "Full videos are kept forever, so nothing is removed."
    result == null -> null
    result.videosRemoved == 0 -> "Nothing to clean up right now."
    else -> "Removed ${result.videosRemoved} full video${if (result.videosRemoved == 1) "" else "s"} · ${storageSize(result.bytesFreed)} freed"
}

/** Shown when old sessions still keep their full video because they have no time-lapse yet. */
fun waitingMessage(waiting: Int): String? = when (waiting) {
    0 -> null
    1 -> "1 older session keeps its full video until its time-lapse is made: open it in Studio once."
    else -> "$waiting older sessions keep their full video until their time-lapses are made: open them in Studio once."
}

private const val MB = 1_000_000L
private const val GB = 1_000_000_000L

/** The daily goals offered in Settings (minutes): 1, 2, 3, 4, 6 (default) and 8 hours. */
val DAILY_GOAL_CHOICES = listOf(60, 120, 180, 240, 360, 480)

/**
 * Focus days a week for the weekly streak (T7): 1 (Strava's rule: one a week) to 6; 3 by default.
 * 7 is left out: every day is what the daily streak already counts.
 */
val WEEKLY_TARGET_CHOICES = listOf(1, 2, 3, 4, 5, 6)

/** "1 day", "3 days". */
fun weeklyTargetLabel(days: Int): String = if (days == 1) "1 day" else "$days days"

/** Under "Show when I'm focusing" in Settings (Part C step 15b). */
const val SHOW_FOCUSING_BODY =
    "While you record, your study groups see that you're focusing. Off: they see only your focus time."

/** Under "Crash reports" in Settings (B12); the privacy policy says the same in more detail. */
const val CRASH_REPORTS_BODY =
    "If Stoic crashes, send a report so the problem can be fixed. It holds technical details only: no videos, photos or session details."

/** A line under the switch when this build can't send reports at all (debug builds, or no Firebase project). */
fun crashReportsNote(available: Boolean): String? = if (available) null else "This build never sends crash reports."
