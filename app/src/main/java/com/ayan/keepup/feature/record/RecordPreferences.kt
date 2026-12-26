package com.ayan.keepup.feature.record

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.keepup.core.designsystem.component.stoic.PreferenceRow
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.SheetPoint
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicSheet
import com.ayan.keepup.core.designsystem.component.stoic.stoicCard
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.model.VideoQuality

/** What the preferences sheet shows. */
data class RecordPreferencesUi(
    val doNotDisturb: DoNotDisturbRowUi,
    val lockMode: Boolean,
    val dimScreen: Boolean,
    val timer: TimerSettings,
    val sound: AmbientSound,
    /** The timer can only be chosen before recording starts; during a session it's hidden. */
    val timerEditable: Boolean,
    /** Video quality, only before recording starts (null = hidden: during a session). */
    val quality: VideoQualityUi? = null,
)

/** The stored choice, and whether the camera picked now can record 1080p at all. */
data class VideoQualityUi(val chosen: VideoQuality, val fhdOnThisCamera: Boolean) {
    /** What this session will really use: 1080p only where the camera can. */
    val inUse: VideoQuality get() = if (fhdOnThisCamera) chosen else VideoQuality.HD
}

/** Roughly how much an hour takes, measured on the F62 (720p: 2.5 Mbit/s actual at 24 fps). */
fun qualityLine(ui: VideoQualityUi): String = when {
    !ui.fhdOnThisCamera -> QUALITY_NO_FHD
    ui.chosen == VideoQuality.FHD -> "About 2.4 GB an hour. Sharper time-lapses and videos to share."
    else -> "About 1.1 GB an hour. Clear enough for time-lapses and stories."
}

const val QUALITY_NO_FHD = "This camera can't record in 1080p, so Stoic records in 720p."


class RecordPreferencesActions(
    val onDoNotDisturb: (Boolean) -> Unit = {},
    val onLockMode: (Boolean) -> Unit = {},
    val onDimScreen: (Boolean) -> Unit = {},
    val onTimerMode: (TimerMode) -> Unit = {},
    val onTimerField: (TimerField) -> Unit = {},
    val onSound: (AmbientSound) -> Unit = {},
    val onQuality: (VideoQuality) -> Unit = {},
    val onDone: () -> Unit = {},
)

/**
 * "Recording preferences" (drawing 03b): Timer (tabs + steppers, only before recording), Video
 * quality (720p / 1080p, only before recording; not drawn), Sound (four tiles), a card with Do Not Disturb, Lock mode and Dim screen, then Done.
 */
