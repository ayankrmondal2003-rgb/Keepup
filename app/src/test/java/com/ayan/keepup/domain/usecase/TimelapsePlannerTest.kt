package com.ayan.keepup.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimelapsePlannerTest {
    private val minute = 60_000L

    @Test
    fun `an hour into 60 seconds is 60x faster from keyframes`() {
        val plan = TimelapsePlanner.plan(60 * minute, 60)!!
        assertEquals(60_000L, plan.outputMs)
        assertEquals(1_440, plan.outputFrames) // 60 s × 24 fps
        assertEquals(60.0, plan.speed, 0.001)
        assertEquals(TimelapseMethod.KEYFRAMES, plan.method)
    }

    @Test
    fun `keyframes are used only when there is one per output frame`() {
        // 30 s needs 720 frames → at least 12 minutes of video (one keyframe a second).
        assertEquals(TimelapseMethod.KEYFRAMES, TimelapsePlanner.plan(12 * minute, 30)!!.method)
        assertEquals(TimelapseMethod.REENCODE_ALL, TimelapsePlanner.plan(12 * minute - 1_000, 30)!!.method)
        // 60 s needs 1,440 frames → 24 minutes.
        assertEquals(TimelapseMethod.REENCODE_ALL, TimelapsePlanner.plan(20 * minute, 60)!!.method)
        assertEquals(TimelapseMethod.KEYFRAMES, TimelapsePlanner.plan(24 * minute, 60)!!.method)
    }

    @Test
    fun `a session shorter than the chosen length is not sped up`() {
        val plan = TimelapsePlanner.plan(20_000, 30)!!
        assertEquals(20_000L, plan.outputMs)
        assertEquals(480, plan.outputFrames)
        assertEquals(1.0, plan.speed, 0.0)
        assertEquals(TimelapseMethod.REENCODE_ALL, plan.method)
    }

    @Test
    fun `no video means no plan`() {
        assertNull(TimelapsePlanner.plan(0, 30))
    }

    @Test
    fun `frames are taken from the middle of equal slices`() {
        assertEquals(listOf(500L, 1_500L, 2_500L, 3_500L), TimelapsePlanner.sampleTimesMs(4_000, 4))
    }

    @Test
    fun `a time along the joined segments is found in the right segment`() {
        val segments = listOf(300_000L, 65_000L, 120_000L)
        assertEquals(0 to 0L, TimelapsePlanner.locate(0, segments))
        assertEquals(0 to 299_999L, TimelapsePlanner.locate(299_999, segments))
        assertEquals(1 to 0L, TimelapsePlanner.locate(300_000, segments))
        assertEquals(2 to 5_000L, TimelapsePlanner.locate(370_000, segments))
        assertNull(TimelapsePlanner.locate(485_000, segments))
    }
}
