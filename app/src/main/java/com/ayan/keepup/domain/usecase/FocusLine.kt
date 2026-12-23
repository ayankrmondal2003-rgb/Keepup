package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType

enum class SpanKind { FOCUS, PAUSE, BREAK }

/** One stretch of a session in wall-clock time. */
data class FocusSpan(val startMillis: Long, val endMillis: Long, val kind: SpanKind) {
    val durationMillis: Long get() = endMillis - startMillis
}

/**
 * Stoic's version of Strava's route line (Phase 4 T1, drawn in T2/T5): the session from start
 * to end as focus / pause / break stretches, read from its events. Pauses and breaks start at
 * PAUSED or APP_BACKGROUNDED (a reason starting with "BREAK" = a break, as in [SessionStatsCalculator])
 * and end at RESUMED; the session ends at its end time (or SESSION_STOPPED, or the last event).
 */
object FocusLine {
    private const val BREAK_PREFIX = "BREAK"

    fun spans(session: ProductivitySession, events: List<SessionEvent>): List<FocusSpan> {
        val sorted = events.sortedWith(compareBy({ it.timestampMillis }, { it.id }))
        val start = session.startTimeMillis
        val end = session.endTimeMillis
            ?: sorted.firstOrNull { it.type == SessionEventType.SESSION_STOPPED }?.timestampMillis
            ?: sorted.lastOrNull()?.timestampMillis
            ?: start
        if (end <= start) return emptyList()

        val spans = mutableListOf<FocusSpan>()
        var kind = SpanKind.FOCUS
        var from = start
        fun switchTo(next: SpanKind, at: Long) {
            val t = at.coerceIn(from, end)
            if (t > from) spans += FocusSpan(from, t, kind)
            kind = next
            from = t
        }
        for (event in sorted) {
            if (event.timestampMillis >= end) break
            when (event.type) {
                SessionEventType.PAUSED, SessionEventType.APP_BACKGROUNDED -> if (kind == SpanKind.FOCUS) {
                    switchTo(if (event.reason?.startsWith(BREAK_PREFIX) == true) SpanKind.BREAK else SpanKind.PAUSE, event.timestampMillis)
                }
                SessionEventType.RESUMED -> if (kind != SpanKind.FOCUS) switchTo(SpanKind.FOCUS, event.timestampMillis)
                else -> Unit
            }
        }
        switchTo(kind, end)
        return spans
    }

    /**
     * The share of focus (0..1) in each of [count] equal blocks from start to end: the "focus vs
     * pauses per block" chart (T5). Empty without spans.
     */
    fun blocks(spans: List<FocusSpan>, count: Int): List<Float> {
        if (spans.isEmpty() || count <= 0) return emptyList()
        val start = spans.first().startMillis
        val end = spans.last().endMillis
        val size = (end - start).toDouble() / count
        return List(count) { i ->
            val a = start + size * i
            val b = start + size * (i + 1)
            val focus = spans.filter { it.kind == SpanKind.FOCUS }
                .sumOf { (minOf(b, it.endMillis.toDouble()) - maxOf(a, it.startMillis.toDouble())).coerceAtLeast(0.0) }
            (focus / size).toFloat().coerceIn(0f, 1f)
        }
    }
}
