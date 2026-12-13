package com.ayan.keepup.feature.home

import com.ayan.keepup.domain.model.TodoItem
import com.ayan.keepup.feature.home.HomeViewModel.Companion.greetingFor
import com.ayan.keepup.feature.home.HomeViewModel.Companion.todosForToday
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLogicTest {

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
