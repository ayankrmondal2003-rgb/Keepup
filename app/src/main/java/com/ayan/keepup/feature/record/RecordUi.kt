package com.ayan.keepup.feature.record

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.CameraScrim
import com.ayan.keepup.core.designsystem.component.stoic.PauseRecordingButton
import com.ayan.keepup.core.designsystem.component.stoic.RecordingPill
import com.ayan.keepup.core.designsystem.component.stoic.StartRecordingButton
import com.ayan.keepup.core.designsystem.component.stoic.StopRecordingButton
import com.ayan.keepup.core.designsystem.component.stoic.SwipeUpHint
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.AmbientSound

/** Which of Figma's Record frames the screen shows. */
enum class RecordPhase {
    /** "02 · Record": New session + Start recording. */
    Ready,

    /** "02 · Record — In session": Recording pill + Pause and Stop. */
    Recording,

    /** Not in Figma: like In session, but "Paused" and a Resume button. */
    Paused,
}

/** The background sound pill above the controls (not in Figma; kept from A2). Tap = off/on. */
data class SoundPillUi(val sound: AmbientSound, val muted: Boolean) {
    /** Stoic writes labels in sentence case: "Rain sounds", "Sound off". */
    val text: String get() = (if (muted) "sound off" else sound.pillLabel.orEmpty()).replaceFirstChar { it.uppercase() }
}

/**
 * Everything the Record screen shows. The screen itself only observes state and sends
 * these intents; the recording logic stays in SessionManager.
 */
data class RecordUi(
    val phase: RecordPhase,
    /** "Rear camera · 720p" (tap switches camera while Ready, if the phone has both). */
    val cameraLabel: String = "Rear camera · 720p",
    val canSwitchCamera: Boolean = false,
    /** Pill, focus timer and line during a session; null while Ready. */
    val heading: RecordHeading? = null,
    val sound: SoundPillUi? = null,
    /** After 5 s without a touch while recording or on a break (if Dim screen is on). */
    val dimmed: Boolean = false,
    /** "On a break" / "Break complete" over the camera, instead of the heading and controls. */
    val breakScreen: BreakScreen? = null,
    /** The "Take a break" menu is open, with this length highlighted (the last one picked). */
    val breakMenuMinutes: Int? = null,
)

class RecordActions(
    val onSwitchCamera: () -> Unit = {},
    val onStart: () -> Unit = {},
    /** Pause: in Figma it opens the "Take a break" menu. */
    val onPause: () -> Unit = {},
    val onPickBreak: (minutes: Int) -> Unit = {},
    val onCloseBreakMenu: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onToggleSound: () -> Unit = {},
    val onOpenPreferences: () -> Unit = {},
)

/**
 * "02 · Record" and "02 · Record — In session" over the full-screen [camera]. Positions
 * follow the Figma frames: the heading 64 dp from the top (19 dp under the status bar),
 * the controls 109 dp tall with "Swipe up for preferences" 8 dp below them, ending 21 dp
 * above the bottom. While [RecordUi.dimmed] the camera and controls are hidden behind a
 * near-black screen with only the pill and the timer (not in Figma).
 */
@Composable
fun RecordLayout(ui: RecordUi, actions: RecordActions, camera: @Composable () -> Unit) {
    // Where the Pause button is (in this layout's coordinates), so the break menu can point at it.
    var pauseBounds by remember { mutableStateOf<Rect?>(null) }
    var layoutHeight by remember { mutableIntStateOf(0) }

    Box(
        Modifier
            .fillMaxSize()
            .background(StoicCameraColors.Frame)
            .onSizeChanged { layoutHeight = it.height },
    ) {
        camera()
        CameraScrim()
        AnimatedVisibility(ui.dimmed, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(StoicCameraColors.Dimmed))
        }

        if (ui.breakScreen != null) {
            BreakOverlay(ui.breakScreen, onResume = actions.onResume, dimmed = ui.dimmed)
            return@Box
        }

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(top = 19.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Heading(ui, actions)
            Box(Modifier.weight(1f))
            AnimatedVisibility(!ui.dimmed, enter = fadeIn(), exit = fadeOut()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The sound pill sits above the controls: the top row is the centred status pill.
                    if (ui.sound != null) SoundPill(ui.sound, onClick = actions.onToggleSound, modifier = Modifier.padding(bottom = 8.dp))
                    Controls(ui.phase, actions, onPauseBounds = { pauseBounds = it })
                    SwipeUpHint(onClick = actions.onOpenPreferences)
                }
            }
        }

        // "Take a break" over a scrim, its pointer aimed at the Pause button.
        val anchor = pauseBounds
        if (ui.breakMenuMinutes != null && anchor != null) {
            BreakMenuScrim(onDismiss = actions.onCloseBreakMenu)
            val density = LocalDensity.current
            with(density) {
                val sideMargin = 24.dp
                // Pause's disc (68 dp) sits 2 dp into its 72 dp box; the pointer's tip stops 3 dp above it.
                val bottomGap = (layoutHeight - anchor.top).toDp() - 2.dp + 3.dp + 10.6.dp
                BreakMenu(
                    selectedMinutes = ui.breakMenuMinutes,
                    onPick = actions.onPickBreak,
                    onClose = actions.onCloseBreakMenu,
                    pointerCenterX = anchor.center.x.toDp() - sideMargin,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = sideMargin, end = sideMargin, bottom = bottomGap),
                )
            }
        }
    }
}

