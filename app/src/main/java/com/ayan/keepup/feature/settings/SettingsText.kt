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
    cleaning -> "cleaning up…"
    keep == KeepFullRecordings.FOREVER -> "full videos are kept forever, so nothing is removed"
    result == null -> null
    result.videosRemoved == 0 -> "nothing to clean up right now"
    else -> "removed ${result.videosRemoved} full video${if (result.videosRemoved == 1) "" else "s"} · ${storageSize(result.bytesFreed)} freed"
}

/** Shown when old sessions still keep their full video because they have no time-lapse yet. */
fun waitingMessage(waiting: Int): String? = when (waiting) {
    0 -> null
    1 -> "1 older session keeps its full video until its time-lapse is made: open its recap once."
    else -> "$waiting older sessions keep their full video until their time-lapse is made: open their recaps once."
}

private const val MB = 1_000_000L
private const val GB = 1_000_000_000L
