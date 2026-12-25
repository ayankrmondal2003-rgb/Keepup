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

/**
 * Under the name on Profile: where the name shows (Part C step 15a). Signed in, it is on the user's
 * follow card too (Tier 2 S1), which friends see when they follow them.
 */
fun profileNameNote(inGroups: Boolean, signedIn: Boolean = inGroups): String = when {
    inGroups -> "Shown in your study groups and to followers"
    signedIn -> "Shown to people who follow you"
    else -> "Only on this phone"
}

/**
 * The freeze line on the weekly streak card (drawing 05), as a title and a quieter line: "1 streak
 * freeze left in December" / "It can save a missed day", or "December's freeze saved Dec 22" /
 * "Next one in January".
 */
fun freezeStatusLines(usedOn: java.time.LocalDate?, today: java.time.LocalDate): Pair<String, String> {
    val (title, line) = freezeStatus(usedOn, today).split(" · ", limit = 2)
    return title to line.replaceFirstChar { it.uppercaseChar() }
}

/** The recap box on Profile (drawing 05b): a big word or number, a title and a line. */
data class RecapBoxUi(val big: String, val title: String, val line: String)

/**
 * What Profile's recap box shows of the recaps that are ready ([periods], newest first, as
 * `RecapCalculator.available` gives them): a fresh weekly wrap first ("Week" / "Your week in
 * focus"), then this year's Year in Focus ("2026"), then the newest month ("Dec" / "December so
 * far"), then an older year. Null when nothing is ready (no box).
 */
fun profileRecapBox(periods: List<com.ayan.keepup.domain.usecase.RecapPeriod>, today: java.time.LocalDate, freshWrap: Boolean): RecapBoxUi? {
    val years = periods.filterIsInstance<com.ayan.keepup.domain.usecase.RecapPeriod.Year>()
    val month = periods.filterIsInstance<com.ayan.keepup.domain.usecase.RecapPeriod.Month>().firstOrNull()
    val thisYear = years.firstOrNull { it.year == today.year }
    return when {
        freshWrap -> RecapBoxUi("Week", "Your week in focus", "Ready to share")
        thisYear != null -> RecapBoxUi(thisYear.year.toString(), "Year in Focus", "Your recap is ready")
        month != null -> {
            val name = month.month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
            val current = month.month.year == today.year && month.month.monthValue == today.monthValue
            RecapBoxUi(name.take(3), if (current) "$name so far" else "$name ${month.month.year}", "As story cards to share")
        }
        years.isNotEmpty() -> RecapBoxUi(years.first().year.toString(), "Year in Focus", "Your recap is ready")
        else -> null
    }
}

/** The journey box on Profile (drawing 05): "Day" / "47" / "of JEE prep" / "36 days to go"; [day] null once it is over. */
data class JourneyBoxUi(val day: Int?, val name: String, val line: String)

/** Under "Trophy case" on Profile: "4 badges · 6 records", or what earns the first one. */
fun trophyLine(badges: Int, records: Int): String = when {
    badges == 0 && records == 0 -> "Badges for your first session, hours and streaks"
    else -> "$badges ${if (badges == 1) "badge" else "badges"} · $records ${if (records == 1) "record" else "records"}"
}