@Composable
private fun Heading(ui: RecordUi, actions: RecordActions) {
    val heading = ui.heading
    if (heading == null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("New session", style = StoicType.CameraTitle, color = StoicCameraColors.Text)
            Text(
                ui.cameraLabel,
                style = StoicType.BodySmall,
                color = StoicCameraColors.TextSecondary,
                modifier = if (ui.canSwitchCamera) {
                    Modifier
                        .clip(StoicShapes.Pill)
                        .clickable(role = Role.Button, onClickLabel = "Switch camera", onClick = actions.onSwitchCamera)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                } else {
                    Modifier.padding(vertical = 4.dp)
                },
            )
        }
        return
    }
    // Figma's pill; under it the focus timer (our addition, Medium 22 like "New session").
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RecordingPill(
            text = heading.pill,
            dotColor = if (heading.paused) StoicCameraColors.PausedDot else StoicCameraColors.RecordingDot,
        )
        Text(heading.time, style = StoicType.CameraTitle, color = StoicCameraColors.Text, modifier = Modifier.padding(top = 8.dp))
        Text(
            heading.line,
            style = StoicType.BodySmall,
            color = StoicCameraColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp, start = 32.dp, end = 32.dp),
        )
    }
}

@Composable
private fun Controls(phase: RecordPhase, actions: RecordActions, onPauseBounds: (Rect) -> Unit) {
    when (phase) {
        RecordPhase.Ready -> StartRecordingButton(onClick = actions.onStart, modifier = Modifier.width(144.dp).height(109.dp))
        RecordPhase.Recording, RecordPhase.Paused -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val paused = phase == RecordPhase.Paused
            PauseRecordingButton(
                onClick = if (paused) actions.onResume else actions.onPause,
                resume = paused,
                modifier = Modifier
                    .width(100.dp)
                    .height(109.dp)
                    .onGloballyPositioned { onPauseBounds(it.boundsInParentLayout()) },
            )
            StopRecordingButton(onClick = actions.onStop, modifier = Modifier.width(100.dp).height(109.dp))
        }
    }
}

/** "rain sounds" pill, in the recording pill's style; tapping turns the sound off/on for the session. */
@Composable
private fun SoundPill(sound: SoundPillUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val icon: ImageVector = when (sound.sound) {
        AmbientSound.Rain -> FocusIcons.Rain
        AmbientSound.LoFi -> FocusIcons.LoFi
        AmbientSound.Cafe -> FocusIcons.Cafe
        AmbientSound.Silence -> FocusIcons.Silence
    }
    val color = if (sound.muted) StoicCameraColors.TextSecondary.copy(alpha = 0.6f) else StoicCameraColors.Text
    Row(
        modifier = modifier
            .height(32.dp)
            .clip(StoicShapes.Pill)
            .background(StoicCameraColors.RecordingPill)
            .clickable(role = Role.Switch, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(if (sound.muted) FocusIcons.Silence else icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(sound.text, style = StoicType.BodySmallStrong, color = color)
    }
}

/**
 * This element's bounds in the window. The Record layout fills the window, so these are
 * also its bounds in the layout (used to aim the break menu's pointer).
 */
private fun LayoutCoordinates.boundsInParentLayout(): Rect = boundsInRoot()
