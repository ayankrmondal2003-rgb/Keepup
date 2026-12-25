package com.ayan.keepup.feature.record

import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.CameraRoundButton
import com.ayan.keepup.core.designsystem.component.stoic.CameraScrim
import com.ayan.keepup.core.designsystem.component.stoic.CameraSideButton
import com.ayan.keepup.core.designsystem.component.stoic.LivePill
import com.ayan.keepup.core.designsystem.component.stoic.OptionsLink
import com.ayan.keepup.core.designsystem.component.stoic.PauseButton
import com.ayan.keepup.core.designsystem.component.stoic.SegmentBar
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.SoundPill
import com.ayan.keepup.core.designsystem.component.stoic.StartButton
import com.ayan.keepup.core.designsystem.component.stoic.StopButton
import com.ayan.keepup.core.designsystem.component.stoic.ViewfinderCorners
import com.ayan.keepup.core.designsystem.component.stoic.cameraGlass
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings

/** Which Record drawing the screen shows (besides the break page and the resting screen). */
enum class RecordPhase {
    /** "03 · Record": New session, the timer strip and Start. */
    Ready,

    /** "03c · In session": the live pill, the timer, Pause and Stop. */
    Recording,

    /** Not drawn: like In session, but "Paused" and a Resume button. */
    Paused,
}

/** The sound pill in session. Tap = off for this session / on again. */
data class SoundPillUi(val sound: AmbientSound, val muted: Boolean) {
    /** Stoic writes labels in sentence case: "Rain sounds", "Sound off". */
    val text: String get() = (if (muted) "sound off" else sound.pillLabel.orEmpty()).replaceFirstChar { it.uppercase() }

    /** TalkBack, as in the drawing: "Rain sounds, turn off" / "Sound off, turn on". */
    val description: String get() = if (muted) "$text, turn on" else "$text, turn off"
}

/**
 * Everything the Record screen shows. The screen itself only observes state and sends
 * these intents; the recording logic stays in SessionManager.
 */
data class RecordUi(
    val phase: RecordPhase,
    /** "Rear camera · 720p". */
    val cameraLabel: String = "Rear camera · 720p",
    /** The round switch-camera button shows while Ready, if the phone has both cameras. */
    val canSwitchCamera: Boolean = false,
    /** The stored timer: the strip and the line under it while Ready. */
    val timer: TimerSettings = TimerSettings(),
    /** The stored sound: the side button while Ready. */
    val soundChoice: AmbientSound = AmbientSound.Silence,
    /** Pill, focus timer, line and rounds during a session; null while Ready. */
    val heading: RecordHeading? = null,
    /** The sound pill in session; null for Silence. */
    val sound: SoundPillUi? = null,
    /** After 5 s without a touch while recording or on a break (if Dim screen is on): the resting screen. */
    val dimmed: Boolean = false,
    /** "On a break" / "Break complete" over the camera, instead of the session. */
    val breakScreen: BreakScreen? = null,
    /** The "Take a break" sheet is open, with this length picked (the last one taken). */
    val breakMenuMinutes: Int? = null,
)

class RecordActions(
    val onClose: () -> Unit = {},
    val onSwitchCamera: () -> Unit = {},
    val onTimerMode: (TimerMode) -> Unit = {},
    val onStart: () -> Unit = {},
    /** Pause: opens the "Take a break" sheet. */
    val onPause: () -> Unit = {},
    val onPickBreak: (minutes: Int) -> Unit = {},
    val onCloseBreakMenu: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onToggleSound: () -> Unit = {},
    val onOpenPreferences: () -> Unit = {},
    /** TalkBack's tap on the resting screen (a finger's touch is caught by the screen itself). */
    val onWake: () -> Unit = {},
)

/**
 * Record over the full-screen [camera]: Ready (drawing 03), In session (03c), the break page
 * (03f), the resting screen (03d) and the "Take a break" sheet (03e).
 */
@Composable
fun RecordLayout(ui: RecordUi, actions: RecordActions, camera: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(StoicColors.Background)) {
        camera()
        when {
            ui.breakScreen != null -> BreakPage(ui.breakScreen, onResume = actions.onResume)
            ui.phase == RecordPhase.Ready -> ReadyScreen(ui, actions)
            else -> SessionScreen(ui, actions)
        }
        BreakSheet(ui.breakMenuMinutes, onPick = actions.onPickBreak, onClose = actions.onCloseBreakMenu)
        // The resting screen covers everything; the camera keeps recording under it.
        AnimatedVisibility(ui.dimmed, enter = fadeIn(), exit = fadeOut()) {
            RestingScreen(ui, onWake = actions.onWake)
        }
    }
}

// ---- Ready (03) ----

