package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.StickerPlacement
import com.ayan.keepup.domain.model.StickerRequest
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.testing.FakeSessionRepository
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StickerPlacementTest {
    @Test
    fun movesScalesAndTurnsWithinLimits() {
        val start = StickerPlacement(centerX = 0.5f, centerY = 0.5f, width = 0.5f, rotation = 350f)
        val moved = start.moved(dx = 0.1f, dy = -0.2f, zoom = 1.5f, turn = 20f)
        assertEquals(0.6f, moved.centerX, 1e-5f)
        assertEquals(0.3f, moved.centerY, 1e-5f)
        assertEquals(0.75f, moved.width, 1e-5f)
        assertEquals(10f, moved.rotation, 1e-5f)

        // Never off the frame, never tiny, never huge.
        val pushed = start.moved(dx = 5f, dy = -5f, zoom = 100f, turn = 0f)
        assertEquals(1f, pushed.centerX, 0f)
        assertEquals(0f, pushed.centerY, 0f)
        assertEquals(StickerPlacement.MAX_WIDTH, pushed.width, 0f)
        assertEquals(StickerPlacement.MIN_WIDTH, start.moved(0f, 0f, 0.01f, 0f).width, 0f)
    }

    @Test
    fun videoBackgroundsExportMp4OthersPng() {
        val content = StickerContent("Evening Study", "1h 00m", "Study", "Dec 22", 1, spans = emptyList())
        fun request(background: StickerBackground) =
            StickerRequest(1, 0, StickerLayout.Stats, StickerInk.Light, content, background)
        assertEquals("png", request(StickerBackground.None).extension)
        assertEquals("png", request(StickerBackground.Image("content://x")).extension)
        assertEquals("mp4", request(StickerBackground.Video("content://y")).extension)
    }
}

class BuildStickerContentTest {
    private val zone = Tier1Fixtures.zone

    @Test
    fun streakAsOfTheSessionsDayAndTitles() = runTest {
        val repo = FakeSessionRepository()
        val dec20 = LocalDate.of(2026, 12, 20)
        repo.createSession(Tier1Fixtures.session(0, dec20, 9, 30))
        repo.createSession(Tier1Fixtures.session(0, dec20.plusDays(1), 18, 160, subject = "deep work"))
        repo.createSession(Tier1Fixtures.session(0, dec20.plusDays(2), 9, 30)) // later: doesn't count for #2
        val build = BuildStickerContent(repo, StreakCalculator())

        val content = build(2, zone.let { java.time.ZoneId.of("UTC") })!!
        assertEquals("Evening Deep Work", content.title)
        assertEquals("2h 40m", content.focusTime)
        assertEquals("Deep work", content.category)
        assertEquals("Dec 21", content.dateLabel)
        assertEquals(2, content.streakDays)
        assertNull(build(99, java.time.ZoneId.of("UTC")))
    }
}
