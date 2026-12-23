package com.ayan.keepup.feature.profile

/*
 * The words on Profile's streak card, as plain functions so they are unit-tested.
 * Figma: "6-day streak" / "One focus day from a full week" / "6 / 7".
 */

/** Days of the current week-long stretch: 1…7 (a streak of 7, 14 … shows 7 / 7). */
fun weekProgress(streak: Int): Int = if (streak > 0 && streak % 7 == 0) 7 else streak % 7

fun streakTitle(streak: Int): String = if (streak == 0) "No streak yet" else "$streak-day streak"

/** [studiedToday]: today already has a minute of focus (else the streak still runs from yesterday). */
fun streakSubtitle(streak: Int, studiedToday: Boolean): String {
    if (streak == 0) return "Focus for a minute today to start one"
    if (!studiedToday) return "Focus today to keep it going"
    val left = 7 - weekProgress(streak)
    val week = if (streak > 7) "another full week" else "a full week"
    return when {
        left == 0 && streak == 7 -> "A full week of focus"
        left == 0 -> "${streak / 7} full weeks in a row"
        left == 1 -> "One focus day from $week"
        else -> "$left focus days from $week"
    }
}

fun streakPill(streak: Int): String = "${weekProgress(streak)} / 7"

// ---- Weekly streak and streak freeze (Phase 4 T7; not in Figma) -----------------------------------

/** "4-week streak", "No weekly streak yet". */
fun weeklyStreakTitle(weeks: Int): String = if (weeks == 0) "No weekly streak yet" else "$weeks-week streak"

/**
 * How this week stands: done, how many focus days are still needed, or out of reach.
 * [daysStillPossible] = days left this week that can still become focus days.
 */
fun weeklyStreakSubtitle(weeks: Int, daysThisWeek: Int, target: Int, daysStillPossible: Int): String {
    val needed = target - daysThisWeek
    return when {
        needed <= 0 -> "Done for this week · rest days won't break it"
        needed > daysStillPossible -> "Out of reach this week · a new week starts Monday"
        else -> "$needed more focus ${if (needed == 1) "day" else "days"} this week to ${if (weeks == 0) "start one" else "keep it"}"
    }
}

/** "2 / 3" (focus days this week of the target; never more than the target). */
fun weeklyStreakPill(daysThisWeek: Int, target: Int): String = "${minOf(daysThisWeek, target)} / $target"

/** "Save your 5-day streak". */
fun freezeOfferTitle(streak: Int): String = "Save your $streak-day streak"

/** "You missed yesterday. Use December's streak freeze to keep it going." ([missed]'s month). */
fun freezeOfferBody(missed: java.time.LocalDate): String =
    "You missed yesterday. Use ${monthName(missed)}'s streak freeze to keep it going."

/**
 * The card's last line: "1 streak freeze left in December · it can save a missed day" or, once
 * used, "December's freeze saved Dec 22 · next one in January".
 */
fun freezeStatus(usedOn: java.time.LocalDate?, today: java.time.LocalDate): String =
    if (usedOn == null) "1 streak freeze left in ${monthName(today)} · it can save a missed day"
    else "${monthName(usedOn)}'s freeze saved ${monthName(usedOn).take(3)} ${usedOn.dayOfMonth} · next one in ${monthName(today.plusMonths(1))}"

private fun monthName(day: java.time.LocalDate): String =
    day.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)

/** Under the name on Profile: where the name shows (Part C step 15a). */
fun profileNameNote(inGroups: Boolean): String = if (inGroups) "Shown in your study groups" else "Only on this phone"
