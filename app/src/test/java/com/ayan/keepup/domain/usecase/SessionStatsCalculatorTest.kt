package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionEventType
import com.ayan.keepup.domain.model.SessionEventType.APP_BACKGROUNDED
import com.ayan.keepup.domain.model.SessionEventType.PAUSED
import com.ayan.keepup.domain.model.SessionEventType.RESUMED
import com.ayan.keepup.domain.model.SessionEventType.SEGMENT_STARTED
import com.ayan.keepup.domain.model.SessionEventType.SESSION_STOPPED
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionStatsCalculatorTest {
    private val minute = 60_000L
    private var nextId = 1L
    private fun event(atMin: Double, type: SessionEventType, reason: String? = null) =
        SessionEvent(id = nextId++, sessionId = 1, timestampMillis = (atMin * minute).toLong(), type = type, reason = reason)

    @Test
    fun `counts pauses and break minutes as written by the engine`() {
        val events = listOf(
            event(0.0, SEGMENT_STARTED),
            event(10.0, PAUSED, "USER"),
            event(11.0, RESUMED, "USER"),
            event(30.0, PAUSED, "BREAK (picked 5 min)"),
            event(35.2, RESUMED, "BREAK"),
            event(60.0, PAUSED, "BREAK (round 1 of 4 done)"),
            event(63.0, RESUMED, "BREAK"),
            event(70.0, APP_BACKGROUNDED, "BACKGROUND"),
            event(72.0, RESUMED, "BACKGROUND"),
        )
        assertEquals(SessionStats(pauses = 2, breakMinutes = 8, breakSeconds = 492), SessionStatsCalculator.from(events))
    }

    @Test
    fun `a break that lasts until Stop counts up to the stop`() {
        val events = listOf(event(5.0, PAUSED, "BREAK (picked 10 min)"), event(12.6, SESSION_STOPPED, "credited 300s"))
        assertEquals(SessionStats(pauses = 0, breakMinutes = 8, breakSeconds = 456), SessionStatsCalculator.from(events))
    }

    @Test
    fun `no events, no pauses`() {
        assertEquals(SessionStats(0, 0), SessionStatsCalculator.from(emptyList()))
    }
}
