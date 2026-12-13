package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.RecordingSegment
import org.junit.Assert.assertEquals
import org.junit.Test

class CreditCalculatorTest {

    private val calculator = CreditCalculator()

    /** A finalized segment from [startS] to [endS] seconds whose video lasts [videoS] seconds. */
    private fun segment(
        startS: Long,
        endS: Long?,
        videoS: Long = (endS ?: startS) - startS,
        finalized: Boolean = true,
    ) = RecordingSegment(
        sessionId = 1,
        startElapsedMs = startS * 1000,
        endElapsedMs = endS?.let { it * 1000 },
        filePath = "seg_$startS.mp4",
        finalized = finalized,
        validDurationMs = videoS * 1000,
    )

    @Test
    fun `no segments earns nothing`() {
        assertEquals(0, calculator.creditedMillis(emptyList()))
    }

    @Test
    fun `one complete segment earns its length`() {
        assertEquals(300_000, calculator.creditedMillis(listOf(segment(0, 300))))
    }

    @Test
    fun `back-to-back 5 minute segments add up`() {
        val segments = listOf(segment(0, 300), segment(300, 600), segment(600, 900))
        assertEquals(900, calculator.creditedSeconds(segments))
    }

    @Test
    fun `pauses between segments never count`() {
        // 0–300 recorded, paused 300–1000, recorded 1000–1120.
        val segments = listOf(segment(0, 300), segment(1000, 1120))
        assertEquals(420, calculator.creditedSeconds(segments))
    }

    @Test
    fun `overlapping segments are counted once`() {
        // 0–300 and 200–500 overlap by 100 s → 500 s in total, not 600.
        val segments = listOf(segment(0, 300), segment(200, 500))
        assertEquals(500, calculator.creditedSeconds(segments))
    }

    @Test
    fun `a segment fully inside another adds nothing`() {
        val segments = listOf(segment(0, 600), segment(100, 200))
        assertEquals(600, calculator.creditedSeconds(segments))
    }

    @Test
    fun `order of the list does not matter`() {
        val segments = listOf(segment(1000, 1120), segment(200, 500), segment(0, 300))
        assertEquals(620, calculator.creditedSeconds(segments))
    }

    @Test
    fun `corrupt last segment earns nothing but earlier ones still count`() {
        // The app was killed during the third segment: its file has no index, so
        // recovery marked it not finalized with zero valid video.
        val segments = listOf(
            segment(0, 300),
            segment(300, 600),
            segment(600, null, videoS = 0, finalized = false),
        )
        assertEquals(600, calculator.creditedSeconds(segments))
    }

    @Test
    fun `unfinalized segment earns nothing even if it claims a duration`() {
        val segments = listOf(segment(0, 300), segment(300, 600, finalized = false))
        assertEquals(300, calculator.creditedSeconds(segments))
    }

    @Test
    fun `no valid segments means zero`() {
        val segments = listOf(
            segment(0, 300, videoS = 0),
            segment(300, 600, finalized = false),
            segment(600, null, videoS = 0, finalized = false),
        )
        assertEquals(0, calculator.creditedMillis(segments))
    }

    @Test
    fun `only the video actually captured counts, not the clock span`() {
        // Segment ran 0–300 s on the clock but the camera only delivered 280 s of video.
        assertEquals(280, calculator.creditedSeconds(listOf(segment(0, 300, videoS = 280))))
    }

    @Test
    fun `a duration longer than the segment's clock span is capped`() {
        assertEquals(300, calculator.creditedSeconds(listOf(segment(0, 300, videoS = 9999))))
    }

    @Test
    fun `a finalized segment with no end time counts its video length`() {
        assertEquals(120, calculator.creditedSeconds(listOf(segment(50, null, videoS = 120))))
    }

    @Test
    fun `touching segments are merged without double counting the boundary`() {
        assertEquals(600_000, calculator.creditedMillis(listOf(segment(0, 300), segment(300, 600))))
    }

    @Test
    fun `seconds are rounded down`() {
        val segment = RecordingSegment(
            sessionId = 1, startElapsedMs = 0, endElapsedMs = 1_999, filePath = "a.mp4",
            finalized = true, validDurationMs = 1_999,
        )
        assertEquals(1, calculator.creditedSeconds(listOf(segment)))
    }
}
