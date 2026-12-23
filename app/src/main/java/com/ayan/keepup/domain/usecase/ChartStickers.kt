package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionBlocks
import com.ayan.keepup.domain.model.WeekBars
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

/** The numbers behind the chart stickers (Phase 4 T5), already formatted. */
object ChartStickers {
    /** Bars on the Focus chart, whatever the session's length (the ends are labelled with clock times). */
    const val BLOCK_COUNT = 12

    /** The Focus chart: [BLOCK_COUNT] equal blocks of the session's [spans]; null without a timeline. */
    fun sessionBlocks(spans: List<FocusSpan>, zone: ZoneId): SessionBlocks? {
        val real = spans.filter { it.durationMillis > 0 }
        if (real.isEmpty()) return null
        val start = real.first().startMillis
        val end = real.last().endMillis
        val focus = real.filter { it.kind == SpanKind.FOCUS }.sumOf { it.durationMillis }
        // Any pause at all keeps it under 100 %.
        val percent = (focus * 100.0 / (end - start)).roundToInt().let { if (focus < end - start) it.coerceAtMost(99) else it }
        val pauses = real.count { it.kind == SpanKind.PAUSE }
        val breaks = real.count { it.kind == SpanKind.BREAK }
        val summary = buildList {
            add("$percent% focused")
            if (pauses + breaks == 0) add("no pauses")
            if (pauses > 0) add(plural(pauses, "pause"))
            if (breaks > 0) add(plural(breaks, "break"))
        }.joinToString(" · ")
        return SessionBlocks(FocusLine.blocks(real, BLOCK_COUNT), clock(start, zone), clock(end, zone), summary)
    }

    /**
     * The Week chart: [day]'s week, Monday to Sunday, from [history] (the counted sessions up to and
     * including this one). Time crossing midnight is split as everywhere ([DailyCredit]); a day
     * counts as a focus day from a minute on, as on Productivity.
     */
    fun weekBars(history: List<ProductivitySession>, day: LocalDate, zone: ZoneId): WeekBars {
        val monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val byDay = DailyCredit.byDay(history, zone)
        val daily = List(7) { byDay[monday.plusDays(it.toLong())] ?: 0L }
        val focusDays = daily.count { it >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
        val sessions = history.count { startDay(it, zone) in monday..monday.plusDays(6) }
        return WeekBars(
            dailySeconds = daily,
            dayIndex = day.dayOfWeek.value - 1,
            mondayLabel = DATE.format(monday),
            total = formatStudyTime(daily.sum()),
            dayTotal = formatStudyTime(daily[day.dayOfWeek.value - 1]),
            summary = "${plural(focusDays, "day")} of focus · ${plural(sessions, "session")}",
        )
    }

    private fun startDay(session: ProductivitySession, zone: ZoneId) = Instant.ofEpochMilli(session.startTimeMillis).atZone(zone).toLocalDate()

    private fun plural(count: Int, word: String) = "$count ${if (count == 1) word else "${word}s"}"

    /** "9:12 pm". */
    private fun clock(millis: Long, zone: ZoneId) = CLOCK.format(Instant.ofEpochMilli(millis).atZone(zone)).lowercase(Locale.ENGLISH)

    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
    private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
}
