package com.ayan.keepup.feature.progress

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.feature.record.countdownLength
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/*
 * The words and numbers on the Productivity screen, as plain functions so they are unit-tested.
 */

private fun monthShort(date: LocalDate) = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
private fun monthFull(date: LocalDate) = date.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

/**
 * Top right of the FOCUS TIME card: "May 18–24", "Dec 28 – Jan 3" (week); "December" or
 * "December 2025" when it isn't this year (month); "Since Dec 1" / "Since Mar 3, 2025" (all time).
 */
fun rangeLabel(range: ProductivityRange, first: LocalDate, last: LocalDate, today: LocalDate): String = when (range) {
    ProductivityRange.WEEK ->
        if (first.month == last.month) "${monthShort(first)} ${first.dayOfMonth}–${last.dayOfMonth}"
        else "${monthShort(first)} ${first.dayOfMonth} – ${monthShort(last)} ${last.dayOfMonth}"
    ProductivityRange.MONTH -> if (first.year == today.year) monthFull(first) else "${monthFull(first)} ${first.year}"
    ProductivityRange.ALL_TIME ->
        if (first.year == today.year) "Since ${monthShort(first)} ${first.dayOfMonth}"
        else "Since ${monthShort(first)} ${first.dayOfMonth}, ${first.year}"
}

/** "18% more than last week", "5% less than last month", "Same as last week" (within 1%). */
fun changeText(percent: Int, range: ProductivityRange): String {
    val period = if (range == ProductivityRange.MONTH) "last month" else "last week"
    return when {
        percent > 0 -> "$percent% more than $period"
        percent < 0 -> "${-percent}% less than $period"
        else -> "Same as $period"
    }
}

/** "6 days", "1 day", "0 days". */
fun daysText(days: Int): String = if (days == 1) "1 day" else "$days days"

/** The date above the headline: "Saturday, Dec 19". */
fun todayLine(date: LocalDate): String =
    "${date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}, ${monthShort(date)} ${date.dayOfMonth}"

/** Under the all-time total: "Since September 14", with the year when it isn't this year. */
fun sinceText(first: LocalDate, today: LocalDate): String =
    if (first.year == today.year) "Since ${monthFull(first)} ${first.dayOfMonth}" else "Since ${monthFull(first)} ${first.dayOfMonth}, ${first.year}"

/** Top right of All time: the year(s) its months cover, "2026" or "2025–2026". */
fun chartYears(first: LocalDate, last: LocalDate): String =
    if (first.year == last.year) "${first.year}" else "${first.year}–${last.year}"

/** All time's best day: "Friday, Dec 18", with the year when it isn't this year. */
fun bestDayDate(date: LocalDate, today: LocalDate): String {
    val day = "${date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}, ${monthShort(date)} ${date.dayOfMonth}"
    return if (date.year == today.year) day else "$day, ${date.year}"
}

/** The month's bubble: "Fri 18 · 6h 40m". */
fun monthBubble(date: LocalDate, seconds: Long): String =
    "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${date.dayOfMonth} · ${formatStudyTime(seconds)}"

/** Month's third tile: focus per active day, "4h 20m" ("0m" without any). */
fun perActiveDay(totalSeconds: Long, activeDays: Int): String =
    formatStudyTime(if (activeDays > 0) totalSeconds / activeDays else 0)

/** Next to "Activity": "15 of 19 days" (days with focus of the month's days so far). */
fun activeDaysOf(active: Int, days: Int): String = "$active of $days ${if (days == 1) "day" else "days"}"

/**
 * The start card's timer: "Pomodoro · 4 × 25 min", "Countdown · 3 hours", "Stopwatch · open-ended".
 */
fun timerLine(timer: TimerSettings): String = when (timer.mode) {
    TimerMode.Stopwatch -> "Stopwatch · open-ended"
    TimerMode.Countdown -> "Countdown · ${countdownLength(timer.countdownMinutes)}"
    TimerMode.Pomodoro -> "Pomodoro · ${timer.rounds} × ${timer.focusMinutes} min"
}

/** Short duration for running text: "8h", "2h 40m", "40m", "30s". */
fun shortDuration(seconds: Long): String {
    if (seconds in 0..59) return "${seconds}s"
    val minutes = seconds / 60
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0L -> "${m}m"
        m == 0L -> "${h}h"
        else -> "${h}h ${m}m"
    }
}

/** Letter under a week bar: M T W T F S S. */
fun weekdayLetter(day: DayOfWeek): String = day.getDisplayName(TextStyle.NARROW, Locale.ENGLISH)

/** Label under a month bar on All time: "Dec". */
fun monthLabel(date: LocalDate): String = monthShort(date)

// ---- "When you focus best" (Phase 4 T8; not in Figma) ---------------------------------------------

/** "5 am", "12 pm" (noon), "12 am" (midnight): an hour of the day 0–23. */
fun hourLabel(hour: Int): String {
    val h = Math.floorMod(hour, 24)
    val twelve = if (h % 12 == 0) 12 else h % 12
    return "$twelve ${if (h < 12) "am" else "pm"}"
}

/** "5–7 pm", "11 am–1 pm", "11 pm–1 am", "5–6 pm": [hours] hours from [start] (it may run past midnight). */
fun hourWindow(start: Int, hours: Int): String {
    val end = Math.floorMod(start + hours, 24)
    val (a, aPart) = hourLabel(start).split(" ")
    val (b, bPart) = hourLabel(end).split(" ")
    return if (aPart == bPart && end > Math.floorMod(start, 24)) "$a–$b $bPart" else "$a $aPart–$b $bPart"
}

/** The heatmap's best weekday, plural: "Mondays". */
fun weekdayPlural(day: DayOfWeek): String = "${day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}s"

/** "Most focus on Mondays, 5–7 pm" (the line above the heatmap, as TalkBack reads it). */
fun heatmapCaption(bestDay: DayOfWeek, bestHour: Int, windowHours: Int): String =
    "Most focus on ${weekdayPlural(bestDay)}, ${hourWindow(bestHour, windowHours)}"
