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
        assertEquals(5_000L, plan.skipMs)
        assertEquals(59.917, plan.speed, 0.001) // the first 5 s are left out
        assertEquals(TimelapseMethod.KEYFRAMES, plan.method)
    }

    @Test
    fun `keyframes are used only when there is one per output frame`() {
        // 30 s needs 720 frames → at least 12 minutes of used video (one keyframe a second),
        // plus the 5 s left out at the start.
        assertEquals(TimelapseMethod.KEYFRAMES, TimelapsePlanner.plan(12 * minute + 5_000, 30)!!.method)
        assertEquals(TimelapseMethod.REENCODE_ALL, TimelapsePlanner.plan(12 * minute + 4_000, 30)!!.method)
        // 60 s needs 1,440 frames → 24 minutes.
        assertEquals(TimelapseMethod.REENCODE_ALL, TimelapsePlanner.plan(20 * minute, 60)!!.method)
        assertEquals(TimelapseMethod.KEYFRAMES, TimelapsePlanner.plan(24 * minute + 5_000, 60)!!.method)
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
    fun `frames are taken from the middle of equal slices after the skip`() {
        val plan = TimelapsePlan(sourceMs = 9_000, skipMs = 5_000, outputMs = 4_000, outputFrames = 4, speed = 1.0, method = TimelapseMethod.KEYFRAMES)
        assertEquals(listOf(5_500L, 6_500L, 7_500L, 8_500L), TimelapsePlanner.sampleTimesMs(plan))
    }

    @Test
    fun `the first 5 seconds are left out, but only from 30 seconds of video`() {
        assertEquals(0L, TimelapsePlanner.skipMs(29_999))
        assertEquals(5_000L, TimelapsePlanner.skipMs(30_000))

        val short = TimelapsePlanner.plan(29_000, 30)!!
        assertEquals(0L, short.skipMs)
        assertEquals(29_000L, short.outputMs) // nothing skipped, not sped up

        val minute = TimelapsePlanner.plan(60_000, 30)!!
        assertEquals(5_000L, minute.skipMs)
        assertEquals(30_000L, minute.outputMs)
        assertEquals(55.0 / 30, minute.speed, 0.0001) // 55 s squeezed into 30 s

        val thirtyFive = TimelapsePlanner.plan(35_000, 45)!!
        assertEquals(30_000L, thirtyFive.outputMs) // the used 30 s at normal speed
    }

    @Test
    fun `re-encoding drops segments inside the skip and starts the next part-way`() {
        assertEquals(listOf<Long?>(null, 1_000L, 0L), TimelapsePlanner.clipStartsMs(listOf(4_000, 10_000, 20_000), 5_000))
        assertEquals(listOf<Long?>(5_000L, 0L), TimelapsePlanner.clipStartsMs(listOf(30_000, 20_000), 5_000))
        assertEquals(listOf<Long?>(0L, 0L), TimelapsePlanner.clipStartsMs(listOf(10_000, 10_000), 0))
    }

    @Test
    fun `a time-lapse position maps back past the skip`() {
        // 65 s of video, 5 s skipped, 60 s used, shown as a 30 s time-lapse.
        assertEquals(5_000L, TimelapsePlanner.sourceTimeMs(0, 30_000, 65_000))
        assertEquals(35_000L, TimelapsePlanner.sourceTimeMs(15_000, 30_000, 65_000))
        assertEquals(65_000L, TimelapsePlanner.sourceTimeMs(30_000, 30_000, 65_000))
        // Short sessions start at 0.
        assertEquals(0L, TimelapsePlanner.sourceTimeMs(0, 20_000, 20_000))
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
