package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/**
 * "When you focus best" (Phase 4 T8): focus time per weekday and hour of the day.
 * [seconds] has 7 × 24 entries, Monday first: `seconds[day * 24 + hour]` (day 0 = Monday).
 */
data class FocusHeatmap(
    val seconds: List<Long>,
    /** The weekday with the most focus; null when there is none. */
    val bestDay: DayOfWeek?,
    /**
     * First hour of the window (any weekday) with the most focus; it may run past midnight. The
     * window is [FocusHeatmapCalculator.WINDOW_HOURS] long, or 1 when its second hour has no focus.
     */
    val bestHour: Int?,
    val bestHours: Int = 0,
) {
    val totalSeconds: Long get() = seconds.sum()
    val maxSeconds: Long get() = seconds.maxOrNull() ?: 0L

    fun at(day: DayOfWeek, hour: Int): Long = seconds[(day.value - 1) * HOURS + hour]

    companion object {
        const val HOURS = 24
        const val CELLS = 7 * HOURS
    }
}

object FocusHeatmapCalculator {
    /** The best time is a window this many hours long ("5–7 pm"). */
    const val WINDOW_HOURS = 2

    /** A cell with less than this stays empty, like an Activity day under a minute. */
    const val MIN_SECONDS = 60L

    /**
     * Focus in the days [from]..[to]. A session's credited time is spread over the clock hours it
     * ran through, in proportion to its wall-clock time in each (as [DailyCredit] does for days).
     */
    fun of(sessions: List<ProductivitySession>, from: LocalDate, to: LocalDate, zone: ZoneId): FocusHeatmap {
        val cells = LongArray(FocusHeatmap.CELLS)
        sessions.forEach { session ->
            split(session, zone).forEach { (hourStart, seconds) ->
                val time = Instant.ofEpochMilli(hourStart).atZone(zone)
                if (time.toLocalDate() in from..to) {
                    cells[(time.dayOfWeek.value - 1) * FocusHeatmap.HOURS + time.hour] += seconds
                }
            }
        }
        val list = cells.toList()
        if (list.all { it == 0L }) return FocusHeatmap(list, null, null)

        // Ties keep the earlier weekday.
        val bestDay = DayOfWeek.entries.maxBy { day -> (0 until FocusHeatmap.HOURS).sumOf { list[(day.value - 1) * FocusHeatmap.HOURS + it] } }
        // Only cells that show on the grid (a minute or more), so the words match what is drawn.
        val byHour = (0 until FocusHeatmap.HOURS).map { hour ->
            (0 until 7).sumOf { day -> list[day * FocusHeatmap.HOURS + hour].takeIf { it >= MIN_SECONDS } ?: 0L }
        }
        fun window(start: Int) = (0 until WINDOW_HOURS).sumOf { byHour[(start + it) % FocusHeatmap.HOURS] }
        // The most focus; on a tie the window that starts with more focus (a lone 5–6 pm session is
        // "5–7 pm", not "4–6 pm"), then the earlier one.
        val bestHour = (0 until FocusHeatmap.HOURS).maxWith(compareBy<Int>({ window(it) }, { byHour[it] }))
        val secondHour = byHour[(bestHour + 1) % FocusHeatmap.HOURS]
        return FocusHeatmap(list, bestDay, bestHour, if (secondHour >= MIN_SECONDS) WINDOW_HOURS else 1)
    }

    /**
     * Credited seconds per clock hour (keyed by the hour's start in epoch millis) for one session.
     * The last hour takes whatever rounding left over, so the parts add up exactly.
     */
    fun split(session: ProductivitySession, zone: ZoneId): Map<Long, Long> {
        val credited = session.creditedSeconds
        if (credited <= 0) return emptyMap()
        val start = session.startTimeMillis
        val firstHour = Instant.ofEpochMilli(start).atZone(zone).truncatedTo(ChronoUnit.HOURS)
        val end = session.endTimeMillis
        if (end == null || end <= start) return mapOf(firstHour.toInstant().toEpochMilli() to credited)

        val span = end - start
        val result = linkedMapOf<Long, Long>()
        var given = 0L
        var hour = firstHour
        while (true) {
            val hourStart = hour.toInstant().toEpochMilli()
            val next = hour.plusHours(1)
            val nextStart = next.toInstant().toEpochMilli()
            val last = nextStart >= end
            val part = if (last) credited - given else credited * (minOf(end, nextStart) - maxOf(start, hourStart)) / span
            if (part > 0) result[hourStart] = (result[hourStart] ?: 0L) + part
            given += part
            if (last) break
            hour = next
        }
        return result
    }

    /** 0 = under a minute … 4 = close to the busiest cell (the Activity colour steps). */
    fun level(seconds: Long, maxSeconds: Long): Int {
        if (seconds < MIN_SECONDS || maxSeconds <= 0) return 0
        return ceil(4.0 * seconds / maxSeconds).toInt().coerceIn(1, 4)
    }
}
