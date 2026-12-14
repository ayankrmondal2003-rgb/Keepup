package com.ayan.keepup.feature.setup

import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview as ComposePreview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.component.ChipToggle
import com.ayan.keepup.core.designsystem.component.ChipToggleStyle
import com.ayan.keepup.core.designsystem.component.FieldLabel
import com.ayan.keepup.core.designsystem.component.IconCircleButton
import com.ayan.keepup.core.designsystem.component.PillButton
import com.ayan.keepup.core.designsystem.component.PillButtonSize
import com.ayan.keepup.core.designsystem.component.PolaroidCard
import com.ayan.keepup.core.designsystem.component.SoundTile
import com.ayan.keepup.core.designsystem.component.TapeSpec
import com.ayan.keepup.core.designsystem.component.dashedPillBorder
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.data.camera.CameraProblem
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import kotlinx.coroutines.launch

/** "Set the mood" (02_SetTheMood.html): frame the desk, pick a subject, begin. */
@Composable
fun SetupScreen(
    onBack: () -> Unit,
    onBegin: (SessionStartRequest) -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val permission = rememberCameraPermissionState()

    SetupContent(
        state = state,
        intention = viewModel.intention,
        intentionLimit = viewModel.intentionInputLimit,
        actions = SetupActions(
            onBack = onBack,
            onSelectSubject = viewModel::selectSubject,
            onAddSubject = viewModel::addSubject,
            onSelectTimer = viewModel::selectTimer,
            onCycleTimerValue = viewModel::cycleTimerValue,
            onSelectSound = viewModel::selectSound,
            onToggleHush = viewModel::toggleHush,
            onToggleLock = viewModel::toggleLock,
            onToggleDim = viewModel::toggleDimScreen,
            onSwitchCamera = viewModel::switchCamera,
            onBegin = {
                if (!permission.isGranted) permission.request()
                else viewModel.begin()?.let(onBegin)
            },
        ),
        camera = {
            CameraArea(
                permission = permission,
                useFrontCamera = state.useFrontCamera,
                canSwitchCamera = state.canSwitchCamera,
                problem = state.cameraProblem,
                onSwitchCamera = viewModel::switchCamera,
                onBind = viewModel::bindCamera,
                onRelease = viewModel::releaseCamera,
            )
        },
        beginEnabled = !permission.isGranted || state.cameraProblem == null,
    )
}

/** All the screen's callbacks in one place, so [SetupContent] stays readable and previewable. */
data class SetupActions(
    val onBack: () -> Unit = {},
    val onSelectSubject: (String) -> Unit = {},
    val onAddSubject: (String) -> Unit = {},
    val onSelectTimer: (TimerMode) -> Unit = {},
    val onCycleTimerValue: (TimerField) -> Unit = {},
    val onSelectSound: (AmbientSound) -> Unit = {},
    val onToggleHush: () -> Unit = {},
    val onToggleLock: () -> Unit = {},
    val onToggleDim: () -> Unit = {},
    val onSwitchCamera: () -> Unit = {},
    val onBegin: () -> Unit = {},
)

