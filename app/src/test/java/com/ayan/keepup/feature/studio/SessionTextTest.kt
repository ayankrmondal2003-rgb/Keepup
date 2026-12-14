package com.ayan.keepup.feature.studio

import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.RecordingSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionTextTest {
    @Test
    fun `durations read naturally`() {
        assertEquals("two hours", durationPhrase(2 * 3600))
        assertEquals("an hour", durationPhrase(3600))
        assertEquals("45 minutes", durationPhrase(45 * 60 + 30))
        assertEquals("1 minute", durationPhrase(60))
        assertEquals("38 seconds", durationPhrase(38))
        assertEquals("1h 20m", durationPhrase(80 * 60))
    }

    @Test
    fun `warning explains why the session ended early`() {
        assertEquals(
            "Your phone was running out of space, so we stopped after an hour. Every saved minute still counts.",
            sessionWarning(InterruptionReason.LOW_STORAGE, 3600, emptyList()),
        )
        assertEquals(
            "Stoic closed while recording, so the session ended after 45 minutes. Every saved minute still counts.",
            sessionWarning(InterruptionReason.PROCESS_DIED, 45 * 60, emptyList()),
        )
    }

    @Test
    fun `warning about lost video ignores tiny empty segments`() {
        val good = RecordingSegment(1, 1, startElapsedMs = 0, endElapsedMs = 60_000, filePath = "a", finalized = true, validDurationMs = 60_000)
        val tinyEmpty = RecordingSegment(2, 1, startElapsedMs = 70_000, endElapsedMs = 70_500, filePath = "b", finalized = true, validDurationMs = 0)
        val brokenLong = RecordingSegment(3, 1, startElapsedMs = 80_000, endElapsedMs = 140_000, filePath = "c", finalized = true, validDurationMs = 0)
        assertNull(sessionWarning(null, 60, listOf(good, tinyEmpty)))
        assertEquals(
            "A short part of the video couldn't be saved, so it doesn't count. Every saved minute still counts.",
            sessionWarning(null, 60, listOf(good, brokenLong)),
        )
    }
}
