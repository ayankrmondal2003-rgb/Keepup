package com.ayan.keepup.domain.usecase

import kotlin.math.roundToInt

/** How a time-lapse is made (chosen by [TimelapsePlanner]). */
enum class TimelapseMethod {
    /** Decode every frame of every segment, keep 1 in N, speed up. Cost grows with session length. */
    REENCODE_ALL,

    /**
     * Copy only the keyframes we need (no decoding) into a short temporary file, then
     * re-encode just those. Cost barely depends on session length. Needs at least one
     * keyframe per output frame, i.e. a long enough session.
     */
    KEYFRAMES,
}

/**
 * @property sourceMs total recorded video (pauses are already gaps between segments).
 * @property skipMs how much of the start is left out (placing the phone; see [TimelapsePlanner.skipMs]).
 * @property outputMs the time-lapse's length: the chosen length, or the used video if shorter.
 * @property speed how much faster than real time (1.0 = not sped up).
 */
data class TimelapsePlan(
    val sourceMs: Long,
    val skipMs: Long,
    val outputMs: Long,
    val outputFrames: Int,
    val speed: Double,
    val method: TimelapseMethod,
) {
    /** The part of the recording the time-lapse shows. */
    val usedMs: Long get() = sourceMs - skipMs
}

/** Pure maths for the time-lapse, unit-tested on the JVM. */
object TimelapsePlanner {
    const val OUTPUT_FPS = 24

    /** CameraX writes a keyframe every second (measured on the F62 at 24 and 30 fps). */
    const val KEYFRAME_INTERVAL_MS = 1_000L

    /** The first seconds of a session are usually the user placing the phone: left out. */
    const val SKIP_START_MS = 5_000L

    /** Sessions with less video than this keep their start (there's little enough to show). */
    const val MIN_MS_FOR_SKIP = 30_000L

    /**
     * How much of the start the time-lapse (and so the story) leaves out. Only the
     * time-lapse: credited time and the full video are never touched.
     */
    fun skipMs(sourceMs: Long): Long = if (sourceMs >= MIN_MS_FOR_SKIP) SKIP_START_MS else 0L

    /** Returns null when there is no video at all. */
    fun plan(sourceMs: Long, targetSeconds: Int): TimelapsePlan? {
        if (sourceMs <= 0) return null
        val skip = skipMs(sourceMs)
        val usedMs = sourceMs - skip
        val outputMs = minOf(usedMs, targetSeconds * 1_000L)
        val frames = (outputMs * OUTPUT_FPS / 1_000.0).roundToInt().coerceAtLeast(1)
        val keyframes = usedMs / KEYFRAME_INTERVAL_MS
        val method = if (keyframes >= frames) TimelapseMethod.KEYFRAMES else TimelapseMethod.REENCODE_ALL
        return TimelapsePlan(sourceMs, skip, outputMs, frames, usedMs.toDouble() / outputMs, method)
    }

    /**
     * For [TimelapseMethod.KEYFRAMES]: where (in ms along all segments joined) each output
     * frame is taken from: the middle of equal slices of the used part (after the skip).
     */
    fun sampleTimesMs(plan: TimelapsePlan): List<Long> =
        (0 until plan.outputFrames).map { plan.skipMs + ((it + 0.5) * plan.usedMs / plan.outputFrames).toLong() }

    /**
     * Where a time-lapse position comes from, in ms along all segments joined: the time-lapse
     * squeezes the used part evenly, so this is a straight line from the skip to the end.
     */
    fun sourceTimeMs(positionMs: Long, timelapseMs: Long, sourceMs: Long): Long {
        if (timelapseMs <= 0) return 0
        val skip = skipMs(sourceMs)
        return skip + (positionMs.coerceIn(0, timelapseMs).toDouble() / timelapseMs * (sourceMs - skip)).toLong()
    }

    /**
     * For [TimelapseMethod.REENCODE_ALL]: where each segment starts once [skipMs] is left
     * out of the joined video. A segment that falls completely inside the skip gets null.
     */
    fun clipStartsMs(segmentDurationsMs: List<Long>, skipMs: Long): List<Long?> {
        var left = skipMs
        return segmentDurationsMs.map { d ->
            when {
                left <= 0 -> 0L
                left >= d -> null.also { left -= d }
                else -> left.also { left = 0 }
            }
        }
    }

    /** Which segment (index) a time along the joined segments falls in, and the time inside it. */
    fun locate(timeMs: Long, segmentDurationsMs: List<Long>): Pair<Int, Long>? {
        var start = 0L
        segmentDurationsMs.forEachIndexed { i, d ->
            if (timeMs < start + d) return i to (timeMs - start)
            start += d
        }
        return null
    }
}
