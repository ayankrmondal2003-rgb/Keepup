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
 * @property outputMs the time-lapse's length: the chosen length, or the whole session if shorter.
 * @property speed how much faster than real time (1.0 = not sped up).
 */
data class TimelapsePlan(
    val sourceMs: Long,
    val outputMs: Long,
    val outputFrames: Int,
    val speed: Double,
    val method: TimelapseMethod,
)

/** Pure maths for the time-lapse, unit-tested on the JVM. */
object TimelapsePlanner {
    const val OUTPUT_FPS = 24

    /** CameraX writes a keyframe every second (measured on the F62 at 24 and 30 fps). */
    const val KEYFRAME_INTERVAL_MS = 1_000L

    /** Returns null when there is no video at all. */
    fun plan(sourceMs: Long, targetSeconds: Int): TimelapsePlan? {
        if (sourceMs <= 0) return null
        val outputMs = minOf(sourceMs, targetSeconds * 1_000L)
        val frames = (outputMs * OUTPUT_FPS / 1_000.0).roundToInt().coerceAtLeast(1)
        val keyframes = sourceMs / KEYFRAME_INTERVAL_MS
        val method = if (keyframes >= frames) TimelapseMethod.KEYFRAMES else TimelapseMethod.REENCODE_ALL
        return TimelapsePlan(sourceMs, outputMs, frames, sourceMs.toDouble() / outputMs, method)
    }

    /**
     * For [TimelapseMethod.KEYFRAMES]: where (in ms along all segments joined) each output
     * frame is taken from: the middle of [frames] equal slices of the session.
     */
    fun sampleTimesMs(sourceMs: Long, frames: Int): List<Long> =
        (0 until frames).map { ((it + 0.5) * sourceMs / frames).toLong() }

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
