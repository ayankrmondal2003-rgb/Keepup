package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.model.TimerSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerDetailTest {

    private fun line(t: TimerSettings) = timerDetailParts(t).joinToString("") { it.text }

    @Test
    fun `the default lines match the mockup`() {
        assertEquals("open-ended, stop when you feel done", line(TimerSettings()))
        assertEquals("3 hours, gently", line(TimerSettings(mode = TimerMode.Countdown)))
        assertEquals("25 min focus, 5 min rest, 4 rounds", line(TimerSettings(mode = TimerMode.Pomodoro)))
    }

    @Test
    fun `the numbers are the tappable parts`() {
        val fields = timerDetailParts(TimerSettings(mode = TimerMode.Pomodoro)).mapNotNull { it.field }
        assertEquals(listOf(TimerField.FOCUS, TimerField.REST, TimerField.ROUNDS), fields)
    }

    @Test
    fun `countdown lengths read naturally`() {
        assertEquals("45 min", countdownLength(45))
        assertEquals("1 hour", countdownLength(60))
        assertEquals("1½ hours", countdownLength(90))
        assertEquals("4 hours", countdownLength(240))
    }

    @Test
    fun `choices step round and an unknown value starts at the first`() {
        assertEquals(30, TimerSettings.next(TimerSettings.FOCUS_CHOICES, 25))
        assertEquals(15, TimerSettings.next(TimerSettings.FOCUS_CHOICES, 50))
        assertEquals(15, TimerSettings.next(TimerSettings.FOCUS_CHOICES, 7))
    }

    @Test
    fun `settings become the engine's plan with the 15-min long break`() {
        assertEquals(
            TimerPlan.Pomodoro(focusMs = 25 * 60_000L, shortBreakMs = 5 * 60_000L, rounds = 4, longBreakMs = 15 * 60_000L),
            TimerSettings(mode = TimerMode.Pomodoro).toPlan(),
        )
        assertEquals(TimerPlan.Countdown(180 * 60_000L), TimerSettings(mode = TimerMode.Countdown).toPlan())
    }
}
