package com.ayan.keepup.feature.recap

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.CategoryShare
import com.ayan.keepup.domain.model.DayGrid
import com.ayan.keepup.domain.model.GroupWeek
import com.ayan.keepup.domain.model.RecapCard
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.SummaryCell
import com.ayan.keepup.domain.model.TotalsSticker
import com.ayan.keepup.domain.usecase.FocusHeatmapCalculator
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.Recap
import com.ayan.keepup.domain.usecase.RecapPeriod
import com.ayan.keepup.domain.usecase.RecapTotals
import com.ayan.keepup.domain.usecase.SessionTitler
import com.ayan.keepup.domain.usecase.StreakRun
import com.ayan.keepup.feature.progress.hourWindow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.roundToInt

// Words and numbers for the weekly wrap (Part C step 19), the monthly recap and Year in Focus
// (Phase 4 T9). Pure Kotlin, JVM-tested.

private val MONTH = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)
private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
private val DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val WEEKDAY_DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val MONTH_LETTERS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
private val WEEKDAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

/** From this many hours a total reads in whole hours ("1,392 hours"), as Strava's year totals do. */
private const val WHOLE_HOURS_FROM = 100

/** The page's title: "Week of Dec 21" / "December 2026" / "Year in Focus 2026". */
fun recapTitle(period: RecapPeriod): String = when (period) {
    is RecapPeriod.Week -> "Week of ${DAY.format(period.monday)}"
    is RecapPeriod.Month -> "${MONTH.format(period.month)} ${period.month.year}"
    is RecapPeriod.Year -> "Year in Focus ${period.year}"
}

/** The top-right corner of the cards: "DEC 21–27" / "DEC 2026" / "2026". */
fun recapCorner(period: RecapPeriod): String = when (period) {
    is RecapPeriod.Week -> GroupWeeks.rangeLabel(period.monday).uppercase(Locale.ENGLISH)
    is RecapPeriod.Month -> "${MONTH_SHORT.format(period.month).uppercase(Locale.ENGLISH)} ${period.month.year}"
    is RecapPeriod.Year -> period.year.toString()
}

/**
 * The days covered: "Dec 21 – 27, 2026" (a week), "Dec 1 – 23, 2026" (a month), "Jan 1 – Dec 23"
 * (a year), "Dec 1, 2026" (one day).
 */
fun recapSpan(period: RecapPeriod, through: LocalDate): String {
    val first = period.first
    return when (period) {
        is RecapPeriod.Week -> "${dayRange(first, through)}, ${through.year}"
        is RecapPeriod.Month ->
            if (through == first) "${DAY.format(first)}, ${first.year}" else "${DAY.format(first)} – ${through.dayOfMonth}, ${first.year}"
        is RecapPeriod.Year -> if (through == first) DAY.format(first) else "${DAY.format(first)} – ${DAY.format(through)}"
    }
}

/** "Week 52 · 2026": the week's number (ISO, as calendars count them), under the cover's dates. */
fun weekNumberLine(monday: LocalDate): String {
    val week = monday.get(WeekFields.ISO.weekOfWeekBasedYear())
    val year = monday.get(WeekFields.ISO.weekBasedYear())
    return "Week $week · $year"
}

/** "1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st". */
fun ordinal(n: Int): String {
    val suffix = when {
        n % 100 in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
    }
    return "$n$suffix"
}

/** A recap's big total: "24h 10m" (as everywhere), then from 100 hours "1,392 hours". */
fun recapTotal(seconds: Long): String {
    val hours = seconds / 3600
    return if (hours >= WHOLE_HOURS_FROM) String.format(Locale.ENGLISH, "%,d hours", hours) else formatStudyTime(seconds)
}