@Composable
fun RecordPreferencesSheet(
    ui: RecordPreferencesUi,
    actions: RecordPreferencesActions,
    modifier: Modifier = Modifier,
) {
    StoicSheet("Recording preferences", onClose = actions.onDone, modifier = modifier) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (ui.timerEditable) {
                SubHeading("Timer")
                SegmentedChips(
                    options = TimerMode.entries.map { it.label },
                    selectedIndex = ui.timer.mode.ordinal,
                    onSelect = { actions.onTimerMode(TimerMode.entries[it]) },
                    height = 44.dp,
                )
                val steppers = timerSteppers(ui.timer)
                if (steppers.isEmpty()) {
                    Text(STOPWATCH_NOTE, style = StoicType.Body, color = StoicColors.Soft, modifier = Modifier.padding(top = 12.dp))
                } else {
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Pomodoro's three share the row; Countdown's one tile takes all of it ("1½ hours" fits).
                        steppers.forEach { stepper ->
                            Stepper(stepper, onClick = { actions.onTimerField(stepper.field) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            ui.quality?.let { quality ->
                SubHeading("Video quality")
                if (quality.fhdOnThisCamera) {
                    SegmentedChips(
                        options = VideoQuality.entries.map { it.label },
                        selectedIndex = quality.chosen.ordinal,
                        onSelect = { actions.onQuality(VideoQuality.entries[it]) },
                        height = 44.dp,
                    )
                }
                Text(
                    qualityLine(quality),
                    style = StoicType.Body,
                    color = StoicColors.Soft,
                    modifier = Modifier.padding(top = if (quality.fhdOnThisCamera) 12.dp else 0.dp),
                )
                Spacer(Modifier.height(20.dp))
            }

            SubHeading("Sound")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmbientSound.entries.forEach { sound ->
                    SoundTile(sound, selected = sound == ui.sound, onClick = { actions.onSound(sound) }, modifier = Modifier.weight(1f))
                }
            }

            Column(
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .stoicCard(StoicShapes.Card)
                    .padding(horizontal = 16.dp),
            ) {
                PreferenceRow(
                    "Do Not Disturb", ui.doNotDisturb.detail, ui.doNotDisturb.checked, actions.onDoNotDisturb,
                    enabled = ui.doNotDisturb.enabled,
                    icon = StoicIcons.kit(KitIcon.Moon, 23f, 1.6f),
                )
                StoicDivider(color = StoicColors.DividerSoft)
                PreferenceRow(
                    "Lock mode", "Stay on the recording screen", ui.lockMode, actions.onLockMode,
                    icon = StoicIcons.kit(KitIcon.Padlock, 23f, 1.6f),
                )
                StoicDivider(color = StoicColors.DividerSoft)
                PreferenceRow(
                    "Dim screen", "Save battery on long sessions", ui.dimScreen, actions.onDimScreen,
                    icon = StoicIcons.kit(KitIcon.Dim, 23f, 1.6f),
                )
            }

            Box(Modifier.height(16.dp))
            StoicButton("Done", onClick = actions.onDone, color = StoicButtonColor.Sage, height = 52.dp)
        }
    }
}

/** "Timer", "Sound": 16/22 SemiBold, 10 dp above what it names. */
@Composable
private fun SubHeading(text: String) {
    Text(
        text,
        style = StoicType.RowTitleStrong,
        color = StoicColors.Ink,
        modifier = Modifier.padding(bottom = 10.dp).semantics { heading() },
    )
}

/** A timer tile (74 tall): "Focus" over "25 min", the up-down mark at the bottom right; a tap steps it. */
@Composable
private fun Stepper(stepper: TimerStepper, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(74.dp)
            .stoicCard(StoicShapes.SmallTile)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = stepper.description
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(start = 14.dp, end = 9.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stepper.label, style = StoicType.Label, color = StoicColors.Muted, maxLines = 1)
            Text(
                buildAnnotatedString {
                    append(stepper.value)
                    if (stepper.unit.isNotEmpty()) {
                        withStyle(SpanStyle(fontSize = 14.sp, color = StoicColors.Soft, letterSpacing = 0.sp)) { append(" ${stepper.unit}") }
                    }
                },
                style = StoicType.StatValue,
                color = StoicColors.Ink,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(
            StoicIcons.kit(KitIcon.UpDown, 20f, 1.9f),
            contentDescription = null,
            tint = StoicColors.Accent,
            modifier = Modifier.padding(bottom = 2.dp),
        )
    }
}

/** A sound tile (82 tall): its icon over its name; the chosen one sage with a sage ring. */
@Composable
private fun SoundTile(sound: AmbientSound, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = StoicShapes.SmallTile
    val tint = if (selected) StoicColors.Accent else StoicColors.Soft
    Column(
        modifier
            .height(82.dp)
            .then(
                if (selected) {
                    Modifier.clip(shape).background(StoicColors.Tint).border(1.5.dp, StoicColors.Accent, shape)
                } else {
                    Modifier.stoicCard(shape)
                },
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Icon(soundIcon(sound, 25f, 1.6f), contentDescription = null, tint = tint)
        Text(sound.label, style = if (selected) StoicType.ChipSelected else StoicType.BodySmallMedium, color = tint, maxLines = 1)
    }
}

/**
 * Shown before Android's "Do Not Disturb access" screen (A3; not in Figma, the same sheet
 * style): what Stoic will do with it, and what to do on the next screen.
 */
@Composable
fun DoNotDisturbSheet(
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
    pinned: Boolean = false,
) {
    StoicSheet("Silence notifications", onClose = onNotNow, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "While the camera records, Stoic turns on Do Not Disturb. Notifications come back when you " +
                    "pause, take a break or stop.",
                style = StoicType.BodyLarge,
                color = StoicColors.Ink,
            )
            if (pinned) {
                // Android won't open its settings over a pinned screen (Lock mode, A4).
                SheetPoint(
                    "Allow it after this session",
                    "Lock mode keeps Android's settings closed while you record. Stop the session, then turn " +
                        "this on again.",
                )
                Column(Modifier.padding(top = 4.dp)) {
                    StoicButton("Got it", onClick = onNotNow, color = StoicButtonColor.Dark)
                }
            } else {
                SheetPoint(
                    "Allow it once",
                    "Android asks first. On the next screen, find Stoic in the list and allow it, then come back.",
                )
                SheetPoint(
                    "Your exceptions still work",
                    "Alarms, and anything you let through in your phone's Do Not Disturb settings, still come through.",
                )
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StoicButton("Allow in settings", onClick = onAllow, color = StoicButtonColor.Sage)
                    StoicButton("Not now", onClick = onNotNow, color = StoicButtonColor.Dark)
                }
            }
        }
    }
}

/**
 * Shown when Lock mode is turned on (A4; not in Figma, the same sheet style as the Do Not
 * Disturb one): what pinning does and its limits, before the user is locked in.
 */
@Composable
fun LockModeSheet(onTurnOn: () -> Unit, onNotNow: () -> Unit, modifier: Modifier = Modifier) {
    StoicSheet("Lock mode", onClose = onNotNow, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "When you start recording, Stoic pins itself to the screen, so other apps stay closed until " +
                    "you stop. It unpins by itself when the session ends.",
                style = StoicType.BodyLarge,
                color = StoicColors.Ink,
            )
            SheetPoint("Android asks each time", "Confirm the pin when Android asks, just after you tap Start.")
            SheetPoint(
                "Leaving early",
                "Touch and hold Back and Recents together. With gesture navigation, swipe up and hold.",
            )
            // Android's "Ask for PIN before unpinning" (on by default with a screen lock) locks the
            // phone whenever a pin ends, also when Stoic ends it at Stop. Apps can't avoid that.
            SheetPoint(
                "Your phone may lock afterwards",
                "If your phone has a screen lock, Android can lock it when the pin ends. Unlock it to see " +
                    "your time-lapse.",
            )
            SheetPoint("Calls still ring", "Calls and alarms still come through while the screen is pinned.")
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Turn on", onClick = onTurnOn, color = StoicButtonColor.Sage)
                StoicButton("Not now", onClick = onNotNow, color = StoicButtonColor.Dark)
            }
        }
    }
}
