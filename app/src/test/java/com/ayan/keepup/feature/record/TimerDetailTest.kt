package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.model.TimerSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerDetailTest {

    @Test
    fun `the line under the strip matches the drawing`() {
        assertEquals("Open-ended · stop when you feel done", timerSummary(TimerSettings()))
        assertEquals("3 hours of focus · ends by itself", timerSummary(TimerSettings(mode = TimerMode.Countdown)))
        assertEquals("25 min focus · 5 min rest · 4 rounds", timerSummary(TimerSettings(mode = TimerMode.Pomodoro)))
    }

    @Test
    fun `the steppers are the tappable numbers`() {
        val pomodoro = timerSteppers(TimerSettings(mode = TimerMode.Pomodoro))
        assertEquals(listOf(TimerField.FOCUS, TimerField.REST, TimerField.ROUNDS), pomodoro.map { it.field })
        assertEquals("Focus: 25 min. Tap to change", pomodoro[0].description)
        assertEquals("Rounds: 4. Tap to change", pomodoro[2].description)
        val countdown = timerSteppers(TimerSettings(mode = TimerMode.Countdown, countdownMinutes = 90)).single()
        assertEquals(listOf("Length", "1½", "hours"), listOf(countdown.label, countdown.value, countdown.unit))
        assertEquals(emptyList<TimerStepper>(), timerSteppers(TimerSettings()))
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
