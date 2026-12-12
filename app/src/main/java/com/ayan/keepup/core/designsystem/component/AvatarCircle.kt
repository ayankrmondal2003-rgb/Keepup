package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.fraunces

/**
 * Round initial avatar. Follows the CSS box model of the mockups:
 * - [diameter] is the CSS `width` (content box);
 * - [borderColor]/[borderWidth] is the CSS `border`, added *outside* the diameter;
 * - [ringColor]/[ringWidth] is the CSS `box-shadow: 0 0 0 Npx` ring, drawn outside
 *   everything without taking layout space.
 *
 * Mockup presets: Home header 46 + 2 cream border + 1 ring (= 50 dp laid out);
 * "in the library" stack 30 + 2 lilac border; Circle live 48 + 2 cream + 2 sage ring;
 * nudge 36, no border.
 */
@Composable
fun AvatarCircle(
    initial: String,
    background: Color,
    modifier: Modifier = Modifier,
    diameter: Dp = 46.dp,
    fontSizeSp: Float = 18f,
    textColor: Color = FocusColors.Ink,
    borderColor: Color? = null,
    borderWidth: Dp = 2.dp,
    ringColor: Color? = null,
    ringWidth: Dp = 1.dp,
) {
    val outer = if (borderColor != null) diameter + borderWidth * 2 else diameter
    Box(
        modifier = modifier
            .size(outer)
            .then(
                if (ringColor != null) {
                    Modifier.drawBehind {
                        val w = ringWidth.toPx()
                        drawCircle(ringColor, radius = size.minDimension / 2 + w / 2, style = Stroke(w))
                    }
                } else {
                    Modifier
                },
            )
            .clip(CircleShape)
            .background(background)
            .then(if (borderColor != null) Modifier.border(borderWidth, borderColor, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, style = fraunces(fontSizeSp), color = textColor)
    }
}

/**
 * Overlapping avatars ("in the library" on Home): each 30 dp with a 2 dp border in
 * the card colour, overlapping by 8 dp (CSS `margin-right: -8px`).
 */
@Composable
fun AvatarStack(
    initials: List<Pair<String, Color>>,
    cardColor: Color,
    modifier: Modifier = Modifier,
) {
    // A tiny custom layout: each avatar starts 8 dp before the previous one ends, and the
    // total width shrinks accordingly (like the CSS negative margin). Later avatars are
    // drawn on top, matching the HTML order.
    Layout(
        modifier = modifier,
        content = {
            initials.forEach { (initial, color) ->
                AvatarCircle(initial = initial, background = color, diameter = 30.dp, fontSizeSp = 13f, borderColor = cardColor)
            }
        },
    ) { measurables, constraints ->
        val overlap = 8.dp.roundToPx()
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = placeables.sumOf { it.width } - overlap * (placeables.size - 1).coerceAtLeast(0)
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width.coerceAtLeast(0), height) {
            var x = 0
            placeables.forEach { p ->
                p.placeRelative(x, 0)
                x += p.width - overlap
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun AvatarCirclePreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle("u", FocusColors.Lilac, textColor = FocusColors.LilacAvatarInk, borderColor = FocusColors.Card, ringColor = FocusColors.Border)
            AvatarCircle("r", FocusColors.Blush, diameter = 48.dp, borderColor = FocusColors.Card, ringColor = FocusColors.SageBorder, ringWidth = 2.dp)
            AvatarCircle("m", FocusColors.Card, diameter = 36.dp, fontSizeSp = 15f)
        }
        Box(Modifier.background(FocusColors.Lilac)) {
            AvatarStack(listOf("r" to FocusColors.Blush, "a" to FocusColors.SageLight, "k" to FocusColors.Butter), cardColor = FocusColors.Lilac)
        }
        Text("sizes: 50 / 52+ring / 36 dp", fontSize = 11.sp, color = FocusColors.Muted)
    }
}