private fun count(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

/** "18 sessions · 1h 20m on average"; just "1 session" for one. */
fun sessionsLine(sessions: Int, totalSeconds: Long): String =
    if (sessions <= 1) count(sessions, "session", "sessions")
    else "${count(sessions, "session", "sessions")} · ${formatStudyTime(totalSeconds / sessions)} on average"

/** "18% more than November", "5% less than 2025", "As much as November". */
fun recapChange(percent: Int, previous: RecapPeriod): String {
    val name = when (previous) {
        is RecapPeriod.Week -> "the week before"
        is RecapPeriod.Month -> MONTH.format(previous.month)
        is RecapPeriod.Year -> previous.year.toString()
    }
    return when {
        percent > 0 -> "$percent% more than $name"
        percent < 0 -> "${-percent}% less than $name"
        else -> "As much as $name"
    }
}

/** "Dec 14 – 19", or "Nov 30 – Dec 5" across two months. */
fun dayRange(first: LocalDate, last: LocalDate): String = when {
    first == last -> DAY.format(first)
    first.month == last.month && first.year == last.year -> "${DAY.format(first)} – ${last.dayOfMonth}"
    else -> "${DAY.format(first)} – ${DAY.format(last)}"
}

/** "Longest streak · 6 days · Dec 14 – 19"; null under two days (one day is no streak). */
fun streakLine(run: StreakRun?): String? =
    run?.takeIf { it.days >= 2 }?.let { "Longest streak · ${it.days} days · ${dayRange(it.first, it.last)}" }

/** Categories are stored as typed ("physics"); the cards start them with a capital. */
fun categoryName(category: String): String = category.trim().replaceFirstChar { it.titlecase(Locale.ENGLISH) }

/** "Mondays". */
fun weekdays(day: DayOfWeek): String = "${day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}s"

/**
 * The story cards of [recap], in order; cards with nothing to show are left out. A week's wrap also
 * gets a card for each of the user's study [groups] that week (step 19), after its total.
 */
fun recapCards(recap: Recap, zone: ZoneId, groups: List<GroupWeek> = emptyList()): List<RecapCard> {
    val period = recap.period
    val corner = recapCorner(period)
    val week = period as? RecapPeriod.Week
    val cards = mutableListOf<RecapCard>()

    cards += RecapCard.Cover(
        corner = corner,
        overline = when (period) {
            is RecapPeriod.Week -> "YOUR WEEK IN FOCUS"
            is RecapPeriod.Month -> "YOUR MONTH IN FOCUS"
            is RecapPeriod.Year -> "YOUR YEAR IN FOCUS"
        },
        title = when (period) {
            is RecapPeriod.Week -> GroupWeeks.rangeLabel(period.monday)
            is RecapPeriod.Month -> MONTH.format(period.month)
            is RecapPeriod.Year -> period.year.toString()
        },
        span = if (week != null) weekNumberLine(week.monday) else recapSpan(period, recap.through),
        total = "${recapTotal(recap.totalSeconds)} of focus",
    )

    cards += totalCard(recap, corner)

    if (week != null) groups.forEach { cards += groupCard(it, corner, recap.inProgress) }

    recap.longestSession?.let { s ->
        val start = Instant.ofEpochMilli(s.startTimeMillis).atZone(zone)
        cards += RecapCard.LongestSession(
            corner = corner,
            time = formatStudyTime(s.creditedSeconds),
            title = SessionTitler.title(s, zone),
            line = "${WEEKDAY_DAY.format(start)} · started ${CLOCK.format(start).lowercase(Locale.ENGLISH)}",
        )
    }

    recap.categories.firstOrNull()?.let { (name, seconds) ->
        val all = recap.categories.size == 1
        // Rounded, but never "100%" while another category had some of it.
        val percent = (seconds * 100.0 / recap.totalSeconds).roundToInt().coerceAtMost(if (all) 100 else 99)
        cards += RecapCard.TopCategory(
            corner = corner,
            name = categoryName(name),
            line = "${formatStudyTime(seconds)} · ${if (all) "all of your focus" else "$percent% of your focus"}",
            rows = recap.categories.take(4).map { (n, s) ->
                CategoryShare(categoryName(n), formatStudyTime(s), s.toFloat() / recap.totalSeconds)
            },
        )
    }

    if (recap.badges.isNotEmpty() || recap.records.isNotEmpty()) {
        cards += RecapCard.Trophies(
            corner = corner,
            overline = when (period) {
                is RecapPeriod.Week -> "NEW THIS WEEK"
                is RecapPeriod.Month -> "NEW IN ${MONTH.format(period.month).uppercase(Locale.ENGLISH)}"
                is RecapPeriod.Year -> "NEW IN ${period.year}"
            },
            title = listOfNotNull(
                recap.badges.size.takeIf { it > 0 }?.let { count(it, "badge", "badges") },
                recap.records.size.takeIf { it > 0 }?.let { count(it, "record", "records") },
            ).joinToString(" · "),
            badges = recap.badges.take(4).map { it.badge to it.name },
            records = recap.records.take(5).mapNotNull { row -> row.value?.let { row.name to it } },
        )
    }

    val daysSoFar = ChronoUnit.DAYS.between(period.first, recap.through).toInt() + 1
    cards += RecapCard.FocusDays(
        corner = corner,
        days = count(recap.activeDays, "day", "days"),
        line = if (recap.inProgress) "out of $daysSoFar so far" else "out of $daysSoFar",
        streak = streakLine(recap.longestStreak),
        grid = dayGrid(recap),
    )

    focusBest(recap, corner)?.let { cards += it }

    cards += RecapCard.Summary(
        corner = corner,
        overline = when (period) {
            is RecapPeriod.Week -> "${recapTitle(period)}, ${period.monday.year}".uppercase(Locale.ENGLISH)
            is RecapPeriod.Month -> recapTitle(period).uppercase(Locale.ENGLISH)
            is RecapPeriod.Year -> "YEAR IN FOCUS · ${period.year}"
        },
        title = when (period) {
            is RecapPeriod.Week -> "My week in focus"
            is RecapPeriod.Month -> "My month in focus"
            is RecapPeriod.Year -> "My year in focus"
        },
        cells = summaryCells(recap, zone),
    )
    return cards
}

/**
 * A study group's week (step 19): "STUDY GROUP · 6 MEMBERS" / "Night Owls" / "42h 30m" / "of 60h
 * together", the bar, "You · 8h 30m" / "Everyone else · 34h 00m", the user's place and the goal.
 * No other member's name: the card can be shared outside Stoic.
 */
fun groupCard(week: GroupWeek, corner: String, inProgress: Boolean): RecapCard.Group {
    val total = week.totalSeconds
    val mine = week.mySeconds.coerceAtMost(total)
    val goal = week.goalHours * 3600L
    val members = week.memberCount
    val filled = when {
        goal > 0 -> (total.toFloat() / goal).coerceIn(0f, 1f)
        total > 0 -> 1f
        else -> 0f
    }
    val myPart = when {
        goal > 0 -> mine.toFloat() / goal
        total > 0 -> mine.toFloat() / total
        else -> 0f
    }.coerceIn(0f, filled)
    val rows = mutableListOf<Pair<String, String>>()
    if (members > 1 && mine > 0) rows += "Your place" to "${ordinal(week.myRank)} of $members"
    if (goal > 0) {
        rows += "Goal" to when {
            total >= goal -> "Reached"
            inProgress -> "${formatStudyTime(goal - total)} to go"
            else -> "${formatStudyTime(goal - total)} short"
        }
    }
    return RecapCard.Group(
        corner = corner,
        overline = "STUDY GROUP · ${count(members, "MEMBER", "MEMBERS")}",
        name = week.groupName,
        total = recapTotal(total),
        line = if (goal > 0) "of ${week.goalHours}h together" else "together",
        filled = filled,
        mine = myPart,
        legend = listOf("You · ${formatStudyTime(mine)}") + if (members > 1) listOf("Everyone else · ${formatStudyTime(total - mine)}") else emptyList(),
        rows = rows,
    )
}

/** The total, the sessions, how it compares, and a bar per day (a month) or per month (a year). */
private fun totalCard(recap: Recap, corner: String): RecapCard.Total {
    val dayNote = recap.bestDay?.let { "Best day · ${WEEKDAY_DAY.format(it.date)} · ${formatStudyTime(it.seconds)}" }
    val comparison = recap.changePercent?.let { recapChange(it, recap.period.previous) }
    val line = sessionsLine(recap.sessions, recap.totalSeconds)
    return when (val period = recap.period) {
        is RecapPeriod.Week -> RecapCard.Total(
            corner = corner,
            total = recapTotal(recap.totalSeconds),
            line = line,
            comparison = comparison,
            bars = recap.daily,
            barLabels = WEEKDAY_LETTERS,
            best = recap.bestDay?.let { ChronoUnit.DAYS.between(period.first, it.date).toInt() },
            note = dayNote,
        )
        is RecapPeriod.Month -> RecapCard.Total(
            corner = corner,
            total = recapTotal(recap.totalSeconds),
            line = line,
            comparison = comparison,
            bars = recap.daily,
            // Under the 1st, 8th, 15th, 22nd and 29th, like Productivity's month.
            barLabels = recap.daily.indices.map { if (it % 7 == 0) "${it + 1}" else "" },
            best = recap.bestDay?.let { ChronoUnit.DAYS.between(period.first, it.date).toInt() },
            note = dayNote,
        )
        is RecapPeriod.Year -> RecapCard.Total(
            corner = corner,
            total = recapTotal(recap.totalSeconds),
            line = line,
            comparison = comparison,
            bars = recap.monthly,
            barLabels = MONTH_LETTERS,
            best = recap.bestMonth?.let { it.month.monthValue - 1 },
            // The best month once there are two to choose from; before that, the best day.
            note = recap.bestMonth?.takeIf { recap.monthsWithFocus >= 2 }
                ?.let { "Best month · ${MONTH.format(it.month)} · ${recapTotal(it.seconds)}" } ?: dayNote,
        )
    }
}

/** Each day's colour step (quarters of the busiest day, as the T8 heatmap), or [DayGrid.FUTURE]. */
private fun dayGrid(recap: Recap): DayGrid {
    val period = recap.period
    val most = recap.daily.maxOrNull() ?: 0L
    val levels = recap.daily.mapIndexed { i, seconds ->
        if (period.first.plusDays(i.toLong()) > recap.through) DayGrid.FUTURE else FocusHeatmapCalculator.level(seconds, most)
    }
    return when (period) {
        is RecapPeriod.Week -> DayGrid.Week(levels, dates = (0..6).map { period.first.plusDays(it.toLong()).dayOfMonth })
        is RecapPeriod.Month -> DayGrid.Calendar(offset = period.first.dayOfWeek.value - 1, levels = levels)
        is RecapPeriod.Year -> {
            var start = 0
            DayGrid.Year((1..12).map { m ->
                val days = period.first.withMonth(m).lengthOfMonth()
                levels.subList(start, start + days).also { start += days }
            })
        }
    }
}

/** "Sundays" · "11 pm–12 am" over the weekday × hour grid; null when there is too little to say. */
private fun focusBest(recap: Recap, corner: String): RecapCard.FocusBest? {
    val map = recap.heatmap
    val day = map.bestDay ?: return null
    val hour = map.bestHour ?: return null
    if (map.maxSeconds < FocusHeatmapCalculator.MIN_SECONDS) return null
    return RecapCard.FocusBest(
        corner = corner,
        day = weekdays(day),
        window = hourWindow(hour, map.bestHours),
        levels = map.seconds.map { FocusHeatmapCalculator.level(it, map.maxSeconds) },
    )
}

/** The summary card's six numbers. */
private fun summaryCells(recap: Recap, zone: ZoneId): List<SummaryCell> {
    val cells = mutableListOf(
        SummaryCell("TOTAL FOCUS", recapTotal(recap.totalSeconds)),
        SummaryCell("SESSIONS", recap.sessions.toString()),
        SummaryCell("FOCUS DAYS", recap.activeDays.toString()),
        // A week is too short for a streak to say much; its best day does (step 19).
        if (recap.period is RecapPeriod.Week) {
            SummaryCell("BEST DAY", recap.bestDay?.date?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.ENGLISH) ?: "–", recap.bestDay?.let { formatStudyTime(it.seconds) })
        } else {
            SummaryCell("LONGEST STREAK", count(recap.longestStreak?.days ?: 0, "day", "days"))
        },
    )
    recap.categories.firstOrNull()?.let { (name, seconds) -> cells += SummaryCell("TOP CATEGORY", categoryName(name), formatStudyTime(seconds)) }
    val map = recap.heatmap
    val day = map.bestDay
    val hour = map.bestHour
    cells += if (day != null && hour != null && map.maxSeconds >= FocusHeatmapCalculator.MIN_SECONDS) {
        SummaryCell("BEST TIME", weekdays(day), hourWindow(hour, map.bestHours))
    } else {
        SummaryCell("LONGEST SESSION", formatStudyTime(recap.longestSession?.creditedSeconds ?: 0), recap.longestSession?.let { SessionTitler.title(it, zone) })
    }
    return cells
}

