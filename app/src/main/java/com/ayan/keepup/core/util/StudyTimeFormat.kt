package com.ayan.keepup.core.util

/*
 * How study time is written across the app, following the mockups:
 * "39s", "57m", "1h 25m", "2h 05m" (minutes padded once there are hours), "goal 6h".
 * Plain Kotlin so it is unit-tested on the JVM.
 */

/**
 * Credited time, e.g. 0 → "0m", 39 → "39s", 3420 → "57m", 7500 → "2h 05m".
 * Under a minute it shows seconds (so a short session never reads "0m");
 * from a minute on, the leftover seconds are dropped.
 */
fun formatStudyTime(seconds: Long): String {
    if (seconds in 1..59) return "${seconds}s"
    val totalMinutes = (seconds.coerceAtLeast(0)) / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours == 0L) "${minutes}m" else "${hours}h ${minutes.toString().padStart(2, '0')}m"
}

/** A goal in minutes, e.g. 360 → "6h", 330 → "5h 30m", 45 → "45m". */
fun formatGoal(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "${rest}m"
        rest == 0 -> "${hours}h"
        else -> "${hours}h ${rest}m"
    }
}
