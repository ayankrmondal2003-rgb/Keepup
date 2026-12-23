package com.ayan.keepup.feature.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.PreferenceRow
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.SheetPoint
import com.ayan.keepup.core.designsystem.component.stoic.StoicSheet
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings

/** What the preferences sheet shows. */
data class RecordPreferencesUi(
    val doNotDisturb: DoNotDisturbRowUi,
    val lockMode: Boolean,
    val dimScreen: Boolean,
    val timer: TimerSettings,
    val sound: AmbientSound,
    /** The timer can only be chosen before recording starts; during a session it's hidden. */
    val timerEditable: Boolean,
)

class RecordPreferencesActions(
    val onDoNotDisturb: (Boolean) -> Unit = {},
    val onLockMode: (Boolean) -> Unit = {},
    val onDimScreen: (Boolean) -> Unit = {},
    val onTimerMode: (TimerMode) -> Unit = {},
    val onTimerField: (TimerField) -> Unit = {},
    val onSound: (AmbientSound) -> Unit = {},
    val onDone: () -> Unit = {},
)

/**
 * "02 · Record — Preferences": Figma's three rows, then our Timer and Sound choices (not in
 * Figma, same row style), then Done.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordPreferencesSheet(
    ui: RecordPreferencesUi,
    actions: RecordPreferencesActions,
    modifier: Modifier = Modifier,
) {
    StoicSheet("Recording preferences", onClose = actions.onDone, modifier = modifier) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            PreferenceRow(
                "Do Not Disturb", ui.doNotDisturb.detail, ui.doNotDisturb.checked, actions.onDoNotDisturb,
                enabled = ui.doNotDisturb.enabled,
            )
            StoicDivider(color = StoicColors.DividerSoft)
            PreferenceRow("Lock mode", "Stay on the recording screen", ui.lockMode, actions.onLockMode)
            StoicDivider(color = StoicColors.DividerSoft)
            PreferenceRow("Dim screen", "Save battery on long sessions", ui.dimScreen, actions.onDimScreen)

            if (ui.timerEditable) {
                StoicDivider(color = StoicColors.DividerSoft)
                Section("Timer", timerDescription(ui.timer.mode)) {
                    SegmentedChips(
                        options = TimerMode.entries.map { it.label },
                        selectedIndex = ui.timer.mode.ordinal,
                        onSelect = { actions.onTimerMode(TimerMode.entries[it]) },
                    )
                    val numbers = timerDetailParts(ui.timer).filter { it.field != null }
                    if (numbers.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            numbers.forEach { part ->
                                PillBadge(badgeText(part.text, part.field!!), onClick = { actions.onTimerField(part.field) })
                            }
                        }
                    }
                }
            }

            StoicDivider(color = StoicColors.DividerSoft)
            Section("Sound", "Plays while you record. It is never recorded.") {
                SegmentedChips(
                    options = AmbientSound.entries.map { it.label },
                    selectedIndex = ui.sound.ordinal,
                    onSelect = { actions.onSound(AmbientSound.entries[it]) },
                )
            }

            Box(Modifier.height(16.dp))
            StoicButton("Done", onClick = actions.onDone, color = StoicButtonColor.Green)
        }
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
                    StoicButton("Got it", onClick = onNotNow, color = StoicButtonColor.Soft)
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
                    StoicButton("Allow in settings", onClick = onAllow, color = StoicButtonColor.Green)
                    StoicButton("Not now", onClick = onNotNow, color = StoicButtonColor.Soft)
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
                StoicButton("Turn on", onClick = onTurnOn, color = StoicButtonColor.Green)
                StoicButton("Not now", onClick = onNotNow, color = StoicButtonColor.Soft)
            }
        }
    }
}

/** A titled block in the sheet, padded like a preference row (title 10 dp from the top). */
@Composable
private fun Section(title: String, description: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 10.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = StoicType.RowTitle, color = StoicColors.Ink)
            Text(description, style = StoicType.BodySmall, color = StoicColors.Muted)
        }
        content()
    }
}

private fun timerDescription(mode: TimerMode): String = when (mode) {
    TimerMode.Stopwatch -> "Open-ended. Stop when you feel done."
    TimerMode.Countdown -> "Ends by itself after this much focus. Tap to change."
    TimerMode.Pomodoro -> "Focus rounds with short breaks. Tap a number to change it."
}

/** The tappable numbers as badges: "25 min focus", "5 min rest", "4 rounds", "3 hours". */
private fun badgeText(text: String, field: TimerField): String = when (field) {
    TimerField.FOCUS -> "$text focus"
    TimerField.REST -> "$text rest"
    TimerField.ROUNDS, TimerField.COUNTDOWN -> text
}
