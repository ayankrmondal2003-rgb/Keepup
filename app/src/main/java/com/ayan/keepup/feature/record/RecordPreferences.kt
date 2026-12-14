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
import com.ayan.keepup.core.designsystem.component.stoic.StoicSheet
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings

/** What the preferences sheet shows. */
data class RecordPreferencesUi(
    val dimScreen: Boolean,
    val timer: TimerSettings,
    val sound: AmbientSound,
    /** The timer can only be chosen before recording starts; during a session it's hidden. */
    val timerEditable: Boolean,
)

class RecordPreferencesActions(
    val onDimScreen: (Boolean) -> Unit = {},
    val onTimerMode: (TimerMode) -> Unit = {},
    val onTimerField: (TimerField) -> Unit = {},
    val onSound: (AmbientSound) -> Unit = {},
    val onDone: () -> Unit = {},
)

/**
 * "02 · Record — Preferences": Figma's three rows (Do Not Disturb and Lock mode stay
 * faded until steps A3/A4 build them), then our Timer and Sound choices (not in Figma,
 * same row style), then Done.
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
            PreferenceRow("Do Not Disturb", "Coming soon", checked = false, onCheckedChange = {}, enabled = false)
            StoicDivider(color = StoicColors.DividerSoft)
            PreferenceRow("Lock mode", "Coming soon", checked = false, onCheckedChange = {}, enabled = false)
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
