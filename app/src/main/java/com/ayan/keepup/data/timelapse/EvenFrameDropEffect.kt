package com.ayan.keepup.data.timelapse

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.GlObjectsProvider
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.PassthroughShaderProgram
import kotlin.math.floor

/**
 * Keeps at most [targetFps] frames per second, spread evenly, and drops the rest.
 *
 * Why not Media3's `FrameDropEffect`: it decides each next frame only relative to the
 * last one it kept, so it always skips the same whole number of frames. At a 1.2× or
 * 1.5× speed-up that is "skip none" (28–35 fps out), at 2.8× "keep 1 in 3" (22 fps).
 * This one lays a fixed grid of 1/[targetFps] s slots over the video and keeps the first
 * frame in each slot, so the average is exactly [targetFps] at any speed.
 *
 * Frames are passed through untouched (no copy, no drawing): kept ones go on to the next
 * effect, dropped ones are handed straight back to the decoder side.
 */
@OptIn(UnstableApi::class)
class EvenFrameDropEffect(private val targetFps: Float) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        Program(1_000_000.0 / targetFps)

    private class Program(private val slotUs: Double) : PassthroughShaderProgram() {
        private var startUs = C.TIME_UNSET
        private var lastSlot = -1L
        private var lastUs = Long.MIN_VALUE

        override fun queueInputFrame(glObjectsProvider: GlObjectsProvider, inputTexture: GlTextureInfo, presentationTimeUs: Long) {
            // A new item (or a seek) can start the timestamps again: start a new grid.
            if (startUs == C.TIME_UNSET || presentationTimeUs < lastUs) {
                startUs = presentationTimeUs
                lastSlot = -1
            }
            lastUs = presentationTimeUs
            val slot = floor((presentationTimeUs - startUs) / slotUs + 0.5).toLong() // the nearest grid slot
            if (slot > lastSlot) {
                lastSlot = slot
                super.queueInputFrame(glObjectsProvider, inputTexture, presentationTimeUs)
            } else {
                // Dropped: tell the side feeding us that the frame is done and we're free again.
                getInputListener().onInputFrameProcessed(inputTexture)
                getInputListener().onReadyToAcceptInputFrame()
            }
        }

        override fun flush() {
            super.flush()
            startUs = C.TIME_UNSET
        }
    }
}