/**
 * The totals sticker (T9): "YEAR IN FOCUS · 2026" / "1,392 hours" / "312 sessions · 41-day streak"
 * ("14 days of focus" without a streak of two days), over a bar per day or month.
 */
fun totalsSticker(recap: Recap): StickerContent {
    val period = recap.period
    val streak = recap.longestStreak?.days ?: 0
    val line = listOf(
        count(recap.sessions, "session", "sessions"),
        if (streak >= 2) "$streak-day streak" else count(recap.activeDays, "day of focus", "days of focus"),
    ).joinToString(" · ")
    return StickerContent(
        title = recapTitle(period),
        focusTime = recapTotal(recap.totalSeconds),
        category = recap.categories.firstOrNull()?.first?.let(::categoryName).orEmpty(),
        dateLabel = recapCorner(period),
        streakDays = streak,
        totals = TotalsSticker(
            label = when (period) {
                is RecapPeriod.Week, is RecapPeriod.Month -> recapTitle(period)
                is RecapPeriod.Year -> "Year in Focus · ${period.year}"
            },
            total = recapTotal(recap.totalSeconds),
            line = line,
            bars = if (period is RecapPeriod.Year) recap.monthly else recap.daily,
            best = if (period is RecapPeriod.Year) recap.bestMonth?.let { it.month.monthValue - 1 }
            else recap.bestDay?.let { ChronoUnit.DAYS.between(period.first, it.date).toInt() },
        ),
    )
}

