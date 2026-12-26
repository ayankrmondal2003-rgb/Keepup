package com.ayan.keepup.feature.record

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.data.camera.CameraProblem
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState
import kotlinx.coroutines.delay

/**
 * The Record tab: drawing 03 over the live camera. Start begins a session on
 * this same screen ("In session"); Stop hands it to the recap ([onFinished]). Back before
 * recording leaves ([onLeave]); Back during a session stops it (it is kept, never lost).
 */
@Composable
fun RecordScreen(
    onFinished: (sessionId: Long) -> Unit,
    onLeave: () -> Unit,
    viewModel: RecordViewModel = hiltViewModel(),
) {
    val permission = rememberCameraPermissionState()
    val activity = LocalContext.current.findActivity()
    KeepScreenOn(activity)

    Box(Modifier.fillMaxSize().background(StoicColors.Background)) {
        if (permission.isGranted) {
            CameraSession(viewModel, activity, onFinished, onLeave)
        } else {
            BackHandler(onBack = onLeave)
            Notice(
                text = "Stoic films your desk while you focus, so it needs the camera. " +
                    "The video stays on your phone.",
                primary = if (permission.isPermanentlyDenied) "Open settings" else "Allow camera",
                onPrimary = if (permission.isPermanentlyDenied) permission::openAppSettings else permission::request,
                onBack = onLeave,
            )
        }
    }
}

