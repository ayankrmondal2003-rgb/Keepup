package com.ayan.keepup.domain.model

/**
 * The colours of a recap card (Phase 4 T9), all from the Stoic tokens: [Dark] = primary dark green,
 * [Deep] = the templates' near-black green, [Light] = the app's background, [Tint] = the sage tint.
 */
enum class RecapTone { Dark, Deep, Light, Tint }

/**
 * One 9:16 story card of a weekly wrap (Part C step 19), a monthly recap or a Year in Focus (Phase 4
 * T9, Strava's "Year in Sport" and Spotify Wrapped for focus), with every word and number already
 * formatted. The same painter draws it on screen and into the 1080×1920 PNG that is shared or saved.
 */
sealed interface RecapCard {
    val tone: RecapTone

    /** "DEC 21–27" / "DEC 2026" / "2026": top right of every card but the cover. */
    val corner: String

    /** "YOUR MONTH IN FOCUS" / "December" / "Dec 1 – 23, 2026" / "24h 10m of focus". */
    data class Cover(
        override val corner: String,
        val overline: String,
        val title: String,
        val span: String,
        val total: String,
    ) : RecapCard {
        override val tone get() = RecapTone.Dark
    }

    /** The total, the sessions, a bar per day (a month) or per month (a year), and the best one. */
    data class Total(
        override val corner: String,
        val total: String,
        /** "18 sessions · 1h 20m on average". */
        val line: String,
        /** "18% more than November"; null = nothing to compare with. */
        val comparison: String?,
        val bars: List<Long>,
        /** A label under some bars ("1", "8", … or "J", "F", …); "" = none. */
        val barLabels: List<String>,
        /** The bar drawn darker (the best day or month); null = none. */
        val best: Int?,
        /** "Best day · Mon, Dec 21 · 2h 30m". */
        val note: String?,
    ) : RecapCard {
        override val tone get() = RecapTone.Light
    }

    /** "2h 05m" / "Evening Study" / "Fri, Dec 18 · started 7:40 pm". */
    data class LongestSession(
        override val corner: String,
        val time: String,
        val title: String,
        val line: String,
    ) : RecapCard {
        override val tone get() = RecapTone.Dark
    }

    /** "Study" / "12h 30m · 62% of your focus", then up to four categories with their share. */
    data class TopCategory(
        override val corner: String,
        val name: String,
        val line: String,
        val rows: List<CategoryShare>,
    ) : RecapCard {
        override val tone get() = RecapTone.Tint
    }

    /** "NEW IN DECEMBER" / "1 badge · 5 records", the badges' rings, then the records. */
    data class Trophies(
        override val corner: String,
        val overline: String,
        val title: String,
        /** Ring text ("1st", "10h") to name ("First session"); at most four. */
        val badges: List<Pair<String, String>>,
        /** Name ("Longest session") to value ("2h 05m"); at most five. */
        val records: List<Pair<String, String>>,
    ) : RecapCard {
        override val tone get() = RecapTone.Deep
    }

    /** "14 days" / "out of 31" / "Longest streak · 6 days · Dec 14 – 19", over a grid of the days. */
    data class FocusDays(
        override val corner: String,
        val days: String,
        val line: String,
        val streak: String?,
        val grid: DayGrid,
    ) : RecapCard {
        override val tone get() = RecapTone.Light
    }

    /** "Sundays" / "11 pm–12 am" over the weekday × hour grid (T8). */
    data class FocusBest(
        override val corner: String,
        val day: String,
        val window: String,
        /** 7 × 24 colour steps (0–4), Monday first. */
        val levels: List<Int>,
    ) : RecapCard {
        override val tone get() = RecapTone.Tint
    }

    /**
     * A study group's week (step 19): its total against the goal, the user's part and place. Shared
     * outside Stoic, so no other member's name: "Night Owls" / "42h 30m" / "of 60h together".
     */
    data class Group(
        override val corner: String,
        /** "STUDY GROUP · 6 MEMBERS". */
        val overline: String,
        val name: String,
        val total: String,
        /** "of 60h together" / "together". */
        val line: String,
        /** How full the bar is (the total against the goal, or 1 without one), 0..1. */
        val filled: Float,
        /** The user's part of the bar, 0..[filled]. */
        val mine: Float,
        /** "You · 8h 30m", then "Everyone else · 34h 00m" with others in the group. */
        val legend: List<String>,
        /** "Your place" to "2nd of 6", "Goal" to "Reached" / "17h 30m to go". */
        val rows: List<Pair<String, String>>,
    ) : RecapCard {
        override val tone get() = RecapTone.Deep
    }

    /** Everything on one card, the one people share most: six labelled numbers. */
    data class Summary(
        override val corner: String,
        val overline: String,
        val title: String,
        val cells: List<SummaryCell>,
    ) : RecapCard {
        override val tone get() = RecapTone.Dark
    }
}

/** "Study" · "12h 30m" and its share of the period's focus (0..1). */
data class CategoryShare(val name: String, val time: String, val fraction: Float)

/** "TOTAL FOCUS" / "24h 10m", with an optional small line under it ("11 pm–12 am"). */
data class SummaryCell(val label: String, val value: String, val sub: String? = null)

/** The days of a recap as coloured squares: colour steps 0–4, or [FUTURE] for days still to come. */
sealed interface DayGrid {
    /** A month as a calendar, Monday first: [offset] empty squares before the 1st. */
    data class Calendar(val offset: Int, val levels: List<Int>) : DayGrid

    /** A year as twelve rows, one per month, a square per day. */
    data class Year(val months: List<List<Int>>) : DayGrid

    /** A week as one row, Monday first, with each day's date (step 19). */
    data class Week(val levels: List<Int>, val dates: List<Int>) : DayGrid

    companion object {
        const val FUTURE = -1
    }
}

/** The totals sticker of a recap (T9): "YEAR IN FOCUS · 2026" / "1,392 hours" / "312 sessions · 41-day streak". */
data class TotalsSticker(
    val label: String,
    val total: String,
    val line: String,
    /** A bar per day (a month) or per month (a year). */
    val bars: List<Long>,
    /** The best bar, drawn in full ink; null = none. */
    val best: Int?,
)
