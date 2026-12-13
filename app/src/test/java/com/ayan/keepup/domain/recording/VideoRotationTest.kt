package com.ayan.keepup.domain.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoRotationTest {
    @Test
    fun `the tilt maps to the display rotation CameraX expects`() {
        assertEquals(0, VideoRotation.quarterTurnsFor(0)) // upright
        assertEquals(0, VideoRotation.quarterTurnsFor(350))
        assertEquals(3, VideoRotation.quarterTurnsFor(90)) // turned clockwise = ROTATION_270
        assertEquals(2, VideoRotation.quarterTurnsFor(180)) // upside down
        assertEquals(1, VideoRotation.quarterTurnsFor(270)) // turned anticlockwise = ROTATION_90
        assertEquals(0, VideoRotation.quarterTurnsFor(44))
        assertEquals(3, VideoRotation.quarterTurnsFor(45))
    }

    @Test
    fun `lying flat gives no answer`() {
        assertNull(VideoRotation.quarterTurnsFor(-1))
    }
}