@Composable
private fun CameraSession(
    viewModel: RecordViewModel,
    activity: Activity?,
    onFinished: (Long) -> Unit,
    onLeave: () -> Unit,
) {
    val engine by viewModel.engine.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val lenses by viewModel.lenses.collectAsStateWithLifecycle()
    val startProblem by viewModel.startProblem.collectAsStateWithLifecycle()
    val soundMuted by viewModel.soundMuted.collectAsStateWithLifecycle()
    val doNotDisturb by viewModel.doNotDisturbUi.collectAsStateWithLifecycle()
    val doNotDisturbSheet by viewModel.doNotDisturbSheet.collectAsStateWithLifecycle()
    val lockModeSheet by viewModel.lockModeSheet.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val active = engine as? RecordingState.Active

    // ---- camera ----
    val context = LocalContext.current
    val previewView = remember {
        PreviewView(context).apply {
            // PERFORMANCE draws into a SurfaceView: the cheapest way to show the camera
            // for a long session. Nothing here rotates or clips it, so it's safe.
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var retries by remember { mutableIntStateOf(0) }
    // (Re-)bind when the screen opens, the camera is switched, or after "Try again".
    LaunchedEffect(settings.useFrontCamera, settings.videoQuality, retries) { viewModel.bindCamera(lifecycleOwner, previewView.surfaceProvider) }

    // Leaving the app (home button, another app on top) pauses: the current segment is
    // closed cleanly and Resume is offered on return. No foreground service yet.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && activity?.isChangingConfigurations != true) viewModel.onBackgrounded()
            if (event == Lifecycle.Event.ON_START) viewModel.onForegrounded()
            // Back from Android's "Do Not Disturb access" page (or the access changed meanwhile).
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshDoNotDisturbAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Keep the camera across an Activity re-creation; the screen comes straight back.
            if (activity?.isChangingConfigurations != true) viewModel.releaseCamera()
        }
    }

    // Lock mode (A4): pinned to the screen from Start to the end of the session.
    ScreenPinning(activity, pin = lockModeNow(engine, settings.lockMode))
    // Read when the DND sheet opens: Android won't open its settings over a pinned screen.
    val pinnedWhenAsked = remember(doNotDisturbSheet) { activity?.isScreenPinned() == true }

    // The session ended (Stop, the timer, or low storage): on to the recap.
    val finished = engine as? RecordingState.Finished
    if (finished != null) LaunchedEffect(finished.sessionId) { viewModel.openRecap(onFinished) }

    // ---- preferences sheet and break menu ----
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var breakMenuOpen by rememberSaveable { mutableStateOf(false) }
    val lastBreakMinutes by viewModel.lastBreakMinutes.collectAsStateWithLifecycle()
    // The menu only makes sense while recording (e.g. not after the camera stopped).
    if (breakMenuOpen && active?.phase?.let { it == RecordingPhase.RECORDING || it == RecordingPhase.STARTING } != true) breakMenuOpen = false

    // ---- dimming ----
    // Every touch bumps this counter, which restarts the 5-second countdown.
    var touches by remember { mutableIntStateOf(0) }
    var dimmed by remember { mutableStateOf(false) }
    // Re-read the clock 4× a second during a session; the engine only changes on events.
    val now by produceState(viewModel.nowElapsedMs(), active != null) {
        while (active != null) {
            value = viewModel.nowElapsedMs()
            delay(250)
        }
    }
    val onBreak = active?.let { breakScreen(it, now, pickedMinutes = lastBreakMinutes) }

    // While recording, and during a break's countdown (it may be long and nobody is
    // watching). Not when paused otherwise (e.g. after coming back to the app: Resume must
    // show), not on "Break complete", and not with a sheet or menu open.
    val canDim = settings.dimScreenWhileRecording && !sheetOpen && !doNotDisturbSheet && !lockModeSheet && !breakMenuOpen && startProblem == null &&
        active != null && (!active.isPaused || onBreak is BreakScreen.Countdown)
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
        when {
            doNotDisturbSheet -> viewModel.closeDoNotDisturbSheet(allow = false)
            lockModeSheet -> viewModel.closeLockModeSheet(turnOn = false)
            sheetOpen -> sheetOpen = false
            breakMenuOpen -> breakMenuOpen = false
            active != null -> viewModel.stop()
            finished != null -> Unit // already on its way to the recap
            else -> onLeave()
        }
    }

    val ui = RecordUi(
        phase = when {
            active == null && finished == null -> RecordPhase.Ready
            active?.isPaused == true -> RecordPhase.Paused
            else -> RecordPhase.Recording
        },
        // The quality really in use: the session's own, else the choice where this camera can record it.
        cameraLabel = "${if (settings.useFrontCamera) "Front" else "Rear"} camera · " +
            (active?.quality ?: qualityInUse(settings.videoQuality, lenses, settings.useFrontCamera)).label,
        canSwitchCamera = lenses?.canSwitch == true,
        timer = settings.timer,
        soundChoice = settings.ambientSound,
        heading = when {
            active != null -> recordHeading(active, now)
            finished != null -> RecordHeading("Saving", false, clock(finished.creditedSeconds * 1000, roundUp = false), "Saving your session…")
            else -> null
        },
        sound = settings.ambientSound.takeIf { it != AmbientSound.Silence }?.let { SoundPillUi(it, soundMuted) },
        dimmed = dimmed,
        breakScreen = onBreak,
        breakMenuMinutes = lastBreakMinutes.takeIf { breakMenuOpen },
    )
    val actions = RecordActions(
        onClose = onLeave,
        onSwitchCamera = viewModel::switchCamera,
        onTimerMode = viewModel::selectTimer,
        onStart = viewModel::start,
        onPause = { breakMenuOpen = true },
        onPickBreak = { minutes ->
            breakMenuOpen = false
            viewModel.takeBreak(minutes)
        },
        onCloseBreakMenu = { breakMenuOpen = false },
        onResume = viewModel::resume,
        onStop = viewModel::stop,
        onToggleSound = viewModel::toggleSound,
        onOpenPreferences = { sheetOpen = true },
        onWake = { touches++ },
    )

    val swipeDistance = with(LocalDensity.current) { SWIPE_UP_DP.dp.toPx() }
    Box(
        Modifier
            .fillMaxSize()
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
            // A drag up anywhere on the camera still opens the options.
            .pointerInput(swipeDistance) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onVerticalDrag = { _, dy -> dragged += dy },
                    onDragEnd = { if (dragged < -swipeDistance) sheetOpen = true },
                )
            },
    ) {
        RecordLayout(ui, actions) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        }

        startProblem?.let { problem ->
            Box(Modifier.fillMaxSize().background(StoicColors.Background)) {
                Notice(
                    text = startProblemText(problem),
                    primary = if (problem is StartProblem.SessionEnded) null else "Try again",
                    onPrimary = {
                        viewModel.dismissStartProblem()
                        if (problem is StartProblem.LowStorage) viewModel.start() else retries++
                    },
                    onBack = onLeave,
                )
            }
        }

        // The preferences sheet over a scrim; tapping the scrim closes it.
        AnimatedVisibility(sheetOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(StoicColors.ScrimCamera)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { sheetOpen = false },
            )
        }
        AnimatedVisibility(
            sheetOpen,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            RecordPreferencesSheet(
                RecordPreferencesUi(
                    doNotDisturb = doNotDisturb,
                    lockMode = settings.lockMode,
                    dimScreen = settings.dimScreenWhileRecording,
                    timer = settings.timer,
                    sound = settings.ambientSound,
                    timerEditable = active == null,
                    // Before recording only, and once the camera's abilities are known.
                    quality = lenses?.takeIf { active == null }?.let {
                        VideoQualityUi(settings.videoQuality, fhdOnThisCamera = it.fhd(settings.useFrontCamera))
                    },
                ),
                RecordPreferencesActions(
                    onDoNotDisturb = viewModel::setDoNotDisturb,
                    onLockMode = viewModel::setLockMode,
                    onDimScreen = viewModel::setDimScreen,
                    onTimerMode = viewModel::selectTimer,
                    onTimerField = viewModel::cycleTimerValue,
                    onSound = viewModel::selectSound,
                    onQuality = viewModel::selectVideoQuality,
                    onDone = { sheetOpen = false },
                ),
            )
        }

        // Do Not Disturb: explained in our own sheet before Android's access page (A3).
        AnimatedVisibility(doNotDisturbSheet, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(StoicColors.ScrimSheet)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        viewModel.closeDoNotDisturbSheet(allow = false)
                    },
            )
        }
        AnimatedVisibility(
            doNotDisturbSheet,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            DoNotDisturbSheet(
                onAllow = {
                    viewModel.closeDoNotDisturbSheet(allow = true)
                    try {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    } catch (e: ActivityNotFoundException) {
                        // Some phones (e.g. Android Go) have no such page: leave the switch off.
                        viewModel.closeDoNotDisturbSheet(allow = false)
                    }
                },
                onNotNow = { viewModel.closeDoNotDisturbSheet(allow = false) },
                pinned = pinnedWhenAsked,
            )
        }

        // Lock mode: its limits explained before it is turned on (A4).
        AnimatedVisibility(lockModeSheet, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(StoicColors.ScrimSheet)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        viewModel.closeLockModeSheet(turnOn = false)
                    },
            )
        }
        AnimatedVisibility(
            lockModeSheet,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            LockModeSheet(
                onTurnOn = { viewModel.closeLockModeSheet(turnOn = true) },
                onNotNow = { viewModel.closeLockModeSheet(turnOn = false) },
            )
        }
    }
}

