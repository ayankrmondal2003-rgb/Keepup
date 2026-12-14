package com.ayan.keepup.feature.recording

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.BatteryManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.domain.model.AmbientSound
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.clickable
import com.ayan.keepup.core.designsystem.component.PillButton
import com.ayan.keepup.core.designsystem.component.PillButtonSize
import com.ayan.keepup.core.designsystem.component.PillButtonVariant
import com.ayan.keepup.core.designsystem.component.ProgressDots
import com.ayan.keepup.core.designsystem.component.RecordingIndicator
import com.ayan.keepup.core.designsystem.component.RecordingRoundButton
import com.ayan.keepup.core.designsystem.component.RecordingStopButton
import com.ayan.keepup.core.designsystem.component.RecordingTimerText
import com.ayan.keepup.core.designsystem.component.StatusChip
import com.ayan.keepup.core.designsystem.component.StickyNote
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.designsystem.theme.RecordingColors
import com.ayan.keepup.data.camera.CameraProblem
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingProblem
import com.ayan.keepup.domain.recording.RecordingState
import kotlinx.coroutines.delay

/**
 * Recording (03_Recording.html): dark and quiet.
 *
 * - The screen dims 5 s after the last touch (window brightness ~1 %) when "Dim screen"
 *   is on. While dimmed, the first tap only wakes it, so a stray touch can't stop the session.
 * - The screen stays on while this screen is open; leaving the app pauses the session.
 * - Back stops the session (it is kept, never thrown away). Once it has stopped, the
 *   recap screen takes over via [onFinished].
 */
@Composable
fun RecordingScreen(
    subject: String,
    intention: String?,
    onFinished: (sessionId: Long) -> Unit,
    onLeave: () -> Unit,
    viewModel: RecordingViewModel = hiltViewModel(),
) {
    val engine by viewModel.engine.collectAsStateWithLifecycle()
    val setupProblem by viewModel.setupProblem.collectAsStateWithLifecycle()
    val goal by viewModel.goal.collectAsStateWithLifecycle()
    val dimSetting by viewModel.dimScreen.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = LocalContext.current.findActivity()

    // Start once the screen is shown. The camera is tied to this screen's lifecycle.
    LaunchedEffect(Unit) { viewModel.begin(lifecycleOwner, subject, intention) }

    KeepScreenOnWithLightBars(activity)

    // Leaving the app (home button, another app on top) pauses: the current segment
    // is closed cleanly and Resume is offered on return. No foreground service yet.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && activity?.isChangingConfigurations != true) viewModel.onBackgrounded()
            if (event == Lifecycle.Event.ON_START) viewModel.onForegrounded()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Keep the camera across an Activity re-creation; the screen comes straight back.
            if (activity?.isChangingConfigurations != true) viewModel.releaseCamera()
        }
    }

    // ---- dimming ----
    // Every touch bumps this counter, which restarts the 5-second countdown.
    var touches by remember { mutableIntStateOf(0) }
    var dimmed by remember { mutableStateOf(false) }
    val canDim = dimSetting && setupProblem == null && engine is RecordingState.Active
    LaunchedEffect(touches, canDim) {
        dimmed = false
        if (canDim) {
            delay(DIM_AFTER_MS)
            dimmed = true
        }
    }
    ScreenBrightness(activity, dimmed)
    val isDimmed by rememberUpdatedState(dimmed)

    BackHandler {
        when (engine) {
            is RecordingState.Active -> viewModel.stop()
            is RecordingState.Finished -> Unit // already on its way to the recap
            RecordingState.Idle -> onLeave()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(RecordingColors.Background)
            // Watch every touch before the buttons see it. If the screen was dimmed,
            // swallow the whole gesture: it only wakes the screen.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val wasDimmed = isDimmed
                    touches++
                    if (wasDimmed) {
                        down.consume()
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 36.dp),
    ) {
        val problem = setupProblem
        val state = engine
        when {
            problem != null -> CenteredColumn {
                SetupProblemView(
                    problem,
                    onRetry = { viewModel.begin(lifecycleOwner, subject, intention, retry = true) },
                    onLeave = onLeave,
                )
            }
            state is RecordingState.Active -> ActiveLayout(state, goal, dimmed, viewModel)
            state is RecordingState.Finished -> {
                CenteredColumn { Message("saving…") }
                LaunchedEffect(state.sessionId) { viewModel.openRecap(onFinished) }
            }
            else -> CenteredColumn { Message("getting the camera ready…") }
        }
    }
}

