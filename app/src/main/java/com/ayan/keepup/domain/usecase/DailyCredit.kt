package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Which calendar day a session's credited time belongs to.
 *
 * Most sessions sit inside one day. One that crosses midnight (say 11:30 pm to 12:30 am)
 * has its credited time split between the days in proportion to how much of its
 * start-to-end span fell on each day. (Pauses aren't tracked per minute, so this is
 * the fairest split we can make; the total is always exactly [ProductivitySession.creditedSeconds].)
 */
object DailyCredit {

    /** Credited seconds per day for one session. Days with nothing are left out. */
    fun split(session: ProductivitySession, zone: ZoneId): Map<LocalDate, Long> {
        val credited = session.creditedSeconds
        if (credited <= 0) return emptyMap()
        val start = session.startTimeMillis
        val end = session.endTimeMillis
        val startDay = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        if (end == null || end <= start) return mapOf(startDay to credited)

        val endDay = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        if (endDay == startDay) return mapOf(startDay to credited)

        val span = end - start
        val result = linkedMapOf<LocalDate, Long>()
        var given = 0L
        var day = startDay
        while (day <= endDay) {
            val from = maxOf(start, day.atStartOfDay(zone).toInstant().toEpochMilli())
            val to = minOf(end, day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            // The last day takes whatever rounding left over, so the parts add up exactly.
            val part = if (day == endDay) credited - given else credited * (to - from) / span
            if (part > 0) result[day] = part
            given += part
            day = day.plusDays(1)
        }
        return result
    }

    /** Credited seconds per day for many sessions. */
    fun byDay(sessions: List<ProductivitySession>, zone: ZoneId): Map<LocalDate, Long> {
        val total = mutableMapOf<LocalDate, Long>()
        sessions.forEach { s -> split(s, zone).forEach { (day, seconds) -> total.merge(day, seconds, Long::plus) } }
        return total
    }
}
