package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * A choice in a wrapping row (not in Figma; the studio's categories, the goal page), in the
 * Week/Month chip look: 36 dp tall (48 dp touch area), radius 11, light green with a sage border
 * when selected.
 */
@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (selected) StoicType.ChipSelected else StoicType.Chip,
            color = if (selected) StoicColors.Primary else StoicColors.Muted,
            modifier = Modifier
                .clip(StoicShapes.Chip)
                .background(if (selected) StoicColors.Tint else StoicColors.Surface)
                .border(1.dp, if (selected) StoicColors.BorderSelected else StoicColors.Border, StoicShapes.Chip)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

/**
 * "−  20h  +" (T7 goals): two 48 dp white circles with the card border around the value
 * (Medium 34), made for a light green hero card. A button at its end of the range fades and
 * does nothing.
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
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.Border, StoicShapes.Pill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = StoicType.SheetTitle, color = StoicColors.Primary)
    }
}

/** A full-width progress line (T7 goals): the Creating screen's pale track and sage fill. */
@Composable
fun StoicProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 6.dp, fill: androidx.compose.ui.graphics.Color = StoicColors.ProgressFill) {
    val shape = RoundedCornerShape(height / 2)
    Box(modifier.fillMaxWidth().height(height).clip(shape).background(StoicColors.ProgressTrack)) {
        if (fraction > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .widthIn(min = height)
                    .height(height)
                    .clip(shape)
                    .background(fill),
            )
        }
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
        StoicProgressBar(0.62f)
    }
}
