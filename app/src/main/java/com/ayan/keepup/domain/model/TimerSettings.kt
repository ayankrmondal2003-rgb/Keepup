package com.ayan.keepup.domain.model

/** The three timers on "Set the mood". */
enum class TimerMode(val label: String) {
    /** Open-ended: stop when you feel done. */
    Stopwatch("Stopwatch"),

    /** Ends by itself after a set amount of focus time. */
    Countdown("Countdown"),

    /** Focus rounds with short breaks, a long break after the last round, then the end. */
    Pomodoro("Pomodoro"),
}

/**
 * The timer chosen on "Set the mood" (remembered for next time). Only the minutes are
 * stored; [toPlan] turns them into what the recording engine runs.
 */
data class TimerSettings(
    val mode: TimerMode = TimerMode.Stopwatch,
    val countdownMinutes: Int = DEFAULT_COUNTDOWN_MINUTES,
    val focusMinutes: Int = DEFAULT_FOCUS_MINUTES,
    val restMinutes: Int = DEFAULT_REST_MINUTES,
    val rounds: Int = DEFAULT_ROUNDS,
) {
    fun toPlan(): TimerPlan = when (mode) {
        TimerMode.Stopwatch -> TimerPlan.Stopwatch
        TimerMode.Countdown -> TimerPlan.Countdown(focusMs = countdownMinutes * MINUTE_MS)
        TimerMode.Pomodoro -> TimerPlan.Pomodoro(
            focusMs = focusMinutes * MINUTE_MS,
            shortBreakMs = restMinutes * MINUTE_MS,
            rounds = rounds,
            longBreakMs = LONG_BREAK_MINUTES * MINUTE_MS,
        )
    }

    companion object {
        // The defaults are the mockup's: "3 hours, gently" and "25 min focus, 5 min rest, 4 rounds".
        const val DEFAULT_COUNTDOWN_MINUTES = 180
        const val DEFAULT_FOCUS_MINUTES = 25
        const val DEFAULT_REST_MINUTES = 5
        const val DEFAULT_ROUNDS = 4

        /** After the last round (owner's choice: 15 minutes, then the session ends). */
        const val LONG_BREAK_MINUTES = 15

        /** What tapping a number on Set the mood steps through. */
        val COUNTDOWN_CHOICES = listOf(30, 45, 60, 90, 120, 180, 240)
        val FOCUS_CHOICES = listOf(15, 20, 25, 30, 45, 50)
        val REST_CHOICES = listOf(3, 5, 10)
        val ROUND_CHOICES = listOf(2, 3, 4, 5, 6)

        private const val MINUTE_MS = 60_000L

        /** The value after [current] in [choices], wrapping round (or the first one). */
        fun next(choices: List<Int>, current: Int): Int {
            val i = choices.indexOf(current)
            return if (i < 0) choices.first() else choices[(i + 1) % choices.size]
        }
    }
}

/** What the recording engine runs. Times are focus (credited) time, so pauses extend them. */
sealed interface TimerPlan {
    data object Stopwatch : TimerPlan

    /** The session ends once [focusMs] of focus time is recorded. */
    data class Countdown(val focusMs: Long) : TimerPlan

    /**
     * [rounds] rounds of [focusMs] focus. Between rounds a [shortBreakMs] break, after the
     * last one a [longBreakMs] break, then the session ends. Breaks record nothing.
     */
    data class Pomodoro(val focusMs: Long, val shortBreakMs: Long, val rounds: Int, val longBreakMs: Long) : TimerPlan
}
