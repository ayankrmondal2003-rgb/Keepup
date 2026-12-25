package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings

/** The timer numbers that can be tapped to step them to the next choice. */
enum class TimerField { COUNTDOWN, FOCUS, REST, ROUNDS }

/**
 * One tile of the options sheet's timer (drawing 03b): "Focus" over "25" + "min". TalkBack reads
 * [description], "Focus: 25 min. Tap to change".
 */
data class TimerStepper(val label: String, val value: String, val unit: String, val field: TimerField) {
    val description: String get() = "$label: ${listOf(value, unit).filter { it.isNotEmpty() }.joinToString(" ")}. Tap to change"
}

/** The tiles for the chosen timer: Pomodoro's three, Countdown's length, none for the stopwatch. */
fun timerSteppers(timer: TimerSettings): List<TimerStepper> = when (timer.mode) {
    TimerMode.Stopwatch -> emptyList()
    TimerMode.Countdown -> {
        // "1½ hours" → "1½" + "hours"; "45 min" → "45" + "min".
        val (value, unit) = countdownLength(timer.countdownMinutes).split(" ", limit = 2)
        listOf(TimerStepper("Length", value, unit, TimerField.COUNTDOWN))
    }
    TimerMode.Pomodoro -> listOf(
        TimerStepper("Focus", "${timer.focusMinutes}", "min", TimerField.FOCUS),
        TimerStepper("Rest", "${timer.restMinutes}", "min", TimerField.REST),
        TimerStepper("Rounds", "${timer.rounds}", "", TimerField.ROUNDS),
    )
}

/**
 * The line under the timer strip on Record (drawing 03): "25 min focus · 5 min rest · 4 rounds".
 * Tapping it opens the options.
 */
fun timerSummary(timer: TimerSettings): String = when (timer.mode) {
    TimerMode.Stopwatch -> "Open-ended · stop when you feel done"
    TimerMode.Countdown -> "${countdownLength(timer.countdownMinutes)} of focus · ends by itself"
    TimerMode.Pomodoro -> "${timer.focusMinutes} min focus · ${timer.restMinutes} min rest · ${timer.rounds} rounds"
}

/** What the options sheet says under "Timer" when there is nothing to step (the stopwatch). */
const val STOPWATCH_NOTE = "Open-ended. Stop when you feel done."

/** "45 min", "1 hour", "1½ hours", "3 hours". */
fun countdownLength(minutes: Int): String {
    if (minutes < 60) return "$minutes min"
    val hours = minutes / 60
    val half = minutes % 60 >= 30
    return when {
        hours == 1 && !half -> "1 hour"
        half -> "$hours½ hours"
        else -> "$hours hours"
    }
}
