package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.recording.BreakKind
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingState

/** The break screens over the camera (Figma's 02c/02d and 02e). */
sealed interface BreakScreen {
    /**
     * "On a break" with the time left as [minutes]:[seconds] ("05", "00") and [line] under it.
     * [resumeLabel] is our addition (not in Figma): a way to end the break early.
     */
    data class Countdown(val minutes: String, val seconds: String, val line: String, val resumeLabel: String) : BreakScreen

    /** "Break complete": the picked break is over; recording waits for "Resume recording". */
    data object Complete : BreakScreen
}

/** The break minutes in Figma's break menu. */
val BREAK_CHOICES_MINUTES = listOf(5, 10, 15)

/**
 * Which break screen to show at [nowElapsedMs], or null when the session isn't on a break.
 * Picked breaks wait for the user when they're over; Pomodoro breaks carry on by themselves.
 */
fun breakScreen(state: RecordingState.Active, nowElapsedMs: Long): BreakScreen? {
    if (state.pauseReason != PauseReason.BREAK) return null
    val timer = state.timer
    if (timer.breakComplete) return BreakScreen.Complete
    val kind = timer.breakKind ?: return null
    val left = timer.breakLeftMs(nowElapsedMs) ?: return null
    // Rounds up, so 00:00 shows only when the time is really up.
    val totalSeconds = (left + 999) / 1000
    val rounds = (timer.plan as? TimerPlan.Pomodoro)?.rounds
    val line = when (kind) {
        BreakKind.PICKED -> "Recording is paused."
        BreakKind.SHORT -> "Recording is paused. Round ${timer.round + 1} starts by itself."
        BreakKind.LONG -> "All ${rounds ?: timer.round} rounds done. The session ends after this break."
    }
    return BreakScreen.Countdown(
        minutes = "%02d".format(totalSeconds / 60),
        seconds = "%02d".format(totalSeconds % 60),
        line = line,
        resumeLabel = if (kind == BreakKind.LONG) "Keep going" else "Resume now",
    )
}
