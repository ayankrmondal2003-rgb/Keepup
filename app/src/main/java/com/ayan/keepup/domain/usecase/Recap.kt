package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Which days a recap covers: a calendar month or a whole year ("Year in Focus", Phase 4 T9), or a
 * Monday-to-Sunday week (the weekly wrap, Part C step 19).
 */
sealed interface RecapPeriod {
    val first: LocalDate
    val last: LocalDate

    /** The week, month or year before this one, to compare with. */
    val previous: RecapPeriod

    /** [monday] must be a Monday (as `GroupWeeks.monday` gives it). */
    data class Week(val monday: LocalDate) : RecapPeriod {
        override val first: LocalDate get() = monday
        override val last: LocalDate get() = monday.plusDays(6)
        override val previous: RecapPeriod get() = Week(monday.minusDays(7))
    }

    data class Month(val month: YearMonth) : RecapPeriod {
        override val first: LocalDate get() = month.atDay(1)
        override val last: LocalDate get() = month.atEndOfMonth()
        override val previous: RecapPeriod get() = Month(month.minusMonths(1))
    }

    data class Year(val year: Int) : RecapPeriod {
        override val first: LocalDate get() = LocalDate.of(year, 1, 1)
        override val last: LocalDate get() = LocalDate.of(year, 12, 31)
        override val previous: RecapPeriod get() = Year(year - 1)
    }
}

/** A year's month and its focus (a Year in Focus's best month). */
data class MonthTotal(val month: YearMonth, val seconds: Long)

/** Days of focus in a row, from [first] to [last] (streak freezes bridge, as everywhere). */
data class StreakRun(val days: Int, val first: LocalDate, val last: LocalDate)

/** A recap's total and sessions alone, for the list of recaps. [inProgress]: today is one of its days. */
data class RecapTotals(val totalSeconds: Long, val sessions: Int, val inProgress: Boolean)