/**
 * Layout: everything scrolls except "Begin quietly", which stays at the bottom like the
 * mockup's `margin-top: auto` (with the subject row the content is taller than a phone).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupContent(
    state: SetupUiState,
    intention: TextFieldState,
    intentionLimit: InputTransformation?,
    actions: SetupActions,
    camera: @Composable () -> Unit,
    beginEnabled: Boolean = true,
) {
    // Where focus goes when the user finishes typing. Plain clearFocus() makes Android
    // hand focus to the first text field on screen (the caption) and the keyboard
    // pops back up; moving focus to the screen itself just closes the keyboard.
    val screenFocus = remember { FocusRequester() }
    val doneTyping: () -> Unit = { screenFocus.requestFocus() }
    val subjectRowScroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .background(FocusColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
            .focusRequester(screenFocus)
            .focusable(),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = FocusSpacing.ScreenTopPushed, bottom = FocusSpacing.SectionGap),
            verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
        ) {
            val sidePadding = Modifier.padding(horizontal = FocusSpacing.ScreenHorizontal)

            // Back arrow sits 12 dp into the left padding (margin-left: -12px), gap 4.
            Row(sidePadding, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconCircleButton(FocusIcons.Back, "Back", actions.onBack, iconSize = 22.dp, modifier = Modifier.offset(x = (-12).dp))
                AccentTitle("Set the mood", "mood", FocusType.TitleSetup, Modifier.offset(x = (-12).dp))
            }

            BoxWithConstraints(sidePadding.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PolaroidCard(
                    contentWidth = (maxWidth - 22.dp).coerceAtMost(300.dp), // 300 + 2×10 padding + 2×1 border
                    rotationDegrees = -1f,
                    tape = TapeSpec.large(FocusColors.SageLight, 120.dp, -3f),
                    captionContent = { IntentionField(intention, intentionLimit, doneTyping) },
                ) { camera() }
            }

            Column(sidePadding) {
                FieldLabel("timer", Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimerMode.entries.forEach { mode ->
                        ChipToggle(mode.label, selected = mode == state.timer.mode, onClick = { actions.onSelectTimer(mode) })
                    }
                }
                TimerDetailLine(state.timer, actions.onCycleTimerValue)
            }

            Column {
                FieldLabel("subject", sidePadding.padding(bottom = 8.dp))
                // Scrolls sideways edge to edge; the 20 dp padding is inside the scroll.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(subjectRowScroll)
                        .padding(horizontal = FocusSpacing.ScreenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.subjects.forEach { subject ->
                        ChipToggle(subject, selected = subject == state.selectedSubject, onClick = { actions.onSelectSubject(subject) })
                    }
                    NewSubjectChip(
                        onAdd = { subject ->
                            actions.onAddSubject(subject)
                            // The new subject is first in the row: scroll back so it shows.
                            scope.launch { subjectRowScroll.animateScrollTo(0) }
                        },
                        doneTyping = doneTyping,
                    )
                }
            }

            Column(sidePadding) {
                FieldLabel("background sound", Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmbientSound.entries.forEach { sound ->
                        val icon = when (sound) {
                            AmbientSound.Silence -> FocusIcons.Silence
                            AmbientSound.Rain -> FocusIcons.Rain
                            AmbientSound.LoFi -> FocusIcons.LoFi
                            AmbientSound.Cafe -> FocusIcons.Cafe
                        }
                        SoundTile(sound.label, icon, state.sound == sound, { actions.onSelectSound(sound) }, Modifier.weight(1f))
                    }
                }
            }

            FlowRow(sidePadding, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipToggle("Hush notifications", state.hushNotifications, actions.onToggleHush, style = ChipToggleStyle.Check)
                ChipToggle("Lock phone", state.lockPhone, actions.onToggleLock, style = ChipToggleStyle.Check)
                ChipToggle("Dim screen", state.dimScreen, actions.onToggleDim, style = ChipToggleStyle.Check)
            }
        }

        PillButton(
            "Begin quietly",
            actions.onBegin,
            Modifier
                .fillMaxWidth()
                .padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, bottom = 24.dp),
            enabled = beginEnabled,
        )
    }
}

/** The polaroid caption doubles as the intention: Caveat 20, centred, editable. */
/**
 * The mockup's line under the timer chips. Its numbers are underlined and step to the next
 * choice when tapped (no mockup for changing them; the owner can adjust this). The row is
 * 48 dp tall so each number is a comfortable tap target.
 */
@Composable
private fun TimerDetailLine(timer: TimerSettings, onCycle: (TimerField) -> Unit) {
    Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        timerDetailParts(timer).forEach { part ->
            val field = part.field
            if (field == null) {
                Text(part.text, style = FocusType.TimerDetail, color = FocusColors.SageCardInk)
            } else {
                Box(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = "change") { onCycle(field) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        part.text,
                        style = FocusType.TimerDetail.copy(textDecoration = TextDecoration.Underline),
                        color = FocusColors.SageDark,
                    )
                }
            }
        }
    }
}

@Composable
private fun IntentionField(state: TextFieldState, inputLimit: InputTransformation?, doneTyping: () -> Unit) {
    BasicTextField(
        state = state,
        inputTransformation = inputLimit,
        textStyle = FocusType.HandCaption.copy(color = FocusColors.Ink, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(FocusColors.Sage),
        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 2),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
        onKeyboardAction = { doneTyping() },
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Your intention for this session" },
        decorator = { field ->
            Box(contentAlignment = Alignment.Center) {
                if (state.text.isEmpty()) {
                    Text(
                        "frame your desk, then breathe",
                        style = FocusType.HandCaption,
                        color = FocusColors.Muted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                field()
            }
        },
    )
}

/**
 * Dashed "+ new" chip at the end of the subject row. Tapping turns it into a small
 * text field; Done adds the subject and selects it.
 */
@Composable
private fun NewSubjectChip(onAdd: (String) -> Unit, doneTyping: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val text = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }

    fun finish() {
        // Move focus away first (closes the keyboard) and stop listening for focus loss.
        hadFocus = false
        doneTyping()
        if (text.text.isNotBlank()) onAdd(text.text.toString())
        text.clearText()
        editing = false
    }

    if (!editing) {
        Box(
            Modifier
                .height(40.dp)
                .clip(FocusShapes.Pill)
                .dashedPillBorder(FocusColors.BorderDashed)
                .clickable(role = Role.Button, onClickLabel = "Add a subject") { editing = true }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("+ new", style = FocusType.Chip, color = FocusColors.Muted)
        }
    } else {
        Box(
            Modifier
                .height(40.dp)
                .clip(FocusShapes.Pill)
                .background(FocusColors.Card)
                .border(1.dp, FocusColors.Sage, FocusShapes.Pill)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                state = text,
                inputTransformation = InputTransformation.maxLengthTrim(SetupViewModel.MAX_SUBJECT_LENGTH),
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = FocusType.Chip.copy(color = FocusColors.Ink),
                cursorBrush = SolidColor(FocusColors.Sage),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { finish() },
                modifier = Modifier
                    .widthIn(min = 72.dp, max = 160.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        // Tapping elsewhere also finishes (ignore the initial "not focused" call).
                        if (it.isFocused) hadFocus = true else if (hadFocus) finish()
                    }
                    .semantics { contentDescription = "New subject" },
                decorator = { field ->
                    if (text.text.isEmpty()) Text("subject", style = FocusType.Chip, color = FocusColors.Faint)
                    field()
                },
            )
        }
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }
}

