package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.RecordingSegment
import javax.inject.Inject

/**
 * Works out how much study time a session earns.
 *
 * Rules (from the brief):
 * - Only time actually captured on camera counts: each segment contributes the
 *   video it really contains ([RecordingSegment.validDurationMs]), never more
 *   than the time between its start and end.
 * - Only finalized segments with a positive valid duration count. A corrupt or
 *   unfinished segment (e.g. the one being written when the app was killed) earns nothing.
 * - Pauses never count: they are simply the gaps between segments.
 * - Each moment is counted once: overlapping segments are merged first.
 * - How long an exported clip is never matters.
 */
class CreditCalculator @Inject constructor() {

    /** Credited time in milliseconds. */
    fun creditedMillis(segments: List<RecordingSegment>): Long {
        val intervals = segments
            .filter { it.finalized && it.validDurationMs > 0 }
            .map { it.creditedInterval() }
            .filter { it.endMs > it.startMs }
            .sortedBy { it.startMs }

        // Classic interval merge: walk in start order, extend the current block while
        // the next interval overlaps or touches it, otherwise close the block.
        var total = 0L
        var blockStart = Long.MIN_VALUE
        var blockEnd = Long.MIN_VALUE
        for (interval in intervals) {
            if (blockEnd == Long.MIN_VALUE) {
                blockStart = interval.startMs
                blockEnd = interval.endMs
            } else if (interval.startMs <= blockEnd) {
                blockEnd = maxOf(blockEnd, interval.endMs)
            } else {
                total += blockEnd - blockStart
                blockStart = interval.startMs
                blockEnd = interval.endMs
            }
        }
        if (blockEnd != Long.MIN_VALUE) total += blockEnd - blockStart
        return total
    }

    /** Credited time in whole seconds (rounded down), as stored on the session. */
    fun creditedSeconds(segments: List<RecordingSegment>): Long = creditedMillis(segments) / 1000

    /**
     * The stretch of time a segment earns: it starts when the segment started and
     * lasts as long as the video inside it, capped by the segment's own end time
     * (if known) so a wrong duration can't claim time outside the segment.
     */
    private fun RecordingSegment.creditedInterval(): Interval {
        val capByClock = endElapsedMs?.let { (it - startElapsedMs).coerceAtLeast(0) } ?: Long.MAX_VALUE
        val length = minOf(validDurationMs, capByClock)
        return Interval(startElapsedMs, startElapsedMs + length)
    }

    private data class Interval(val startMs: Long, val endMs: Long)
}