/** The numbers behind a monthly recap or a Year in Focus (T9), before they are put into words. */
data class Recap(
    val period: RecapPeriod,
    /** The last day counted: the period's last day, or today while it is still going. */
    val through: LocalDate,
    val totalSeconds: Long,
    /** Sessions started in the period. */
    val sessions: Int,
    /** Days with at least a minute of focus. */
    val activeDays: Int,
    /** Focus per day, the period's first day to its last (days after [through] are 0). */
    val daily: List<Long>,
    /** A year's focus per month, January first (12 values); empty for a month. */
    val monthly: List<Long>,
    /** The day with the most focus (ties → the later day). */
    val bestDay: DayRecord?,
    /** A year's month with the most focus (ties → the later one); null for a month. */
    val bestMonth: MonthTotal?,
    /** Focus per category in the period, most first. */
    val categories: List<Pair<String, Long>>,
    /** The longest session started in the period (ties → the earlier one). */
    val longestSession: ProductivitySession?,
    /** The longest run of focus days inside the period (ties → the earlier one). */
    val longestStreak: StreakRun?,
    /** When the focus happened, weekday × hour (T8). */
    val heatmap: FocusHeatmap,
    /** Change in % against the whole month or year before; null while this one is still going, or with nothing then. */
    val changePercent: Int?,
    /** Badges first reached in the period (from the trophy case, T6). */
    val badges: List<Badge>,
    /** Personal records still held as of the period's end that were set in it. */
    val records: List<RecordRow>,
    /**
     * True while today is one of the period's days ("so far"), its last day included: a weekly
     * wrap opens on Sunday evening and keeps counting until midnight (step 19).
     */
    val inProgress: Boolean,
) {
    /** How many of a year's months had at least a minute of focus. */
    val monthsWithFocus: Int get() = monthly.count { it >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
}

/**
 * Works out weekly wraps (step 19), monthly recaps and Years in Focus (Phase 4 T9) from the counted sessions. Days follow
 * [DailyCredit] (a session past midnight is split between the days), as Productivity does.
 */
class RecapCalculator @Inject constructor(
    private val records: RecordsCalculator,
    private val trophyCase: TrophyCase,
) {
    /**
     * The recaps there are, newest first: a Year in Focus for each year with focus once its December
     * has come (Strava's "Year in Sport" comes out in December too), then a monthly recap for each
     * month with focus, this one included ("so far"). Focus means a day with at least a minute.
     */
    fun available(history: List<ProductivitySession>, today: LocalDate, zone: ZoneId): List<RecapPeriod> {
        val months = DailyCredit.byDay(history, zone)
            .filter { (day, seconds) -> seconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY && day <= today }
            .keys.map(YearMonth::from).distinct().sortedDescending()
        val years = months.map { it.year }.distinct().filter { it < today.year || today.monthValue == DECEMBER }
        return years.map { RecapPeriod.Year(it) } + months.map { RecapPeriod.Month(it) }
    }

    /** Just the total and the sessions of [period] as of [today]; null as for [of]. */
    fun totals(history: List<ProductivitySession>, period: RecapPeriod, today: LocalDate, zone: ZoneId): RecapTotals? {
        if (period.first > today) return null
        val through = minOf(period.last, today)
        val inPeriod = DailyCredit.byDay(history, zone).filterKeys { it in period.first..through }
        if (inPeriod.values.none { it >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }) return null
        val sessions = history.count { Instant.ofEpochMilli(it.startTimeMillis).atZone(zone).toLocalDate() in period.first..through }
        return RecapTotals(inPeriod.values.sum(), sessions, inProgress = today <= period.last)
    }

    /** The recap of [period] as of [today]; null when it has no day with a minute of focus (or hasn't begun). */
    fun of(
        history: List<ProductivitySession>,
        period: RecapPeriod,
        today: LocalDate,
        zone: ZoneId,
        frozen: Set<LocalDate> = emptySet(),
    ): Recap? {
        if (period.first > today) return null
        val through = minOf(period.last, today)
        val byDay = DailyCredit.byDay(history, zone)
        val days = generateSequence(period.first) { it.plusDays(1) }.takeWhile { it <= period.last }.toList()
        val daily = days.map { if (it <= through) byDay[it] ?: 0L else 0L }
        val activeDays = daily.count { it >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
        if (activeDays == 0) return null

        fun startDay(s: ProductivitySession) = Instant.ofEpochMilli(s.startTimeMillis).atZone(zone).toLocalDate()
        val started = history.filter { startDay(it) in period.first..through }
        val total = daily.sum()

        val bestDay = days.zip(daily)
            .filter { it.second >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
            .maxWithOrNull(compareBy<Pair<LocalDate, Long>> { it.second }.thenBy { it.first })
            ?.let { DayRecord(it.first, it.second) }

        val year = period as? RecapPeriod.Year
        val monthly = if (year == null) emptyList() else (1..12).map { m -> days.zip(daily).filter { it.first.monthValue == m }.sumOf { it.second } }
        val bestMonth = if (year == null) null else monthly.withIndex()
            .filter { it.value >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
            .maxWithOrNull(compareBy<IndexedValue<Long>> { it.value }.thenBy { it.index })
            ?.let { MonthTotal(YearMonth.of(year.year, it.index + 1), it.value) }

        val categories = mutableMapOf<String, Long>()
        history.forEach { s ->
            DailyCredit.split(s, zone).forEach { (day, seconds) ->
                if (day in period.first..through) categories.merge(s.subject, seconds, Long::plus)
            }
        }

        val longest = started.filter { it.creditedSeconds > 0 }
            .maxWithOrNull(compareBy<ProductivitySession> { it.creditedSeconds }.thenByDescending { it.startTimeMillis })

        // Compared from the period's last day on, with the whole period before (a part would mislead).
        val change = if (through < period.last) null else {
            val before = period.previous
            val previous = byDay.entries.sumOf { (day, seconds) -> if (day in before.first..before.last) seconds else 0L }
            previous.takeIf { it > 0 }?.let { ((total - it) * 100.0 / it).roundToInt() }
        }

        // Badges and records as they stood at the period's end, so a later month can't take them away.
        val until = history.filter { startDay(it) <= through }
        val trophies = trophyCase.of(until, today, zone, frozen)
        val badges = trophies.badges.filter { b -> b.earnedAtMillis?.let { day(it, zone) in period.first..through } == true }
        val held = records.records(until, zone, frozen)
        fun sessionDay(id: Long?) = until.firstOrNull { it.id == id }?.let(::startDay)
        fun inPeriod(day: LocalDate?) = day != null && day in period.first..through
        fun weekInPeriod(monday: LocalDate?) = monday != null && monday <= through && monday.plusDays(6) >= period.first
        val setInPeriod = trophies.records.filter { row ->
            row.value != null && when (row.kind) {
                RecordKind.LONGEST_SESSION -> inPeriod(sessionDay(held.longestSession?.sessionId))
                RecordKind.BEST_DAY -> inPeriod(held.bestDay?.date)
                RecordKind.BEST_WEEK -> weekInPeriod(held.bestWeek?.date)
                RecordKind.EARLIEST_START -> inPeriod(sessionDay(held.earliestStart?.sessionId))
                RecordKind.MOST_SESSIONS_IN_WEEK -> weekInPeriod(held.mostSessionsInWeek?.weekStart)
                // The streak record has no date; the recap's own streak shows instead.
                RecordKind.LONGEST_STREAK -> false
            }
        }

        return Recap(
            period = period,
            through = through,
            totalSeconds = total,
            sessions = started.size,
            activeDays = activeDays,
            daily = daily,
            monthly = monthly,
            bestDay = bestDay,
            bestMonth = bestMonth,
            categories = categories.filterValues { it > 0 }.toList().sortedByDescending { it.second },
            longestSession = longest,
            longestStreak = longestRun(period.first, through, byDay, frozen),
            heatmap = FocusHeatmapCalculator.of(history, period.first, through, zone),
            changePercent = change,
            badges = badges,
            records = setInPeriod,
            inProgress = today <= period.last,
        )
    }

    /** The longest run of focus days from [from] to [through]; a frozen day bridges a gap but adds nothing. */
    private fun longestRun(from: LocalDate, through: LocalDate, byDay: Map<LocalDate, Long>, frozen: Set<LocalDate>): StreakRun? {
        var best: StreakRun? = null
        var count = 0
        var start: LocalDate? = null
        var day = from
        while (day <= through) {
            val focused = (byDay[day] ?: 0L) >= StreakCalculator.MIN_SECONDS_FOR_A_DAY
            when {
                focused -> {
                    if (start == null) start = day
                    count++
                    if (best == null || count > best.days) best = StreakRun(count, start, day)
                }
                start != null && day in frozen -> Unit // bridges the gap, adds nothing
                else -> {
                    start = null
                    count = 0
                }
            }
            day = day.plusDays(1)
        }
        return best
    }

    private fun day(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private companion object {
        const val DECEMBER = 12
    }
}