/** The mockup: status row on top, timer block in the middle, chip + buttons at the bottom. */
@Composable
private fun ActiveLayout(state: RecordingState.Active, goal: GoalProgress, dimmed: Boolean, viewModel: RecordingViewModel) {
    // Re-read the clock 4× a second; the engine itself only changes on events.
    val now by produceState(viewModel.nowElapsedMs(), state) {
        while (true) {
            value = viewModel.nowElapsedMs()
            delay(250)
        }
    }
    val sessionMs = state.creditedMsAt(now)
    // Stopwatch: time studied. Countdown: time to go. Pomodoro: rounds, and the break countdown.
    val display = timerDisplay(state.subject, state.timer, sessionMs, now)
    // Counting down rounds up, so 0:00:00 shows only when the time is really up.
    val totalSeconds = if (display.countsDown) (display.bigMs + 999) / 1000 else display.bigMs / 1000
    val battery = rememberBatteryPercent()
    val soundPill by viewModel.soundPill.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            if (state.phase == RecordingPhase.RECORDING) {
                RecordingIndicator("recording softly")
            } else {
                Text(phaseLabel(state), style = FocusType.StatusPill, color = RecordingColors.Secondary)
            }
            // The mockup's "rain sounds" pill, shown when a sound was picked; tap = off/on.
            soundPill?.let { pill ->
                StatusChip(
                    pill.text,
                    icon = when (pill.sound) {
                        AmbientSound.LoFi -> FocusIcons.LoFi
                        AmbientSound.Cafe -> FocusIcons.Cafe
                        else -> FocusIcons.Rain
                    },
                    contentColor = if (pill.muted) RecordingColors.Muted else RecordingColors.Secondary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize() // a 48 dp touch target around the small pill
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Switch,
                            onClickLabel = if (pill.muted) "turn the sound on" else "turn the sound off",
                            onClick = viewModel::toggleSound,
                        ),
                )
            }
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(display.line, style = FocusType.HandRecording, color = RecordingColors.Accent, textAlign = TextAlign.Center)
            RecordingTimerText(
                "%d:%02d".format(totalSeconds / 3600, (totalSeconds / 60) % 60),
                ":%02d".format(totalSeconds % 60),
            )
            // Pomodoro: one dot per round. Otherwise: quarters of today's goal.
            ProgressDots(display.roundDots ?: goalDots(goal.progressWith(sessionMs)), Modifier.padding(top = 4.dp))
            state.intention?.let {
                StickyNote(
                    color = RecordingColors.Surface,
                    shape = FocusShapes.StickyNoteDark,
                    rotationDegrees = -1.5f,
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                    maxContentWidth = 280.dp,
                    modifier = Modifier.padding(top = 22.dp),
                ) {
                    Text(it, style = FocusType.HandNote, color = RecordingColors.Text, textAlign = TextAlign.Center)
                }
            }
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            // Only true statements: a problem if there is one, otherwise the screen and battery.
            val chip = state.problem?.let(::problemText)
                ?: listOfNotNull(if (dimmed) "screen resting" else null, battery?.let { "battery $it%" }).joinToString(" · ")
            if (chip.isNotEmpty()) StatusChip(chip)
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.isPaused) {
                    RecordingRoundButton(FocusIcons.Play, "Resume", viewModel::resume)
                } else {
                    RecordingRoundButton(FocusIcons.Pause, "Pause", viewModel::pause)
                }
                RecordingStopButton(viewModel::stop, contentDescription = "End session")
                val onBreak = state.pauseReason == PauseReason.BREAK
                RecordingRoundButton(
                    FocusIcons.Cup,
                    if (onBreak) "End break" else "Take a break",
                    if (onBreak) viewModel::resume else viewModel::takeBreak,
                    iconSize = 20.dp,
                )
            }
        }
    }
}

