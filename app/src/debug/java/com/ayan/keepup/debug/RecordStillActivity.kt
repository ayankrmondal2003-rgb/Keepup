package com.ayan.keepup.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.DarkScreen
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerPlan
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.model.VideoQuality
import com.ayan.keepup.feature.record.VideoQualityUi
import com.ayan.keepup.domain.recording.BreakKind
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingProblem
import com.ayan.keepup.domain.recording.RecordingState
import com.ayan.keepup.domain.recording.TimerStatus
import com.ayan.keepup.feature.record.DoNotDisturbSheet
import com.ayan.keepup.feature.record.LockModeSheet
import com.ayan.keepup.feature.record.Notice
import com.ayan.keepup.feature.record.RecordActions
import com.ayan.keepup.feature.record.RecordLayout
import com.ayan.keepup.feature.record.RecordPhase
import com.ayan.keepup.feature.record.RecordPreferencesActions
import com.ayan.keepup.feature.record.RecordPreferencesSheet
import com.ayan.keepup.feature.record.RecordPreferencesUi
import com.ayan.keepup.feature.record.RecordUi
import com.ayan.keepup.feature.record.SoundPillUi
import com.ayan.keepup.feature.record.breakScreen
import com.ayan.keepup.feature.record.doNotDisturbRow
import com.ayan.keepup.feature.record.recordHeading

/**
 * Debug builds only (Momentum M4): Record in every state over a plain placeholder instead of the
 * live camera, so stills never show the person in front of the phone. Made-up sessions, never
 * the app's own.
 *   adb shell am start -S -n com.ayan.keepup/.debug.RecordStillActivity --es show <state>
 * States: ready, readycountdown, readystopwatch, readyfhd, prefs, prefscountdown, prefsstopwatch, prefssession, prefsquality, prefsquality720, prefsnofhd,
 * prefsold, session, stopwatch, countdown, paused, away, problem, soundoff, saving, resting,
 * restingbreak, breaksheet, break, shortbreak, longbreak, complete, dnd, dndpinned, lock,
 * permission, lowstorage.
 */
class RecordStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        applyStillWindow(lightPages = false) // the camera screens are always dark
        super.onCreate(savedInstanceState)
        val show = intent.getStringExtra("show") ?: "ready"
        setContent { StoicTheme(uiScale = stillUiScale(), light = stillLight()) { DarkScreen { Still(show) } } }
    }
}

private const val MINUTE = 60_000L
private val POMODORO = TimerSettings(mode = TimerMode.Pomodoro)
private val POMODORO_PLAN = POMODORO.toPlan() as TimerPlan.Pomodoro

/** A made-up session: [focusMs] already recorded, nothing open. */
private fun session(
    focusMs: Long,
    timer: TimerStatus = TimerStatus(POMODORO_PLAN, round = 2),
    phase: RecordingPhase = RecordingPhase.RECORDING,
    reason: PauseReason? = null,
    problem: RecordingProblem? = null,
) = RecordingState.Active(
    sessionId = 1, subject = "Study", intention = null, phase = phase,
    creditedMsBeforeCurrentSegment = focusMs, currentSegmentStartedAtMs = null, currentSegmentStoppedAtMs = null,
    pauseReason = reason, problem = problem, segmentCount = 1, timer = timer,
)

