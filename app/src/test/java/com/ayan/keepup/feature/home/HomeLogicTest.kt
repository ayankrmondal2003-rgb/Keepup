package com.ayan.keepup.feature.home

import com.ayan.keepup.domain.model.TodoItem
import com.ayan.keepup.feature.home.HomeViewModel.Companion.greetingFor
import com.ayan.keepup.feature.home.HomeViewModel.Companion.todayPages
import com.ayan.keepup.feature.home.HomeViewModel.Companion.todosForToday
import com.ayan.keepup.domain.model.ProductivitySession
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLogicTest {

    @Test
    fun `today's pages include a session from last night that ran past midnight`() {
        val zone = ZoneId.of("Asia/Kolkata")
        fun at(day: Int, h: Int) = LocalDateTime.of(2026, 12, day, h, 0).atZone(zone).toInstant().toEpochMilli()
        fun session(id: Long, start: Long, end: Long) =
            ProductivitySession(id = id, subject = "chem", startTimeMillis = start, endTimeMillis = end, creditedSeconds = (end - start) / 1000)
        val sessions = listOf(
            session(3, at(13, 9), at(13, 10)), // this morning
            session(2, at(12, 23), at(13, 1)), // last night, past midnight
            session(1, at(12, 20), at(12, 22)), // yesterday evening only
        )
        val pages = todayPages(sessions, LocalDate.of(2026, 12, 13), zone)
        assertEquals(listOf(2L, 3L), pages.map { it.sessionId })
        assertEquals(listOf(true, false), pages.map { it.fromLastNight })
        assertEquals(7_200L, pages[0].creditedSeconds) // the polaroid shows the whole session
    }

    @Test
    fun `greeting follows the time of day`() {
        assertEquals("Up late", greetingFor(2))
        assertEquals("Good morning", greetingFor(5))
        assertEquals("Good morning", greetingFor(11))
        assertEquals("Good afternoon", greetingFor(12))
        assertEquals("Good afternoon", greetingFor(16))
        assertEquals("Good evening", greetingFor(17))
        assertEquals("Good evening", greetingFor(22))
        assertEquals("Up late", greetingFor(23))
    }

    @Test
    fun `sticky note shows open items and ones ticked today`() {
        val startOfToday = 1_000_000L
        val open = TodoItem(id = 1, text = "open", createdAtMillis = 1)
        val doneToday = TodoItem(id = 2, text = "done today", createdAtMillis = 1, completedAtMillis = startOfToday + 5)
        val doneAtMidnight = TodoItem(id = 3, text = "at midnight", createdAtMillis = 1, completedAtMillis = startOfToday)
        val doneYesterday = TodoItem(id = 4, text = "yesterday", createdAtMillis = 1, completedAtMillis = startOfToday - 1)

        assertEquals(
            listOf(open, doneToday, doneAtMidnight),
            todosForToday(listOf(open, doneToday, doneAtMidnight, doneYesterday), startOfToday),
        )
    }
}
