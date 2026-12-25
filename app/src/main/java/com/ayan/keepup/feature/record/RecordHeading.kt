package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.recording.BreakKind
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingProblem
import com.ayan.keepup.domain.recording.RecordingState
import com.ayan.keepup.domain.recording.TimerStatus

/**
 * The top of the Record screen during a session: the pill ("Recording"), the focus
 * timer under it, the line under that and, for Pomodoro, the rounds as a bar.
 * @property paused the pill shows a grey dot and the controls offer Resume.
 */
data class RecordHeading(
    val pill: String,
    val paused: Boolean,
    val time: String,
    val line: String,
    val rounds: RoundsBar? = null,
)

/** Pomodoro's rounds as a [SegmentBar]: [count] parts, [done] of them full, the next one [part] full (0..1). */
data class RoundsBar(val count: Int, val done: Int, val part: Float)

/**
 * What the heading shows at [nowElapsedMs].
 * - Stopwatch: time studied, "Time-lapse" (Figma's line).
 * - Countdown: focus time still to go, "Countdown · 3 hours".
 * - Pomodoro: time studied and "Round 2 of 4 · 13 min left"; during a break the timer
 *   counts the break down.
 * A problem, a pause or saving replace the line.
 */
fun recordHeading(state: RecordingState.Active, nowElapsedMs: Long): RecordHeading {
    val focusMs = state.creditedMsAt(nowElapsedMs)
    val timer = state.timer
    val breakLeft = timer.breakLeftMs(nowElapsedMs)
    // A Pomodoro break (a picked break has its own screen, see breakScreen).
    val onTimedBreak = (timer.breakKind == BreakKind.SHORT || timer.breakKind == BreakKind.LONG) && breakLeft != null

    // Counting down rounds up, so 0:00 shows only when the time is really up.
    val time = when {
        onTimedBreak -> clock(breakLeft!!, roundUp = true)
        timer.plan is TimerPlan.Countdown -> clock(timer.countdownLeftMs(focusMs) ?: 0, roundUp = true)
        else -> clock(focusMs, roundUp = false)
    }

    val paused = state.isPaused
    val pill = when {
        state.phase == RecordingPhase.STOPPING -> "Saving"
        paused && state.pauseReason == PauseReason.BREAK -> "On a break"
        paused -> "Paused"
        else -> "Recording"
    }

    val timerLine = when (val plan = timer.plan) {
        TimerPlan.Stopwatch -> "Time-lapse"
        is TimerPlan.Countdown -> "Countdown · ${countdownLength((plan.focusMs / 60_000).toInt())}"
        is TimerPlan.Pomodoro -> when {
            onTimedBreak && timer.breakKind == BreakKind.SHORT -> "Short break · round ${timer.round + 1} next"
            onTimedBreak -> "Long break · all ${plan.rounds} rounds done"
            timer.allRoundsDone -> "All ${plan.rounds} rounds done"
            else -> "Round ${timer.round} of ${plan.rounds} · ${minutesLeft(timer.roundLeftMs(focusMs) ?: 0)}"
        }
    }
    val line = when {
        state.problem != null -> problemText(state.problem)
        state.phase == RecordingPhase.STOPPING -> "Saving your session…"
        onTimedBreak -> timerLine
        paused && state.pauseReason == PauseReason.BACKGROUND -> "Paused while you were away"
        paused && state.pauseReason == PauseReason.BREAK -> "Tap Resume when you're back"
        paused -> "Recording is paused"
        else -> timerLine
    }
    return RecordHeading(pill, paused, time, line, roundsBar(timer, focusMs, onTimedBreak))
}

/** The rounds bar: rounds done, then the share of the current round; full once all are done. */
private fun roundsBar(timer: TimerStatus, focusMs: Long, onTimedBreak: Boolean): RoundsBar? {
    val plan = timer.plan as? TimerPlan.Pomodoro ?: return null
    return when {
        timer.allRoundsDone -> RoundsBar(plan.rounds, plan.rounds, 0f)
        // During a break [TimerStatus.round] is the round just finished.
        onTimedBreak -> RoundsBar(plan.rounds, timer.round.coerceAtMost(plan.rounds), 0f)
        else -> {
            val left = timer.roundLeftMs(focusMs) ?: plan.focusMs
            val part = if (plan.focusMs > 0) 1f - left.toFloat() / plan.focusMs else 0f
            RoundsBar(plan.rounds, (timer.round - 1).coerceIn(0, plan.rounds), part.coerceIn(0f, 1f))
        }
    }
}

/** "1:02:45" read out: "1 hour 2 minutes 45 seconds" (TalkBack on the resting screen). */
fun spokenClock(text: String): String {
    val parts = text.split(":").mapNotNull { it.toIntOrNull() }
    val (h, m, s) = when (parts.size) {
        3 -> Triple(parts[0], parts[1], parts[2])
        2 -> Triple(0, parts[0], parts[1])
        else -> return text
    }
    fun unit(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"
    return listOfNotNull(
        unit(h, "hour").takeIf { h > 0 },
        unit(m, "minute").takeIf { m > 0 || h > 0 },
        unit(s, "second"),
    ).joinToString(" ")
}

/** "0:42", "12:45", "1:02:45". */
fun clock(ms: Long, roundUp: Boolean): String {
    val total = if (roundUp) (ms + 999) / 1000 else ms / 1000
    val h = total / 3600
    val m = (total / 60) % 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** "12 min left", rounded up, so the last minute still says "1 min left"; "almost there" at the end. */
fun minutesLeft(ms: Long): String {
    if (ms <= 0) return "almost there"
    return "${(ms + 59_999) / 60_000} min left"
}

private fun problemText(problem: RecordingProblem): String = when (problem) {
    RecordingProblem.CAMERA_NOT_READY -> "The camera isn't ready. Tap Resume to try again."
    RecordingProblem.PERMISSION_MISSING -> "Stoic needs camera access. Allow it in Settings, then tap Resume."
    RecordingProblem.CAMERA_IN_USE -> "Another app took the camera. Close it, then tap Resume."
    RecordingProblem.CAMERA_LOST -> "The camera stopped. Your time is saved. Tap Resume."
    RecordingProblem.RECORDING_FAILED -> "Recording kept failing. Your time is saved. Tap Resume."
}