/** Gallery and shared file names: "stoic_week_2026_12_21_2.png", "stoic_recap_2026_12_3.png", "stoic_year_2026_sticker.mp4". */
fun recapFileName(period: RecapPeriod, part: String, extension: String): String {
    val stem = when (period) {
        is RecapPeriod.Week -> String.format(Locale.ENGLISH, "stoic_week_%d_%02d_%02d", period.monday.year, period.monday.monthValue, period.monday.dayOfMonth)
        is RecapPeriod.Month -> String.format(Locale.ENGLISH, "stoic_recap_%d_%02d", period.month.year, period.month.monthValue)
        is RecapPeriod.Year -> "stoic_year_${period.year}"
    }
    return "${stem}_$part.$extension"
}

/** A row in the list of recaps: "5 sessions", plus " · so far" while it is still going. */
fun recapRowDetail(totals: RecapTotals): String =
    count(totals.sessions, "session", "sessions") + if (totals.inProgress) " · so far" else ""

/**
 * Profile's link to the recaps: a new weekly wrap ([freshWrap], from Sunday 6 pm through Monday,
 * step 19), else the Year in Focus once December has come, else the newest month.
 */
fun recapsLinkSubtitle(periods: List<RecapPeriod>, today: LocalDate, freshWrap: Boolean = false): String {
    val thisYear = periods.firstOrNull { it is RecapPeriod.Year && it.year == today.year }
    val newestMonth = periods.firstOrNull { it is RecapPeriod.Month } as? RecapPeriod.Month
    return when {
        freshWrap -> "Your week in focus is ready"
        thisYear != null -> "Your Year in Focus ${today.year} is ready"
        newestMonth != null && newestMonth.month.year == today.year && newestMonth.month.monthValue == today.monthValue ->
            "${MONTH.format(newestMonth.month)} so far, as story cards to share"
        newestMonth != null -> "${recapTitle(newestMonth)}, as story cards to share"
        else -> "Your months and years as story cards"
    }
}

