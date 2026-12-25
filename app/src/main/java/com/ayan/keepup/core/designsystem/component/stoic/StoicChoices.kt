package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * A choice in a row (the Time-lapse studio's looks and categories, drawing 04c; the goal page): a
 * 44 dp pill inside a 48 dp touch area, sage with dark text when selected, a dark card with a faint
 * ring otherwise. With [fillWidth] the pill takes all the width it is given (a row of equal chips).
 */
@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, fillWidth: Boolean = false) {
    val shape = StoicShapes.Chip
    // The 48 dp box takes the touch; the press shade shows on the pill only.
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .heightIn(min = 44.dp)
                .then(
                    if (selected) Modifier.sageFill(shape)
                    else Modifier.clip(shape).background(StoicColors.Surface).border(1.dp, StoicColors.ChipRing, shape),
                )
                .clip(shape)
                .indication(interaction, LocalIndication.current)
                .padding(horizontal = if (fillWidth) 4.dp else 17.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                style = if (selected) StoicType.ChipSelected else StoicType.Chip,
                color = if (selected) StoicColors.OnPrimary else StoicColors.Soft,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/**
 * "−  20h  +" (T7 goals): two 48 dp round buttons (white 8%) around the value, made for a tinted
 * card. A button at its end of the range fades and does nothing.
 */
@Composable
fun StoicStepper(
    value: String,
    onDown: () -> Unit,
    onUp: () -> Unit,
    canDown: Boolean,
    canUp: Boolean,
    modifier: Modifier = Modifier,
    downLabel: String = "Less",
    upLabel: String = "More",
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        StepButton("−", downLabel, canDown, onDown)
        Text(value, style = StoicType.HeroNumber, color = StoicColors.Ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        StepButton("+", upLabel, canUp, onUp)
    }
}

@Composable
private fun StepButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(StoicShapes.Pill)
            .background(StoicColors.RoundButton)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = StoicType.SheetTitle, color = StoicColors.Ink)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Preview(widthDp = 390)
@Composable
private fun StoicChoicesPreview() = StoicPreview {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ChoiceChip("All focus", selected = true, onClick = {})
            ChoiceChip("Study", selected = false, onClick = {})
            ChoiceChip("Deep work", selected = false, onClick = {})
        }
        StoicStepper("20h", onDown = {}, onUp = {}, canDown = true, canUp = true)
        GoalTube(0.62f, height = 14.dp, glow = false)
    }
}
