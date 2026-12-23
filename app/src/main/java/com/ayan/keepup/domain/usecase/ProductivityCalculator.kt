package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.math.roundToInt

/** The three ranges of the Productivity screen (Figma's Week / Month / All time chips). */
enum class ProductivityRange { WEEK, MONTH, ALL_TIME }

/**
 * Everything the Productivity screen shows for one range, worked out from the counted
 * sessions. Time is put on calendar days with [DailyCredit] (a session over midnight is split).
 */
data class ProductivitySummary(
    val range: ProductivityRange,
    /** First and last day of the range (the whole week / month); all time: first session's day … today. */
    val firstDay: LocalDate,
    val lastDay: LocalDate,
    val totalSeconds: Long,
    /**
     * This range so far vs the previous one over the same span, in percent (+18 = 18% more).
     * Null for All time, with no history before this range, or when the previous span was empty.
     */
    val changePercent: Int?,
    /** The chart: 7 days, the days of the month, or the last 6 months. */
    val bars: List<ProductivityBar>,
    /** Days in the range (up to today) with at least a minute of focus. */
    val activeDays: Int,
    /** Sessions started in the range. */
    val sessions: Int,
    /** Days in a row up to today (or yesterday), as everywhere in the app. */
    val currentStreak: Int,
    val todaySeconds: Long,
    /** Time per category in the range, most first (only categories with time). */
    val categories: List<Pair<String, Long>>,
    /** The day cells under "Activity": the week's 7 days or the whole month; null for All time. */
    val activity: List<ActivityDay>?,
    /** The day with the most focus in the range (all time: ever); null when nothing yet. */
    val bestDay: ActivityDay?,
)

/** One bar: a day (Week, Month) or a month (All time). [future] bars are drawn empty. */
data class ProductivityBar(val start: LocalDate, val seconds: Long, val future: Boolean)

data class ActivityDay(val date: LocalDate, val seconds: Long, val isToday: Boolean, val future: Boolean)

class ProductivityCalculator @Inject constructor(private val streaks: StreakCalculator) {

    fun summarize(
        sessions: List<ProductivitySession>,
        range: ProductivityRange,
        today: LocalDate,
        zone: ZoneId,
        /** Days a streak freeze was used on (T7): they keep the streak going. */
        frozen: Set<LocalDate> = emptySet(),
    ): ProductivitySummary {
        val byDay = DailyCredit.byDay(sessions, zone)
        fun on(day: LocalDate) = byDay[day] ?: 0L
        fun sumDays(from: LocalDate, to: LocalDate) = byDay.entries.sumOf { (d, s) -> if (d in from..to) s else 0L }
        fun startDay(s: ProductivitySession) = Instant.ofEpochMilli(s.startTimeMillis).atZone(zone).toLocalDate()

        val firstDay: LocalDate
        val lastDay: LocalDate
        var previousSpanSeconds: Long? = null
        val bars: List<ProductivityBar>
        when (range) {
            ProductivityRange.WEEK -> {
                firstDay = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                lastDay = firstDay.plusDays(6)
                // Same span last week: Monday up to the same weekday as today.
                previousSpanSeconds = sumDays(firstDay.minusWeeks(1), today.minusWeeks(1))
                bars = (0L..6L).map { i -> firstDay.plusDays(i).let { ProductivityBar(it, on(it), it > today) } }
            }
            ProductivityRange.MONTH -> {
                val month = YearMonth.from(today)
                firstDay = month.atDay(1)
                lastDay = month.atEndOfMonth()
                // Same span last month: the 1st up to today's date (or the shorter month's end).
                val previous = month.minusMonths(1)
                val previousEnd = previous.atDay(minOf(today.dayOfMonth, previous.lengthOfMonth()))
                previousSpanSeconds = sumDays(previous.atDay(1), previousEnd)
                bars = (1..month.lengthOfMonth()).map { d -> month.atDay(d).let { ProductivityBar(it, on(it), it > today) } }
            }
            ProductivityRange.ALL_TIME -> {
                firstDay = sessions.minOfOrNull(::startDay)?.coerceAtMost(today) ?: today
                lastDay = today
                val thisMonth = YearMonth.from(today)
                bars = (ALL_TIME_MONTHS - 1 downTo 0).map { back ->
                    val month = thisMonth.minusMonths(back.toLong())
                    ProductivityBar(month.atDay(1), sumDays(month.atDay(1), month.atEndOfMonth()), future = false)
                }
            }
        }

        val countedTo = minOf(lastDay, today)
        val total = if (range == ProductivityRange.ALL_TIME) sessions.sumOf { it.creditedSeconds } else sumDays(firstDay, countedTo)
        val hasEarlierHistory = byDay.keys.any { it < firstDay }
        val change = previousSpanSeconds
            ?.takeIf { hasEarlierHistory && it > 0 }
            ?.let { previous -> ((total - previous) * 100.0 / previous).roundToInt() }

        val categories = mutableMapOf<String, Long>()
        sessions.forEach { s ->
            DailyCredit.split(s, zone).forEach { (day, seconds) ->
                if (day in firstDay..countedTo) categories.merge(s.subject, seconds, Long::plus)
            }
        }

        val days = generateSequence(firstDay) { it.plusDays(1) }.takeWhile { it <= lastDay }
            .map { ActivityDay(it, on(it), isToday = it == today, future = it > today) }
            .toList()
        val bestDay = days.filter { !it.future && it.seconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
            .maxWithOrNull(compareBy<ActivityDay> { it.seconds }.thenBy { it.date })

        return ProductivitySummary(
            range = range,
            firstDay = firstDay,
            lastDay = lastDay,
            totalSeconds = total,
            changePercent = change,
            bars = bars,
            activeDays = days.count { !it.future && it.seconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY },
            sessions = sessions.count { startDay(it) in firstDay..countedTo },
            currentStreak = streaks.currentStreak(byDay, today, frozen),
            todaySeconds = on(today),
            categories = categories.filterValues { it > 0 }.toList().sortedByDescending { it.second },
            activity = if (range == ProductivityRange.ALL_TIME) null else days,
            bestDay = bestDay,
        )
    }

    companion object {
        /** All time shows this many months in its chart (ending with the current one). */
        const val ALL_TIME_MONTHS = 6

        /**
         * Colour step of an activity day, 0 (none) … 4 (most), from Figma's example week:
         * under 3 h, under 4.5 h, under 6 h, 6 h or more. Under a minute counts as none.
         */
        fun activityLevel(seconds: Long): Int = when {
            seconds < StreakCalculator.MIN_SECONDS_FOR_A_DAY -> 0
            seconds < 3 * 3_600 -> 1
            seconds < 4 * 3_600 + 1_800 -> 2
            seconds < 6 * 3_600 -> 3
            else -> 4
        }
    }
}