/** What a card says, for TalkBack (the card itself is a drawing). */
fun describeCard(card: RecapCard): String = when (card) {
    is RecapCard.Cover -> "${card.title}. ${card.span}. ${card.total}."
    is RecapCard.Total -> listOfNotNull("Total focus ${card.total}", card.line, card.comparison, card.note).joinToString(". ")
    is RecapCard.LongestSession -> "Your longest session: ${card.time}. ${card.title}. ${card.line}"
    is RecapCard.TopCategory -> "Most of your focus went to ${card.name}. ${card.line}"
    is RecapCard.Trophies -> (listOf(card.title) + card.badges.map { it.second } + card.records.map { "${it.first} ${it.second}" }).joinToString(". ")
    is RecapCard.FocusDays -> listOfNotNull("${card.days} of focus ${card.line}", card.streak).joinToString(". ")
    is RecapCard.FocusBest -> "You focus best on ${card.day}, ${card.window}"
    is RecapCard.Group -> (listOf("${card.name}: ${card.total} ${card.line}") + card.legend + card.rows.map { "${it.first} ${it.second}" }).joinToString(". ")
    is RecapCard.Summary -> (listOf(card.title) + card.cells.map { listOfNotNull(it.label.lowercase(Locale.ENGLISH), it.value, it.sub).joinToString(" ") }).joinToString(". ")
}
