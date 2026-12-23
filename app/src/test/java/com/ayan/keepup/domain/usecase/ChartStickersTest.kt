package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.testing.FakeSessionRepository
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChartStickersTest {
    private val zone = Tier1Fixtures.zone
    private val dec18 = LocalDate.of(2026, 12, 18) // a Friday
    private val m = 60_000L

    @Test
    fun focusChartSharesClocksAndSummary() {
        val start = Tier1Fixtures.millis(dec18, 18, 10)
        val spans = listOf(
            FocusSpan(start, start + 50 * m, SpanKind.FOCUS),
            FocusSpan(start + 50 * m, start + 60 * m, SpanKind.BREAK),
            FocusSpan(start + 60 * m, start + 110 * m, SpanKind.FOCUS),
            FocusSpan(start + 110 * m, start + 112 * m, SpanKind.PAUSE),
            FocusSpan(start + 112 * m, start + 120 * m, SpanKind.FOCUS),
        )
        val blocks = ChartStickers.sessionBlocks(spans, zone)!!
        assertEquals(ChartStickers.BLOCK_COUNT, blocks.shares.size)
        // 10-minute blocks: the sixth is the break.
        assertEquals(1f, blocks.shares[0], 1e-4f)
        assertEquals(0f, blocks.shares[5], 1e-4f)
        assertEquals(0.8f, blocks.shares[11], 1e-4f)
        assertEquals("6:10 pm", blocks.startClock)
        assertEquals("8:10 pm", blocks.endClock)
        assertEquals("90% focused · 1 pause · 1 break", blocks.summary)
    }

    @Test
    fun anyPauseKeepsItUnderAHundredAndNoTimelineGivesNone() {
        val spans = listOf(
            FocusSpan(0, 1000 * m, SpanKind.FOCUS),
            FocusSpan(1000 * m, 1000 * m + 1000, SpanKind.PAUSE),
            FocusSpan(1000 * m + 1000, 1001 * m, SpanKind.FOCUS),
        )
        assertEquals("99% focused · 1 pause", ChartStickers.sessionBlocks(spans, zone)!!.summary)
        assertEquals("100% focused · no pauses", ChartStickers.sessionBlocks(listOf(FocusSpan(0, m, SpanKind.FOCUS)), zone)!!.summary)
        assertNull(ChartStickers.sessionBlocks(emptyList(), zone))
    }

    @Test
    fun weekBarsMondayToSundayAsOfTheSession() {
        val monday = dec18.minusDays(4)
        val history = listOf(
            Tier1Fixtures.session(1, monday.minusDays(1), 9, 120), // the Sunday before: another week
            Tier1Fixtures.session(2, monday, 9, 130),
            Tier1Fixtures.session(3, monday.plusDays(2), 9, 60),
            Tier1Fixtures.session(4, monday.plusDays(2), 20, 125),
            Tier1Fixtures.session(5, monday.plusDays(3), 9, 0, credited = 30), // under a minute: no focus day
            Tier1Fixtures.session(6, dec18, 18, 160),
        )
        val week = ChartStickers.weekBars(history, dec18, zone)
        assertEquals(listOf(130 * 60L, 0, 185 * 60L, 30, 160 * 60L, 0, 0), week.dailySeconds)
        assertEquals(4, week.dayIndex)
        assertEquals("Dec 14", week.mondayLabel)
        assertEquals("7h 55m", week.total)
        assertEquals("2h 40m", week.dayTotal)
        assertEquals("3 days of focus · 5 sessions", week.summary)
    }

    @Test
    fun stickerContentCarriesBothChartsWithoutLaterSessions() = runTest {
        val repo = FakeSessionRepository()
        repo.createSession(Tier1Fixtures.session(0, dec18.minusDays(1), 9, 60))
        val id = repo.createSession(Tier1Fixtures.session(0, dec18, 18, 30))
        repo.createSession(Tier1Fixtures.session(0, dec18.plusDays(1), 9, 45)) // later: left out
        val start = Tier1Fixtures.millis(dec18, 18)
        repo.logEvent(SessionEvent(sessionId = id, timestampMillis = start + 10 * m, type = SessionEventType.PAUSED, reason = "BREAK"))
        repo.logEvent(SessionEvent(sessionId = id, timestampMillis = start + 15 * m, type = SessionEventType.RESUMED))

        val content = BuildStickerContent(repo, StreakCalculator())(id, zone)!!
        assertNotNull(content.week)
        val week = content.week!!
        assertEquals(listOf(0L, 0, 0, 3600, 1800, 0, 0), week.dailySeconds)
        assertEquals("2 days of focus · 2 sessions", week.summary)
        assertEquals("83% focused · 1 break", content.blocks!!.summary)
    }
}
