package com.ayan.keepup.feature.recap

import com.ayan.keepup.domain.model.InterruptionReason
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.TodoItem
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecapTextTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(h: Int, m: Int, day: Int = 12) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `titles read naturally for every length`() {
        assertEquals(AccentText("A lovely two hours", "lovely"), recapTitle(2 * 3600))
        assertEquals("A lovely hour", recapTitle(3600).text)
        assertEquals("A lovely 45 minutes", recapTitle(45 * 60 + 30).text)
        assertEquals("A lovely 1 minute", recapTitle(60).text)
        assertEquals("A lovely 38 seconds", recapTitle(38).text)
        assertEquals("A lovely 1h 20m", recapTitle(80 * 60).text)
        assertEquals("A lovely 13h 00m", recapTitle(13 * 3600).text)
    }

    @Test
    fun `date line matches the mockup and handles am to pm`() {
        assertEquals("sat 12 dec · 2:10 to 4:10 pm", recapDateLine(at(14, 10), at(16, 10), zone))
        assertEquals("sat 12 dec · 11:40 am to 1:10 pm", recapDateLine(at(11, 40), at(13, 10), zone))
        assertEquals("sat 12 dec · 11:30 pm to 12:15 am", recapDateLine(at(23, 30), at(0, 15, day = 13), zone))
        assertEquals("3:52 pm", clock(at(15, 52), zone))
        assertEquals("sun 13 dec · 9:27 am", recapDateLine(at(9, 27, day = 13), at(9, 27, day = 13) + 13_000, zone))
    }

    @Test
    fun `minimal overlay shows seconds only under a minute`() {
        assertEquals("2h 00m", overlayDuration(7200))
        assertEquals("45m", overlayDuration(45 * 60))
        assertEquals("38s", overlayDuration(38))
    }

    @Test
    fun `journal sticker uses the last to-do ticked that day before the session ended`() {
        val todos = listOf(
            TodoItem(1, "ch. 7 notes", createdAtMillis = 0, completedAtMillis = at(14, 30)),
            TodoItem(2, "20 problems", createdAtMillis = 0, completedAtMillis = at(15, 0)),
            TodoItem(3, "ticked this morning", createdAtMillis = 0, completedAtMillis = at(9, 0)),
            TodoItem(5, "ticked after", createdAtMillis = 0, completedAtMillis = at(17, 0)),
            TodoItem(6, "ticked yesterday", createdAtMillis = 0, completedAtMillis = at(20, 0, day = 11)),
            TodoItem(4, "not done", createdAtMillis = 0),
        )
        assertEquals("20 problems ✓", journalSticker(todos, at(0, 0), at(16, 10), "chem"))
        assertEquals("ticked this morning ✓", journalSticker(todos, at(0, 0), at(10, 0), "chem"))
        assertEquals("chem ✓", journalSticker(todos, at(0, 0), at(8, 0), "chem"))
    }

    @Test
    fun `playlist keeps only real video, in order`() {
        val a = RecordingSegment(1, 1, startElapsedMs = 0, endElapsedMs = 300_000, filePath = "a", finalized = true, validDurationMs = 300_000)
        val b = RecordingSegment(2, 1, startElapsedMs = 400_000, endElapsedMs = 410_000, filePath = "b", finalized = true, validDurationMs = 0)
        val c = RecordingSegment(3, 1, startElapsedMs = 500_000, endElapsedMs = 560_000, filePath = "c", finalized = true, validDurationMs = 60_000)
        assertEquals(listOf("a", "c"), playableSegments(listOf(c, b, a)).map { it.filePath })
    }

    @Test
    fun `clock in the video follows the segment and position`() {
        val segments = listOf(
            RecordingSegment(1, 1, startElapsedMs = 10_000, filePath = "a"),
            RecordingSegment(2, 1, startElapsedMs = 610_000, filePath = "b"), // resumed 10 min in
        )
        assertEquals(at(14, 10) + 600_000 + 30_000, wallClockAt(at(14, 10), segments, index = 1, positionMs = 30_000))
        assertEquals(at(14, 10), wallClockAt(at(14, 10), emptyList(), index = 0, positionMs = 5_000))
    }

    @Test
    fun `story stats line shows time, subject and a streak of two days or more`() {
        assertEquals("2h 00m · exam prep · day 7 in a row", storyStatsLine(7_200, "exam prep", 7))
        assertEquals("2h 00m · exam prep", storyStatsLine(7_200, "exam prep", 1))
        assertEquals("39s · physics", storyStatsLine(39, "physics", 0))
        assertEquals("45m · day 2 in a row", storyStatsLine(2_700, " ", 2))
        // Minimal shows the time big on the video, so the line leaves it out.
        assertEquals("exam prep · day 7 in a row", storyStatsLine(7_200, "exam prep", 7, showTime = false))
    }

    @Test
    fun `clock in the time-lapse maps its position onto the recording, skipping the pause`() {
        // 10 min, a 5-min pause, then 5 min: 15 min of video in a 30 s time-lapse.
        val segments = listOf(
            RecordingSegment(1, 1, startElapsedMs = 0, endElapsedMs = 600_000, filePath = "a", finalized = true, validDurationMs = 600_000),
            RecordingSegment(2, 1, startElapsedMs = 900_000, endElapsedMs = 1_200_000, filePath = "b", finalized = true, validDurationMs = 300_000),
        )
        val start = at(14, 0)
        // The time-lapse starts 5 s in (placing the phone is left out).
        assertEquals(start + 5_000, timelapseWallClock(start, segments, positionMs = 0, timelapseMs = 30_000))
        // 895 s used over 30 s: half way = 452.5 s in, still in the first part.
        assertEquals(start + 452_500, timelapseWallClock(start, segments, positionMs = 15_000, timelapseMs = 30_000))
        // 25 s in = 750.8 s along the joined video = 150.8 s into the second part, which
        // began after the pause (14:15).
        assertEquals(start + 1_050_833, timelapseWallClock(start, segments, positionMs = 25_000, timelapseMs = 30_000))
        assertEquals(start + 1_200_000, timelapseWallClock(start, segments, positionMs = 30_000, timelapseMs = 30_000))
    }

    @Test
    fun `warning explains why the session ended early`() {
        assertEquals(
            "Your phone was running out of space, so we stopped after an hour. Every saved minute still counts.",
            recapWarning(InterruptionReason.LOW_STORAGE, 3600, emptyList()),
        )
        assertEquals(
            "Keepup closed while recording, so the session ended after 45 minutes. Every saved minute still counts.",
            recapWarning(InterruptionReason.PROCESS_DIED, 45 * 60, emptyList()),
        )
    }

    @Test
    fun `warning about lost video ignores tiny empty segments`() {
        val good = RecordingSegment(1, 1, startElapsedMs = 0, endElapsedMs = 60_000, filePath = "a", finalized = true, validDurationMs = 60_000)
        val tinyEmpty = RecordingSegment(2, 1, startElapsedMs = 70_000, endElapsedMs = 70_500, filePath = "b", finalized = true, validDurationMs = 0)
        val brokenLong = RecordingSegment(3, 1, startElapsedMs = 80_000, endElapsedMs = 140_000, filePath = "c", finalized = true, validDurationMs = 0)
        assertNull(recapWarning(null, 60, listOf(good, tinyEmpty)))
        assertEquals(
            "A short part of the video couldn't be saved, so it doesn't count. Every saved minute still counts.",
            recapWarning(null, 60, listOf(good, brokenLong)),
        )
    }
}
