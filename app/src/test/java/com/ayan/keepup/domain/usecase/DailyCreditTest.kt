package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DailyCreditTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(day: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private fun dec(day: Int) = LocalDate.of(2026, 12, day)
    private fun session(start: Long, end: Long?, credited: Long) =
        ProductivitySession(subject = "chem", startTimeMillis = start, endTimeMillis = end, creditedSeconds = credited)

    @Test
    fun `a session inside one day stays on that day`() {
        assertEquals(mapOf(dec(12) to 3_000L), DailyCredit.split(session(at(12, 14), at(12, 16), 3_000), zone))
    }

    @Test
    fun `a session crossing midnight is split by how long it ran on each side`() {
        // 11:30 pm to 12:30 am: half before midnight, half after.
        assertEquals(
            mapOf(dec(12) to 1_800L, dec(13) to 1_800L),
            DailyCredit.split(session(at(12, 23, 30), at(13, 0, 30), 3_600), zone),
        )
        // 10 pm to 1 am: two thirds before midnight.
        assertEquals(
            mapOf(dec(12) to 6_000L, dec(13) to 3_000L),
            DailyCredit.split(session(at(12, 22), at(13, 1), 9_000), zone),
        )
    }

    @Test
    fun `split parts always add up to the credited time`() {
        val parts = DailyCredit.split(session(at(12, 23, 30), at(13, 0, 30), 1_001), zone)
        assertEquals(1_001L, parts.values.sum())
    }

    @Test
    fun `a session without an end time counts on its start day`() {
        assertEquals(mapOf(dec(12) to 600L), DailyCredit.split(session(at(12, 23, 50), null, 600), zone))
    }

    @Test
    fun `byDay adds sessions up per day`() {
        val sessions = listOf(
            session(at(12, 9), at(12, 10), 3_000),
            session(at(12, 23, 30), at(13, 0, 30), 3_600),
            session(at(13, 8), at(13, 9), 1_200),
        )
        assertEquals(mapOf(dec(12) to 4_800L, dec(13) to 3_000L), DailyCredit.byDay(sessions, zone))
    }
}
