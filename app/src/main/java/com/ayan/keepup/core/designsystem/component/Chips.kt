package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/**
 * Single-choice chip (Setup "timer" row, subject row). 40 dp tall, 16 dp side padding.
 * Selected = sage fill + white text; unselected = cream + 1 dp border.
 */
@Composable
fun SelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val background = if (selected) FocusColors.Sage else FocusColors.Card
    val border = if (selected) FocusColors.Sage else FocusColors.Border
    val textColor = if (selected) FocusColors.White else FocusColors.Ink
    Box(
        modifier = modifier
            .height(40.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(FocusShapes.Pill)
            .background(background)
            .border(1.dp, border, FocusShapes.Pill)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = FocusType.Chip, color = textColor)
    }
}

/**
 * On/off chip ("✓ Dim screen" / "+ Lock phone"). 38 dp tall, 14 dp side padding.
 * On = sage light + solid border; off = transparent + dashed border.
 */
@Composable
fun ToggleChip(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val base = modifier
        .height(38.dp)
        .clip(FocusShapes.Pill)
        .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
    val styled = if (checked) {
        base.background(FocusColors.SageLight).border(1.dp, FocusColors.SageBorder, FocusShapes.Pill)
    } else {
        base.dashedPillBorder(FocusColors.BorderDashed)
    }
    Box(styled.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(
            text = (if (checked) "✓ " else "+ ") + label,
            style = FocusType.Chip,
            color = if (checked) FocusColors.SageInk else FocusColors.Muted,
        )
    }
}

/** Tiny pill tag inside cards: "goal 6h" (3/9 padding, Inter 11). */
@Composable
fun InfoChip(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = FocusColors.Card,
    textColor: Color = FocusColors.SageCardInk,
) {
    Box(
        modifier = modifier
            .clip(FocusShapes.Pill)
            .background(background)
            .padding(vertical = 3.dp, horizontal = 9.dp),
    ) {
        Text(text, style = FocusType.Caption, color = textColor)
    }
}

/**
 * CSS `border: 1px dashed` around a pill. Compose has no dashed border modifier,
 * so we draw a rounded rectangle stroke with a dash effect behind the content.
 */
fun Modifier.dashedPillBorder(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val strokePx = width.toPx()
    val inset = strokePx / 2
    drawRoundRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
        size = androidx.compose.ui.geometry.Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius(size.height / 2),
        style = Stroke(
            width = strokePx,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
        ),
    )
}