@Composable
private fun Still(show: String) {
    val now = 1_000_000L
    val rain = SoundPillUi(AmbientSound.Rain, muted = false)
    val ready = RecordUi(RecordPhase.Ready, canSwitchCamera = true, timer = POMODORO, soundChoice = AmbientSound.Rain)

    fun inSession(state: RecordingState.Active, sound: SoundPillUi? = rain, dimmed: Boolean = false, picked: Int = 5) = RecordUi(
        phase = if (state.isPaused) RecordPhase.Paused else RecordPhase.Recording,
        heading = recordHeading(state, now),
        sound = sound,
        dimmed = dimmed,
        breakScreen = breakScreen(state, now, picked),
    )
    val round2 = session(37 * MINUTE + 24_000)
    fun onBreak(kind: BreakKind, leftMs: Long, complete: Boolean = false, round: Int = 2) = session(
        50 * MINUTE,
        TimerStatus(
            if (kind == BreakKind.PICKED) TimerPlan.Stopwatch else POMODORO_PLAN,
            round = round, breakKind = kind, breakEndsAtMs = now + leftMs, breakComplete = complete,
        ),
        RecordingPhase.PAUSED,
        PauseReason.BREAK,
    )

    val prefsUi = RecordPreferencesUi(
        doNotDisturb = doNotDisturbRow(supported = true, wanted = true, accessGranted = true),
        lockMode = false,
        dimScreen = true,
        timer = POMODORO,
        sound = AmbientSound.Rain,
        timerEditable = true,
    )

    when (show) {
        "ready" -> Screen(ready)
        "readycountdown" -> Screen(ready.copy(timer = TimerSettings(mode = TimerMode.Countdown, countdownMinutes = 90), soundChoice = AmbientSound.Silence))
        "readystopwatch" -> Screen(ready.copy(timer = TimerSettings(), soundChoice = AmbientSound.LoFi, canSwitchCamera = false, cameraLabel = "Front camera · 720p"))
        "prefs" -> Screen(ready) { Prefs(prefsUi) }
        "prefscountdown" -> Screen(ready) {
            Prefs(prefsUi.copy(timer = TimerSettings(mode = TimerMode.Countdown, countdownMinutes = 90), sound = AmbientSound.Cafe, lockMode = true))
        }
        "prefsstopwatch" -> Screen(ready) { Prefs(prefsUi.copy(timer = TimerSettings(), sound = AmbientSound.Silence)) }
        "prefssession" -> Screen(inSession(round2)) { Prefs(prefsUi.copy(timerEditable = false)) }
        // Video quality (not drawn, for the owner's stills): 720p, 1080p, a camera without 1080p.
        "prefsquality" -> Screen(ready.copy(cameraLabel = "Rear camera · 1080p")) {
            Prefs(prefsUi.copy(quality = VideoQualityUi(VideoQuality.FHD, fhdOnThisCamera = true)))
        }
        "prefsquality720" -> Screen(ready) { Prefs(prefsUi.copy(quality = VideoQualityUi(VideoQuality.HD, fhdOnThisCamera = true))) }
        "prefsnofhd" -> Screen(ready.copy(cameraLabel = "Front camera · 720p")) {
            Prefs(prefsUi.copy(quality = VideoQualityUi(VideoQuality.FHD, fhdOnThisCamera = false)))
        }
        "readyfhd" -> Screen(ready.copy(cameraLabel = "Rear camera · 1080p"))
        "prefsold" -> Screen(ready) {
            Prefs(prefsUi.copy(doNotDisturb = doNotDisturbRow(supported = false, wanted = false, accessGranted = false)))
        }
        "session" -> Screen(inSession(round2))
        "stopwatch" -> Screen(inSession(session(12 * MINUTE + 45_000, TimerStatus(TimerPlan.Stopwatch)), sound = null))
        "countdown" -> Screen(inSession(session(60 * MINUTE, TimerStatus(TimerPlan.Countdown(90 * MINUTE))), sound = SoundPillUi(AmbientSound.Cafe, false)))
        "paused" -> Screen(inSession(session(37 * MINUTE + 24_000, phase = RecordingPhase.PAUSED, reason = PauseReason.USER)))
        "away" -> Screen(inSession(session(37 * MINUTE + 24_000, phase = RecordingPhase.PAUSED, reason = PauseReason.BACKGROUND)))
        "problem" -> Screen(
            inSession(session(37 * MINUTE + 24_000, phase = RecordingPhase.PAUSED, reason = PauseReason.PROBLEM, problem = RecordingProblem.CAMERA_IN_USE)),
        )
        "soundoff" -> Screen(inSession(round2, sound = SoundPillUi(AmbientSound.Rain, muted = true)))
        "saving" -> Screen(inSession(session(37 * MINUTE + 24_000, phase = RecordingPhase.STOPPING)))
        "resting" -> Screen(inSession(round2, dimmed = true))
        "restingbreak" -> Screen(inSession(onBreak(BreakKind.PICKED, 4 * MINUTE + 32_000), dimmed = true))
        "breaksheet" -> Screen(inSession(round2).copy(breakMenuMinutes = 5))
        "break" -> Screen(inSession(onBreak(BreakKind.PICKED, 4 * MINUTE + 32_000)))
        "shortbreak" -> Screen(inSession(onBreak(BreakKind.SHORT, 3 * MINUTE + 10_000)))
        "longbreak" -> Screen(inSession(onBreak(BreakKind.LONG, 12 * MINUTE, round = 4)))
        "complete" -> Screen(inSession(onBreak(BreakKind.PICKED, 0, complete = true), picked = 10))
        "dnd" -> Screen(ready) { DoNotDisturbSheet(onAllow = {}, onNotNow = {}) }
        "dndpinned" -> Screen(inSession(round2)) { DoNotDisturbSheet(onAllow = {}, onNotNow = {}, pinned = true) }
        "lock" -> Screen(ready) { LockModeSheet(onTurnOn = {}, onNotNow = {}) }
        "permission" -> Box(Modifier.fillMaxSize().background(StoicColors.Background)) {
            Notice(
                "Stoic films your desk while you focus, so it needs the camera. The video stays on your phone.",
                "Allow camera", {}, {},
            )
        }
        "lowstorage" -> Box(Modifier.fillMaxSize().background(StoicColors.Background)) {
            Notice("Only 120 MB free. Free up some space so the recording has room, then try again.", "Try again", {}, {})
        }
        else -> Screen(ready)
    }
}

/** Record over the placeholder, with [sheet] (if any) at the bottom over the camera's scrim. */
@Composable
private fun Screen(ui: RecordUi, sheet: (@Composable () -> Unit)? = null) {
    Box(Modifier.fillMaxSize()) {
        RecordLayout(ui, RecordActions()) { CameraPlaceholder() }
        if (sheet != null) {
            Box(Modifier.fillMaxSize().background(StoicColors.ScrimCamera))
            Box(Modifier.align(Alignment.BottomCenter)) { sheet() }
        }
    }
}

@Composable
private fun Prefs(ui: RecordPreferencesUi) = RecordPreferencesSheet(ui, RecordPreferencesActions())

/** Stands in for the camera: a plain, mid-dark gradient (no picture of anyone). */
@Composable
private fun CameraPlaceholder() {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(StoicColors.Raised, StoicColors.Surface, StoicColors.Raised))),
    )
}
