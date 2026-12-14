package com.ayan.keepup.feature.recording

import com.ayan.keepup.core.designsystem.component.DotState
import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.recording.BreakKind
import com.ayan.keepup.domain.recording.TimerStatus

/**
 * What the timer block on the recording screen shows.
 * @property line the Caveat line above the big timer.
 * @property bigMs the time in the big Fraunces timer.
 * @property roundDots Pomodoro rounds for the dots; null = the usual daily-goal dots.
 * @property countsDown the big timer counts down (a countdown or a break) rather than up.
 */
data class TimerDisplay(val line: String, val bigMs: Long, val roundDots: List<DotState>?, val countsDown: Boolean = false)

/**
 * - Stopwatch: the subject, and the time studied.
 * - Countdown: the subject, and the focus time still to go (it counts down).
 * - Pomodoro: "round 2 of 4 · 12 min left" over the time studied (as in the mockup), dots =
 *   rounds; during a break the big timer counts the break down.
 */
fun timerDisplay(subject: String, timer: TimerStatus, focusMs: Long, nowElapsedMs: Long): TimerDisplay =
    when (val plan = timer.plan) {
        TimerPlan.Stopwatch -> TimerDisplay(subject, focusMs, null)
        is TimerPlan.Countdown -> TimerDisplay(subject, timer.countdownLeftMs(focusMs) ?: 0, null, countsDown = true)
        is TimerPlan.Pomodoro -> {
            val dots = roundDots(timer, plan.rounds)
            val breakLeft = timer.breakLeftMs(nowElapsedMs)
            when {
                timer.breakKind == BreakKind.SHORT && breakLeft != null ->
                    TimerDisplay("short break · round ${timer.round + 1} next", breakLeft, dots, countsDown = true)
                timer.breakKind == BreakKind.LONG && breakLeft != null ->
                    TimerDisplay("long break · all ${plan.rounds} rounds done", breakLeft, dots, countsDown = true)
                timer.allRoundsDone -> TimerDisplay("all ${plan.rounds} rounds done", focusMs, dots)
                else -> {
                    val left = timer.roundLeftMs(focusMs) ?: 0
                    TimerDisplay("round ${timer.round} of ${plan.rounds} · ${minutesLeft(left)}", focusMs, dots)
                }
            }
        }
    }

/** One dot per round: finished rounds filled, the current one faded, the rest empty rings. */
fun roundDots(timer: TimerStatus, rounds: Int): List<DotState> = List(rounds) { i ->
    val roundNumber = i + 1
    val currentIsDone = timer.breakKind != null || timer.allRoundsDone
    when {
        roundNumber < timer.round -> DotState.Done
        roundNumber == timer.round -> if (currentIsDone) DotState.Done else DotState.Current
        else -> DotState.Upcoming
    }
}

/** "12 min left", rounded up, so the last minute still says "1 min left"; "almost there" at the end. */
fun minutesLeft(ms: Long): String {
    if (ms <= 0) return "almost there"
    val minutes = (ms + 59_999) / 60_000
    return "$minutes min left"
}