@Composable
private fun ReadyScreen(ui: RecordUi, actions: RecordActions) {
    CameraScrim(StoicCameraColors.ReadyShade)
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CameraRoundButton(StoicIcons.kit(KitIcon.Close, 22f, 1.6f), "Close", onClick = actions.onClose)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("New session", style = StoicType.CameraTitle, color = StoicColors.Ink)
                Text(ui.cameraLabel, style = StoicType.BodyMedium, color = StoicColors.OnCamera)
            }
            if (ui.canSwitchCamera) {
                CameraRoundButton(StoicIcons.kit(KitIcon.Flip, 22f, 1.6f), "Switch camera", onClick = actions.onSwitchCamera)
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }

        // The viewfinder's corners: 74 dp under the top row, at most 318 tall, never into the controls.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val top = minOf(74.dp, maxHeight * 0.12f)
            val height = minOf(318.dp, maxHeight - top - 16.dp)
            if (height > 120.dp) {
                ViewfinderCorners(
                    Modifier
                        .padding(top = top, start = 32.dp, end = 32.dp)
                        .fillMaxWidth()
                        .height(height),
                )
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            // The timer strip: a tap changes the stored timer at once.
            Box(Modifier.cameraGlass(RoundedCornerShape(26.dp)).padding(4.dp)) {
                SegmentedChips(
                    options = TimerMode.entries.map { it.label },
                    selectedIndex = ui.timer.mode.ordinal,
                    onSelect = { actions.onTimerMode(TimerMode.entries[it]) },
                    height = 44.dp,
                    onCamera = true,
                )
            }
            Row(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = StoicSpacing.MinTouchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Change the timer", onClick = actions.onOpenPreferences)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(timerSummary(ui.timer), style = StoicType.TimerLine, color = StoicColors.Ink, textAlign = TextAlign.Center)
                Icon(StoicIcons.kit(KitIcon.Down, 16f, 1.9f), contentDescription = null, tint = StoicColors.Soft)
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                    val sound = ui.soundChoice
                    CameraSideButton(
                        icon = soundIcon(sound, 24f, 1.7f),
                        label = sound.label,
                        description = "Sound: ${sound.label}. Change it in the options",
                        onClick = actions.onOpenPreferences,
                        iconTint = if (sound == AmbientSound.Silence) StoicColors.Ink else StoicColors.Accent,
                    )
                }
                Box(Modifier.width(100.dp), contentAlignment = Alignment.BottomCenter) {
                    StartButton(onClick = actions.onStart)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                    CameraSideButton(
                        icon = StoicIcons.kit(KitIcon.Sliders, 24f, 1.7f),
                        label = "Options",
                        description = "Options",
                        onClick = actions.onOpenPreferences,
                    )
                }
            }
        }
    }
}

/** The kit's icon for a sound ([KitIcon.Silence] for none). */
fun soundIcon(sound: AmbientSound, size: Float, stroke: Float): ImageVector = StoicIcons.kit(
    when (sound) {
        AmbientSound.Silence -> KitIcon.Silence
        AmbientSound.Rain -> KitIcon.Rain
        AmbientSound.LoFi -> KitIcon.LoFi
        AmbientSound.Cafe -> KitIcon.Cafe
    },
    size,
    stroke,
)

// ---- In session (03c) ----

@Composable
private fun SessionScreen(ui: RecordUi, actions: RecordActions) {
    CameraScrim(StoicCameraColors.SessionShade)
    val heading = ui.heading
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 14.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (heading != null) {
            LivePill(
                heading.pill,
                live = ui.phase == RecordPhase.Recording && !heading.paused && heading.pill == "Recording",
                breathing = !ui.dimmed,
            )
            Text(heading.time, style = StoicType.SessionTimer, color = StoicColors.Ink, maxLines = 1, modifier = Modifier.padding(top = 14.dp))
            // Camera problems and "Paused while you were away" keep their texts here.
            Text(
                heading.line,
                style = StoicType.RowTitle,
                color = StoicColors.OnCamera,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp, start = 32.dp, end = 32.dp),
            )
            heading.rounds?.let { rounds ->
                SegmentBar(rounds.count, rounds.done, part = rounds.part, modifier = Modifier.padding(top = 15.dp).width(214.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        ui.sound?.let { sound ->
            SoundPill(
                icon = soundIcon(if (sound.muted) AmbientSound.Silence else sound.sound, 19f, 1.8f),
                text = sound.text,
                on = !sound.muted,
                description = sound.description,
                onClick = actions.onToggleSound,
            )
        }
        Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(38.dp)) {
            val paused = ui.phase == RecordPhase.Paused
            PauseButton(paused = paused, onClick = if (paused) actions.onResume else actions.onPause)
            StopButton(onClick = actions.onStop)
        }
        OptionsLink(onClick = actions.onOpenPreferences, modifier = Modifier.padding(top = 8.dp))
    }
}

// ---- Resting (03d) ----

/**
 * The resting screen while dimmed: pure black, only the muted time ("Recording", the clock in
 * Regular and a half-strength rounds bar). Any tap wakes it.
 */
@Composable
private fun RestingScreen(ui: RecordUi, onWake: () -> Unit) {
    val countdown = ui.breakScreen as? BreakScreen.Countdown
    val label = if (countdown != null) "On a break" else ui.heading?.pill ?: "Recording"
    val time = countdown?.time ?: ui.heading?.time.orEmpty()
    val live = countdown == null && ui.phase == RecordPhase.Recording && ui.heading?.paused == false
    Column(
        Modifier
            .fillMaxSize()
            .background(StoicCameraColors.Resting)
            .clearAndSetSemantics {
                contentDescription = "$label, ${spokenClock(time)}. Tap to wake"
                onClick { onWake(); true }
            }
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(8.dp).background(if (live) StoicCameraColors.RestingAccent else StoicColors.LiveDotIdle, CircleShape))
            Text(label, style = StoicType.BodySmallMedium, color = StoicColors.Muted)
        }
        Text(time, style = StoicType.RestingTimer, color = StoicColors.Muted, maxLines = 1, modifier = Modifier.padding(top = 18.dp))
        ui.heading?.rounds?.takeIf { countdown == null }?.let { rounds ->
            SegmentBar(
                rounds.count,
                rounds.done,
                part = rounds.part,
                height = 4.dp,
                color = StoicCameraColors.RestingAccent,
                modifier = Modifier.padding(top = 24.dp).width(214.dp).alpha(0.5f),
            )
        }
    }
}
