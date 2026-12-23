package com.ayan.keepup.feature.widget

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState

/** Whether a session is open while the widget is drawn (the app keeps running in the background). */
enum class WidgetSession { NONE, PAUSED, RECORDING }

fun widgetSession(state: RecordingState): WidgetSession = when {
    state !is RecordingState.Active -> WidgetSession.NONE
    state.phase == RecordingPhase.RECORDING || state.phase == RecordingPhase.STARTING -> WidgetSession.RECORDING
    else -> WidgetSession.PAUSED
}

/**
 * What the home-screen widget shows (Phase 3 A6): today's focus time against the daily goal,
 * the daily streak (as on Profile) and the button that opens Record.
 */
data class WidgetUi(
    /** "2h 10m", "39s", "0m". */
    val today: String,
    /** Today's share of the daily goal, 0..1. */
    val goalFraction: Float,
    /** "4h 00m to go", "Daily goal reached", or the open session. */
    val goalLine: String,
    /** "5-day streak"; null without a streak. */
    val streak: String?,
    /** "Start session", "Resume" or "Open session". */
    val button: String,
    /** The button's short form for the 2×2 widget: "Start", "Resume", "Open". */
    val shortButton: String,
)

fun widgetUi(todaySeconds: Long, dailyGoalMinutes: Int, streak: Int, session: WidgetSession): WidgetUi {
    val goalSeconds = dailyGoalMinutes.coerceAtLeast(1) * 60L
    val goalLine = when {
        session == WidgetSession.PAUSED -> "Your session is paused"
        session == WidgetSession.RECORDING -> "Recording now"
        todaySeconds >= goalSeconds -> "Daily goal reached"
        else -> "${formatStudyTime(goalSeconds - todaySeconds)} to go"
    }
    return WidgetUi(
        today = formatStudyTime(todaySeconds),
        goalFraction = (todaySeconds.toFloat() / goalSeconds).coerceIn(0f, 1f),
        goalLine = goalLine,
        streak = if (streak > 0) "$streak-day streak" else null,
        button = when (session) {
            WidgetSession.NONE -> "Start session"
            WidgetSession.PAUSED -> "Resume"
            WidgetSession.RECORDING -> "Open session"
        },
        shortButton = when (session) {
            WidgetSession.NONE -> "Start"
            WidgetSession.PAUSED -> "Resume"
            WidgetSession.RECORDING -> "Open"
        },
    )
}
