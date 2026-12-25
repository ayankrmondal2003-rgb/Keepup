package com.ayan.keepup.feature.progress

import com.ayan.keepup.core.designsystem.component.stoic.CalendarDay
import com.ayan.keepup.core.designsystem.component.stoic.TubeData
import com.ayan.keepup.core.util.formatGoal
import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.usecase.FocusHeatmap
import com.ayan.keepup.domain.usecase.FocusHeatmapCalculator
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.ProductivitySummary
import com.ayan.keepup.feature.profile.streakTitle
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** The settings Progress shows: the daily goal (a full tube), the Profile name's letter, the stored timer. */
data class ProgressPrefs(
    val dailyGoalMinutes: Int,
    val displayName: String? = null,
    val timer: TimerSettings = TimerSettings(),
)

/** What the Progress tab draws (Momentum `01_Progress`), as ready-made strings. */
data class ProductivityUi(
    val range: ProductivityRange,
    /** "Saturday, Dec 19" above the headline. */
    val dateLine: String,
    /** The streak pill: "6-day streak" or "No streak yet". */
    val streak: String,
    /** The first letter of the Profile name for the picture; null = a person icon. */
    val initial: String?,
    /** The start card's timer: "Pomodoro · 4 × 25 min". */
    val timerLine: String,
    val today: TodayUi,
    /** Top right of "Focus time": "Dec 14–20", "December", "2026". */
    val rangeLabel: String,
    val total: String,
    /** Under the total: "18% more than last week" or "Since September 14"; null = nothing to say. */
    val totalNote: String?,
    /** [totalNote] is a rise (it gets the rising line). */
    val totalRising: Boolean,
    val chart: FocusChartUi,
    /** Three tiles: "6" / "Active days", "13" / "Sessions", "6 days" / "Streak" (Month: "Per active day"). */
    val metrics: List<Pair<String, String>>,
    /** Month only: the calendar under "Activity". */
    val calendar: CalendarUi?,
    /** All time only: the best day ever. */
    val bestDay: BestDayUi?,
    /** Time per category in the range, most first. */
    val categories: List<CategoryUi>,
    /** The user's goals for the current week / month / year (T7), whatever range is picked. */
    val goals: List<GoalRowUi> = emptyList(),
    /** "When you focus best" for the picked range (T8); null when it has no focus yet. */
    val heatmap: HeatmapUi? = null,
)

/** The Today card: "4h 10m" of "6h", "69%", its tube and the pill ("1h 50m to go" / "Daily goal reached"). */
data class TodayUi(val done: String, val goal: String, val percent: String, val fraction: Float, val pill: String)

/**
 * The Focus time chart: [tubes] (7 days, a month's days or 6 months), the one picked at first
 * (the best; null when nothing has focus yet), the key under it, TalkBack's sentence, and for a
 * month the day numbers shown under it.
 */
data class FocusChartUi(
    val tubes: List<TubeData>,
    val picked: Int?,
    val key: String,
    val description: String,
    val monthLabels: List<Pair<Int, String>> = emptyList(),
)

/** Month's "Activity": the calendar's days, where the 1st sits (0 = Monday) and "15 of 19 days". */
data class CalendarUi(val days: List<CalendarDay>, val firstColumn: Int, val summary: String)

/** All time's "Best day": "Friday, Dec 18" and "6h 40m". */
data class BestDayUi(val date: String, val time: String)

/** One category: its name, "9h 40m" and the seconds (the bar's share). */
data class CategoryUi(val name: String, val time: String, val seconds: Long)

/** The new weekly wrap on Progress (step 19): "Your week in focus" / "12h 30m of focus · see your story cards". */
data class WrapOfferUi(val week: Int, val title: String, val subtitle: String)

/**
 * The weekday × hour grid: 168 levels 0..4 (Monday first), the best weekday ("Fridays") and hours
 * ("7–9 pm") for the line above it, and the whole sentence for TalkBack.
 */
