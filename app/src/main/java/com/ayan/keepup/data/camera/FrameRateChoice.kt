package com.ayan.keepup.data.camera

/**
 * Picks the recording frame rate. A desk barely moves, so fewer frames per second
 * let the encoder spend its bitrate on sharper frames.
 *
 * Ranges are (lower, upper) fps pairs as the camera reports them. We want a fixed
 * 24 fps; if the camera can't do that, a fixed 15 fps; otherwise null (CameraX's default,
 * usually 30 fps). Plain Kotlin pairs (not android.util.Range) so it is JVM-tested.
 */
object FrameRateChoice {
    val PREFERRED_FPS = listOf(24, 15)

    fun pick(supported: Collection<Pair<Int, Int>>): Pair<Int, Int>? =
        PREFERRED_FPS.firstNotNullOfOrNull { fps -> (fps to fps).takeIf { it in supported } }
}