private fun phaseLabel(state: RecordingState.Active): String = when (state.phase) {
    RecordingPhase.STARTING -> "getting ready"
    RecordingPhase.RECORDING -> "recording softly"
    RecordingPhase.PAUSING -> "pausing…"
    RecordingPhase.STOPPING -> "saving…"
    RecordingPhase.PAUSED -> when (state.pauseReason) {
        PauseReason.BREAK -> "on a break"
        PauseReason.BACKGROUND -> "paused while you were away"
        else -> "paused"
    }
}

@Composable
private fun CenteredColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun SetupProblemView(problem: SetupProblem, onRetry: () -> Unit, onLeave: () -> Unit) {
    val text = when (problem) {
        is SetupProblem.Camera -> when (problem.problem) {
            CameraProblem.IN_USE -> "another app is using the camera. close it, then try again."
            CameraProblem.DISABLED -> "the camera is turned off on this phone right now."
            CameraProblem.UNAVAILABLE -> "the camera couldn't be opened."
        }
        is SetupProblem.LowStorage ->
            "only ${problem.freeMb} MB free. free up some space so the recording has room, then try again."
        SetupProblem.SessionEnded -> "this session ended when the app closed. its time is saved on Home."
    }
    Message(text)
    if (problem !is SetupProblem.SessionEnded) {
        PillButton("Try again", onRetry, variant = PillButtonVariant.Secondary, size = PillButtonSize.Small)
    }
    PillButton("Back", onLeave, variant = PillButtonVariant.Dark, size = PillButtonSize.Small)
}

@Composable
private fun Message(text: String) {
    Text(text, style = FocusType.StatusPill, color = RecordingColors.Secondary, textAlign = TextAlign.Center)
}

private fun problemText(problem: RecordingProblem): String = when (problem) {
    RecordingProblem.CAMERA_NOT_READY -> "the camera isn't ready · tap resume to try again"
    RecordingProblem.PERMISSION_MISSING -> "keepup needs camera access · allow it in settings, then resume"
    RecordingProblem.CAMERA_IN_USE -> "another app took the camera · close it, then resume"
    RecordingProblem.CAMERA_LOST -> "the camera stopped · your time is saved · tap resume"
    RecordingProblem.RECORDING_FAILED -> "recording kept failing · your time is saved · tap resume"
}

// ---- window helpers ----

/**
 * While this screen is open: screen kept awake (if it turned off, Android would close
 * the camera) and light status/navigation bar icons on the dark background. Both are
 * put back when the screen closes. (Portrait is locked for the whole app in the manifest.)
 */
@Composable
private fun KeepScreenOnWithLightBars(activity: Activity?) {
    DisposableEffect(activity) {
        if (activity == null) return@DisposableEffect onDispose { }
        val window = activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val lightStatus = bars.isAppearanceLightStatusBars
        val lightNavigation = bars.isAppearanceLightNavigationBars
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            bars.isAppearanceLightStatusBars = lightStatus
            bars.isAppearanceLightNavigationBars = lightNavigation
        }
    }
}

/**
 * Sets this window's brightness to ~1 % while [dimmed] (only our app's window: the
 * phone's own brightness setting is untouched) and restores it otherwise and on leaving.
 */
@Composable
private fun ScreenBrightness(activity: Activity?, dimmed: Boolean) {
    val original = remember(activity) { activity?.window?.attributes?.screenBrightness }
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val target = if (dimmed) DIM_BRIGHTNESS else (original ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        if (window.attributes.screenBrightness != target) {
            window.attributes = window.attributes.apply { screenBrightness = target }
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                window.attributes = window.attributes.apply {
                    screenBrightness = original ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }
}

/** Battery level in %, refreshed every minute (null if the phone won't say). */
@Composable
private fun rememberBatteryPercent(): Int? {
    val context = LocalContext.current
    val percent by produceState<Int?>(null, context) {
        val manager = context.getSystemService(BatteryManager::class.java)
        while (true) {
            value = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
            delay(60_000)
        }
    }
    return percent
}

/** The Activity behind a Compose context (needed for window flags and brightness). */
private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val DIM_AFTER_MS = 5_000L
private const val DIM_BRIGHTNESS = 0.01f