/** A message on the dark camera frame with up to two buttons (permission, problems). */
@Composable
internal fun Notice(text: String, primary: String?, onPrimary: () -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = StoicType.BodyLarge, color = StoicColors.Ink, textAlign = TextAlign.Center)
        Box(Modifier.padding(top = 8.dp))
        if (primary != null) StoicButton(primary, onPrimary, Modifier.fillMaxWidth(), color = StoicButtonColor.Sage)
        StoicButton("Back", onBack, Modifier.fillMaxWidth(), color = StoicButtonColor.Dark)
    }
}

private fun startProblemText(problem: StartProblem): String = when (problem) {
    is StartProblem.Camera -> when (problem.problem) {
        CameraProblem.IN_USE -> "Another app is using the camera. Close it, then try again."
        CameraProblem.DISABLED -> "The camera is turned off on this phone right now."
        CameraProblem.UNAVAILABLE -> "The camera couldn't be opened."
    }
    is StartProblem.LowStorage -> if (problem.forFhd) {
        "Only ${problem.freeMb} MB free: not enough for 1080p. Pick 720p in Options, or free up some space."
    } else {
        "Only ${problem.freeMb} MB free. Free up some space so the recording has room, then try again."
    }
    StartProblem.SessionEnded -> "This session ended when the app closed. Its time is saved."
}

// ---- window helpers ----

/**
 * While this screen is open the screen stays awake (if it turned off, Android would close the
 * camera); put back when the screen closes. The system bar icons are light everywhere since
 * Momentum, so nothing to switch here. (Portrait is locked for the whole app in the manifest.)
 */
@Composable
private fun KeepScreenOn(activity: Activity?) {
    DisposableEffect(activity) {
        if (activity == null) return@DisposableEffect onDispose { }
        val window = activity.window
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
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

/** The Activity behind a Compose context (needed for window flags and brightness). */
private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val DIM_AFTER_MS = 5_000L
private const val DIM_BRIGHTNESS = 0.01f

/** How far a drag up must go to open the preferences. */
private const val SWIPE_UP_DP = 48
