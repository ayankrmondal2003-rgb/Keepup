package com.ayan.keepup.data.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameRateChoiceTest {
    @Test
    fun `prefers a fixed 24 fps`() {
        // The Galaxy F62's list.
        val f62 = listOf(15 to 15, 15 to 20, 20 to 20, 24 to 24, 8 to 30, 10 to 30, 15 to 30, 30 to 30)
        assertEquals(24 to 24, FrameRateChoice.pick(f62))
    }

    @Test
    fun `falls back to a fixed 15 fps, then to the camera default`() {
        assertEquals(15 to 15, FrameRateChoice.pick(listOf(15 to 15, 15 to 30, 30 to 30)))
        assertNull(FrameRateChoice.pick(listOf(15 to 30, 30 to 30)))
    }
}