data class HeatmapUi(val levels: List<Int>, val day: String, val window: String, val caption: String)

fun ProductivitySummary.toUi(today: LocalDate, prefs: ProgressPrefs): ProductivityUi {
    val goalSeconds = prefs.dailyGoalMinutes.coerceAtLeast(1) * 60L
    val anyFocus = totalSeconds > 0 || sessions > 0
    return ProductivityUi(
        range = range,
        dateLine = todayLine(today),
        streak = streakTitle(currentStreak),
        initial = prefs.displayName?.trim()?.firstOrNull()?.uppercaseChar()?.toString(),
        timerLine = timerLine(prefs.timer),
        today = todayUi(todaySeconds, prefs.dailyGoalMinutes),
        rangeLabel = when (range) {
            ProductivityRange.ALL_TIME -> chartYears(bars.first().start, bars.last().start)
            else -> rangeLabel(range, firstDay, lastDay, today)
        },
        total = formatStudyTime(totalSeconds),
        totalNote = when {
            range == ProductivityRange.ALL_TIME -> if (anyFocus) sinceText(firstDay, today) else null
            else -> changePercent?.let { changeText(it, range) }
        },
        totalRising = range != ProductivityRange.ALL_TIME && (changePercent ?: 0) > 0,
        chart = when (range) {
            ProductivityRange.WEEK -> weekChart(goalSeconds, prefs.dailyGoalMinutes, today)
            ProductivityRange.MONTH -> monthChart(goalSeconds, prefs.dailyGoalMinutes)
            ProductivityRange.ALL_TIME -> allTimeChart(today)
        },
        metrics = listOf(
            activeDays.toString() to "Active days",
            sessions.toString() to "Sessions",
            if (range == ProductivityRange.MONTH) perActiveDay(totalSeconds, activeDays) to "Per active day"
            else daysText(currentStreak) to "Streak",
        ),
        calendar = if (range == ProductivityRange.MONTH) activity?.let { days ->
            CalendarUi(
                days = days.map { day ->
                    CalendarDay(
                        label = day.date.dayOfMonth.toString(),
                        level = ProductivityCalculator.activityLevel(day.seconds),
                        isToday = day.isToday,
                        future = day.future,
                    )
                },
                firstColumn = firstDay.dayOfWeek.value - 1,
                summary = activeDaysOf(activeDays, days.count { !it.future }),
            )
        } else null,
        bestDay = if (range == ProductivityRange.ALL_TIME) bestDay?.let { BestDayUi(bestDayDate(it.date, today), formatStudyTime(it.seconds)) } else null,
        categories = categories.map { (name, seconds) -> CategoryUi(name, formatStudyTime(seconds), seconds) },
    )
}

/** The Today card's numbers: the tube is full at the daily goal; past it, the percent keeps counting. */
fun todayUi(todaySeconds: Long, dailyGoalMinutes: Int): TodayUi {
    val goalSeconds = dailyGoalMinutes.coerceAtLeast(1) * 60L
    val fraction = todaySeconds.toFloat() / goalSeconds
    return TodayUi(
        done = formatStudyTime(todaySeconds),
        goal = formatGoal(dailyGoalMinutes),
        percent = "${(fraction * 100).roundToInt()}%",
        fraction = fraction.coerceIn(0f, 1f),
        pill = if (todaySeconds >= goalSeconds) "Daily goal reached" else "${formatStudyTime(goalSeconds - todaySeconds)} to go",
    )
}

/** The index of the bar with the most focus, or null when none has any. */
private fun ProductivitySummary.bestIndex(): Int? =
    bars.withIndex().filter { it.value.seconds > 0 }.maxByOrNull { it.value.seconds }?.index