/**
 * The polaroid's photo area (300 × 230): live camera preview, or a friendly message
 * when there is no permission or the camera can't be used.
 */
@Composable
private fun CameraArea(
    permission: CameraPermissionState,
    useFrontCamera: Boolean,
    canSwitchCamera: Boolean,
    problem: CameraProblem?,
    onSwitchCamera: () -> Unit,
    onBind: suspend (LifecycleOwner, Preview.SurfaceProvider, Boolean) -> Unit,
    onRelease: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(230.dp)
            .background(FocusColors.PhotoPlaceholder)
            .clipToBounds(),
    ) {
        if (!permission.isGranted) {
            CameraMessage(
                text = if (permission.isPermanentlyDenied) {
                    "Camera access is off for Keepup. Turn it on in Settings to record your desk."
                } else {
                    "Keepup records your desk, so only real study time counts. It needs the camera for that."
                },
                buttonText = if (permission.isPermanentlyDenied) "Open settings" else "Allow camera",
                onClick = if (permission.isPermanentlyDenied) permission::openAppSettings else permission::request,
            )
        } else {
            var retryCount by remember { mutableIntStateOf(0) }
            LivePreview(useFrontCamera, retryCount, onBind, onRelease)
            if (problem != null) {
                CameraMessage(
                    text = when (problem) {
                        CameraProblem.IN_USE -> "Another app is using the camera. Close it, then try again."
                        CameraProblem.DISABLED -> "The camera is turned off on this phone right now."
                        CameraProblem.UNAVAILABLE -> "The camera didn't start. Give it a moment and try again."
                    },
                    buttonText = "Try again",
                    onClick = { retryCount++ },
                    modifier = Modifier.background(FocusColors.PhotoPlaceholder),
                )
            }
            if (canSwitchCamera) {
                IconCircleButton(
                    FocusIcons.SwitchCamera, "Switch camera", onSwitchCamera,
                    background = FocusColors.Card.copy(alpha = 0xE6 / 255f), // #FBF8F2E6
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun LivePreview(
    useFrontCamera: Boolean,
    retryCount: Int,
    onBind: suspend (LifecycleOwner, Preview.SurfaceProvider, Boolean) -> Unit,
    onRelease: () -> Unit,
) {
    val context = LocalContext.current
    // In Navigation Compose this is the screen's back-stack entry: the camera opens
    // when the screen is visible and closes when it isn't (app in background, or
    // another screen on top).
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            // COMPATIBLE draws into a TextureView, which follows Compose's rotation and
            // clipping (the polaroid is tilted -1°). The default SurfaceView would not.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

    LaunchedEffect(useFrontCamera, retryCount) {
        onBind(lifecycleOwner, previewView.surfaceProvider, useFrontCamera)
    }
    DisposableEffect(Unit) { onDispose(onRelease) }
}

@Composable
private fun CameraMessage(text: String, buttonText: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = FocusType.BodyRelaxed, color = FocusColors.Muted, textAlign = TextAlign.Center)
        PillButton(buttonText, onClick, size = PillButtonSize.Small)
    }
}

@ComposePreview(widthDp = 390, heightDp = 844)
@Composable
private fun SetupContentPreview() = FocusTheme {
    SetupContent(
        state = SetupUiState(
            subjects = SetupViewModel.DEFAULT_SUBJECTS,
            selectedSubject = "chemistry",
            canSwitchCamera = true,
        ),
        intention = TextFieldState(),
        intentionLimit = null,
        actions = SetupActions(),
        camera = { Box(Modifier.fillMaxWidth().height(230.dp).background(FocusColors.PhotoPlaceholder)) },
    )
}
