package com.ayan.keepup.feature.journal

import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/*
 * The words on the Journal, as plain functions so they can be unit-tested.
 */

/** "128 hours of showing up", "1 hour …", "45 minutes …", or "just getting started". */
fun journalTagline(totalSeconds: Long): String {
    val minutes = totalSeconds / 60
    val hours = minutes / 60
    return when {
        minutes < 1 -> "just getting started"
        hours < 1 -> if (minutes == 1L) "1 minute of showing up" else "$minutes minutes of showing up"
        hours == 1L -> "1 hour of showing up"
        else -> "$hours hours of showing up"
    }
}

/** "3h more than last week", "40m less than last week", or "same as last week" (within a minute). */
fun weekComparisonText(differenceSeconds: Long): String {
    if (kotlin.math.abs(differenceSeconds) < 60) return "same as last week"
    val amount = compactDuration(kotlin.math.abs(differenceSeconds))
    return if (differenceSeconds > 0) "$amount more than last week" else "$amount less than last week"
}

/** Short duration for running text: "3h", "2h 40m", "40m". */
fun compactDuration(seconds: Long): String {
    val minutes = seconds / 60
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0L -> "${m}m"
        m == 0L -> "${h}h"
        else -> "${h}h ${m}m"
    }
}

/** "december". */
fun monthName(month: YearMonth): String = month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH).lowercase(Locale.ENGLISH)

/** "11 of 12 days", "1 of 1 day". */
fun studiedDaysText(studied: Int, daysSoFar: Int): String = "$studied of $daysSoFar ${if (daysSoFar == 1) "day" else "days"}"
