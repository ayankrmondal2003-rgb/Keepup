package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.recording.BreakKind
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingState
import kotlin.math.ceil

/** The break page over the camera (drawing 03f; "Break complete" is the same page). */
sealed interface BreakScreen {
    /**
     * "On a break": the time left as [minutes]:[seconds] ("04", "32"), [lengthLine] under it
     * ("of 5 min"), [line] under the title, and [ticksLeft] of the ring's 60 ticks still sage.
     * [resumeLabel] ends the break early.
     */
    data class Countdown(
        val minutes: String,
        val seconds: String,
        val lengthLine: String,
        val ticksLeft: Int,
        val line: String,
        val resumeLabel: String,
    ) : BreakScreen {
        val time: String get() = "$minutes:$seconds"
    }

    /** "Break complete": a picked break is over; recording waits for "Resume recording". */
    data class Complete(val lengthLine: String) : BreakScreen
}

/** The break lengths in the "Take a break" sheet. */
val BREAK_CHOICES_MINUTES = listOf(5, 10, 15)

/** The tick ring's ticks (README 6, `TickRing`). */
const val BREAK_TICKS = 60

/**
 * Which break page to show at [nowElapsedMs], or null when the session isn't on a break.
 * [pickedMinutes] is the length picked in the sheet (the engine keeps only the end).
 * Picked breaks wait for the user when they're over; Pomodoro breaks carry on by themselves.
 */
fun breakScreen(state: RecordingState.Active, nowElapsedMs: Long, pickedMinutes: Int): BreakScreen? {
    if (state.pauseReason != PauseReason.BREAK) return null
    val timer = state.timer
    val pomodoro = timer.plan as? TimerPlan.Pomodoro
    val lengthMs = when (timer.breakKind) {
        BreakKind.SHORT -> pomodoro?.shortBreakMs
        BreakKind.LONG -> pomodoro?.longBreakMs
        BreakKind.PICKED, null -> null
    } ?: (pickedMinutes * 60_000L)
    val lengthLine = "of ${lengthMs / 60_000} min"
    if (timer.breakComplete) return BreakScreen.Complete(lengthLine)
    val kind = timer.breakKind ?: return null
    val left = timer.breakLeftMs(nowElapsedMs) ?: return null
    // Rounds up, so 00:00 shows only when the time is really up.
    val totalSeconds = (left + 999) / 1000
    val line = when (kind) {
        BreakKind.PICKED -> "Recording is paused."
        BreakKind.SHORT -> "Recording is paused. Round ${timer.round + 1} starts by itself."
        BreakKind.LONG -> "All ${pomodoro?.rounds ?: timer.round} rounds done. The session ends after this break."
    }
    // A tick goes grey after each 1/60 of the break.
    val ticks = if (lengthMs > 0) ceil(left.toDouble() / lengthMs * BREAK_TICKS).toInt().coerceIn(0, BREAK_TICKS) else 0
    return BreakScreen.Countdown(
        minutes = "%02d".format(totalSeconds / 60),
        seconds = "%02d".format(totalSeconds % 60),
        lengthLine = lengthLine,
        ticksLeft = ticks,
        line = line,
        resumeLabel = if (kind == BreakKind.LONG) "Keep going" else "Resume now",
    )
}