/** The week: a full tube is the daily goal (more also reads full); today has the white letter. */
private fun ProductivitySummary.weekChart(goalSeconds: Long, goalMinutes: Int, today: LocalDate): FocusChartUi {
    val best = bestIndex()
    val tubes = bars.mapIndexed { i, bar ->
        val day = bar.start.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        TubeData(
            fraction = bar.seconds.toFloat() / goalSeconds,
            bubble = formatStudyTime(bar.seconds),
            description = if (bar.future) "$day, still to come" else "$day, ${formatStudyTime(bar.seconds)}",
            label = weekdayLetter(bar.start.dayOfWeek),
            best = i == best,
            current = bar.start == today,
            dashed = bar.future,
            pickable = !bar.future,
        )
    }
    val description = best?.let {
        "Focus each day this week. Most on ${bars[it].start.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}: ${formatStudyTime(bars[it].seconds)}."
    } ?: "No focus this week yet."
    return FocusChartUi(tubes, best, dailyGoalKey(goalMinutes), description)
}

/** The month: one thin bar a day, against the daily goal; the bubble names the day. */
private fun ProductivitySummary.monthChart(goalSeconds: Long, goalMinutes: Int): FocusChartUi {
    val best = bestIndex()
    val tubes = bars.mapIndexed { i, bar ->
        val day = "${bar.start.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${bar.start.dayOfMonth}"
        TubeData(
            fraction = bar.seconds.toFloat() / goalSeconds,
            bubble = monthBubble(bar.start, bar.seconds),
            description = if (bar.future) "$day, still to come" else "$day, ${formatStudyTime(bar.seconds)}",
            best = i == best,
            dashed = bar.future,
            pickable = !bar.future,
        )
    }
    val month = firstDay.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val description = best?.let {
        "Focus each day in $month. Most on ${bars[it].start.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${bars[it].start.dayOfMonth}: ${formatStudyTime(bars[it].seconds)}."
    } ?: "No focus in $month yet."
    // Every 7th day (1, 8, 15, 22, 29), as in the drawing.
    val labels = bars.indices.filter { it % 7 == 0 }.map { it to bars[it].start.dayOfMonth.toString() }
    return FocusChartUi(tubes, best, dailyGoalKey(goalMinutes), description, labels)
}

/** All time: the last 6 months, the best month is a full tube; months without focus are dashed. */
private fun ProductivitySummary.allTimeChart(today: LocalDate): FocusChartUi {
    val best = bestIndex()
    val most = bars.maxOfOrNull { it.seconds }?.coerceAtLeast(1) ?: 1
    val thisMonth = YearMonth.from(today)
    val tubes = bars.mapIndexed { i, bar ->
        val month = bar.start.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        TubeData(
            fraction = bar.seconds.toFloat() / most,
            bubble = formatStudyTime(bar.seconds),
            description = "$month, ${formatStudyTime(bar.seconds)}",
            label = monthLabel(bar.start),
            best = i == best,
            current = YearMonth.from(bar.start) == thisMonth,
            dashed = bar.seconds == 0L,
        )
    }
    val description = best?.let {
        "Focus each month. Most in ${bars[it].start.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}: ${formatStudyTime(bars[it].seconds)}."
    } ?: "No focus yet."
    return FocusChartUi(tubes, best, "The full tube is your best month.", description)
}

/** "A full tube is your 6h daily goal. Tap a day to see it." */
fun dailyGoalKey(goalMinutes: Int): String = "A full tube is your ${formatGoal(goalMinutes)} daily goal. Tap a day to see it."

/** Null when nothing reaches a minute in any cell (the grid would be blank). */
fun FocusHeatmap.toUi(): HeatmapUi? {
    val day = bestDay ?: return null
    val hour = bestHour ?: return null
    val max = maxSeconds
    if (max < FocusHeatmapCalculator.MIN_SECONDS) return null
    return HeatmapUi(
        levels = seconds.map { FocusHeatmapCalculator.level(it, max) },
        day = weekdayPlural(day),
        window = hourWindow(hour, bestHours),
        caption = heatmapCaption(day, hour, bestHours),
    )
}
