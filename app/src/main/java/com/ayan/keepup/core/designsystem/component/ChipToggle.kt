package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/** The chip looks in the mockups. */
enum class ChipToggleStyle {
    /** Setup timer/subject chips: selected = sage fill + white text (40 dp, pad 16). */
    Sage,

    /** Recap "style" chips: selected = ink fill + cream text (40 dp, pad 16). */
    Ink,

    /**
     * Setup focus toggles ("✓ Dim screen" / "+ Lock phone", 38 dp, pad 14):
     * on = sage light + solid border, off = transparent + dashed border.
     */
    Check,
}

/**
 * A pill chip that is either selected or not. For [ChipToggleStyle.Sage]/[ChipToggleStyle.Ink]
 * it behaves like a radio button (one of a group); for [ChipToggleStyle.Check] like a checkbox.
 */
@Composable
fun ChipToggle(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ChipToggleStyle = ChipToggleStyle.Sage,
) {
    val height = if (style == ChipToggleStyle.Check) 38.dp else 40.dp
    val padding = if (style == ChipToggleStyle.Check) 14.dp else 16.dp
    val (background, border, textColor) = when (style) {
        ChipToggleStyle.Sage ->
            if (selected) Triple(FocusColors.Sage, FocusColors.Sage, FocusColors.White)
            else Triple(FocusColors.Card, FocusColors.Border, FocusColors.Ink)
        ChipToggleStyle.Ink ->
            if (selected) Triple(FocusColors.Ink, FocusColors.Ink, FocusColors.Card)
            else Triple(FocusColors.Card, FocusColors.Border, FocusColors.Ink)
        ChipToggleStyle.Check ->
            if (selected) Triple(FocusColors.SageLight, FocusColors.SageBorder, FocusColors.SageInk)
            else Triple(Color.Transparent, FocusColors.BorderDashed, FocusColors.Muted)
    }
    val interaction = if (style == ChipToggleStyle.Check) {
        Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
    } else {
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    }
    val dashed = style == ChipToggleStyle.Check && !selected
    Box(
        modifier = modifier
            .height(height)
            .clip(FocusShapes.Pill)
            .background(background)
            .then(if (dashed) Modifier.dashedPillBorder(border) else Modifier.border(1.dp, border, FocusShapes.Pill))
            .then(interaction)
            .padding(horizontal = padding),
        contentAlignment = Alignment.Center,
    ) {
        val text = if (style == ChipToggleStyle.Check) (if (selected) "✓ " else "+ ") + label else label
        Text(text, style = FocusType.Chip, color = textColor, maxLines = 1)
    }
}

/**
 * Background-sound tile on Setup: 64 dp tall, 18 dp corners, 18 dp icon over a
 * 12 sp label. Selected = lilac with a 1.5 dp purple border.
 */
@Composable
fun SoundTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = if (selected) FocusColors.Lilac else FocusColors.Card
    val content = if (selected) FocusColors.LilacInk else FocusColors.InkSoft
    val borderColor = if (selected) FocusColors.LilacSelectedBorder else FocusColors.Border
    val borderWidth = if (selected) 1.5.dp else 1.dp
    Column(
        modifier = modifier
            .height(64.dp)
            .clip(FocusShapes.Tile)
            .background(background)
            .border(borderWidth, borderColor, FocusShapes.Tile)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(label, style = FocusType.Label, color = content, maxLines = 1)
    }
}

/** Size of a [PastelTag]. */
enum class PastelTagSize { Small, Regular }

/**
 * Non-interactive pastel pill:
 * - Small: "goal 6h" on the Home hero card (3/9 padding, 11 sp);
 * - Regular: "chemistry · 8h 10m" subject totals on Journal (7/12 padding, 12 sp).
 */
@Composable
fun PastelTag(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = FocusColors.Card,
    textColor: Color = FocusColors.SageCardInk,
    size: PastelTagSize = PastelTagSize.Small,
) {
    Box(
        modifier = modifier
            .clip(FocusShapes.Pill)
            .background(background)
            .then(
                if (size == PastelTagSize.Small) Modifier.padding(vertical = 3.dp, horizontal = 9.dp)
                else Modifier.padding(vertical = 7.dp, horizontal = 12.dp),
            ),
    ) {
        Text(text, style = if (size == PastelTagSize.Small) FocusType.Caption else FocusType.Label, color = textColor)
    }
}

/**
 * Recap frame-colour swatch: 32 dp circle. Selected = 2 dp ink border with a 3 dp
 * cream gap inside it (CSS inset box-shadow); otherwise a 1 dp border.
 */
@Composable
fun FrameSwatch(
    color: Color,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(color)
            .drawWithContent {
                drawContent()
                if (selected) {
                    val outer = 2.dp.toPx()
                    val gap = 3.dp.toPx()
                    // Cream ring just inside the border…
                    drawCircle(FocusColors.Background, radius = size.minDimension / 2 - outer - gap / 2, style = Stroke(gap))
                    // …and the ink border on the outside edge.
                    drawCircle(FocusColors.Ink, radius = size.minDimension / 2 - outer / 2, style = Stroke(outer))
                } else {
                    val w = 1.dp.toPx()
                    drawCircle(FocusColors.BorderStrong, radius = size.minDimension / 2 - w / 2, style = Stroke(w))
                }
            }
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            // The swatch has no text, so give screen readers a name ("white frame").
            .semantics { this.contentDescription = contentDescription },
    )
}

/**
 * CSS `border: 1px dashed` around a pill. Compose has no dashed border modifier,
 * so we draw a rounded-rectangle stroke with a dash effect behind the content.
 */
fun Modifier.dashedPillBorder(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val strokePx = width.toPx()
    val inset = strokePx / 2
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius(size.height / 2),
        style = Stroke(
            width = strokePx,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Preview(widthDp = 390)
@Composable
private fun ChipTogglePreview() = PreviewSurface {
    var timer by remember { mutableStateOf("Stopwatch") }
    var style by remember { mutableStateOf("Journal") }
    var sound by remember { mutableStateOf("Rain") }
    var dim by remember { mutableStateOf(true) }
    var frame by remember { mutableStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Stopwatch", "Countdown", "Pomodoro").forEach {
                ChipToggle(it, timer == it, { timer = it })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Minimal", "Journal", "Clock", "None").forEach {
                ChipToggle(it, style == it, { style = it }, Modifier.weight(1f), ChipToggleStyle.Ink)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Silence" to FocusIcons.Silence, "Rain" to FocusIcons.Rain, "Lo-fi" to FocusIcons.LoFi, "Café" to FocusIcons.Cafe)
                .forEach { (label, icon) -> SoundTile(label, icon, sound == label, { sound = label }, Modifier.weight(1f)) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipToggle("Hush notifications", true, {}, style = ChipToggleStyle.Check)
            ChipToggle("Lock phone", false, {}, style = ChipToggleStyle.Check)
            ChipToggle("Dim screen", dim, { dim = !dim }, style = ChipToggleStyle.Check)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PastelTag("goal 6h")
            PastelTag("chemistry · 8h 10m", background = FocusColors.SageLight, textColor = FocusColors.SageInk, size = PastelTagSize.Regular)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(FocusColors.White, FocusColors.Blush, FocusColors.SageLight, FocusColors.Lilac).forEachIndexed { i, c ->
                FrameSwatch(c, frame == i, "frame $i", { frame = i })
            }
        }
    }
}
