package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/** Cream content card with a hairline border (24 dp radius, 16 dp padding by default). */
@Composable
fun FocusCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(FocusShapes.Card)
            .background(FocusColors.Card)
            .border(1.dp, FocusColors.Border, FocusShapes.Card)
            .padding(contentPadding),
        content = content,
    )
}

/** Borderless pastel card, e.g. the sage hero card on Home (26 dp radius). */
@Composable
fun TintedCard(
    color: Color,
    modifier: Modifier = Modifier,
    shape: Shape = FocusShapes.HeroCard,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(color)
            .padding(contentPadding),
    ) { content() }
}

/**
 * Sticky note: butter (Home to-do) or dark (recording). Slightly rotated, with a
 * rounder bottom-right corner. Rotation, like CSS `transform`, does not affect layout.
 */
@Composable
fun StickyNote(
    modifier: Modifier = Modifier,
    color: Color = FocusColors.Butter,
    shape: Shape = FocusShapes.StickyNote,
    rotationDegrees: Float = -1f,
    contentPadding: PaddingValues = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
    maxContentWidth: Dp = Dp.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .rotate(rotationDegrees)
            .clip(shape)
            .background(color)
            .padding(contentPadding)
            // CSS max-width limits the *content* box; padding is added outside it.
            .widthIn(max = maxContentWidth),
        content = content,
    )
}

/**
 * Soft blush banner for interruptions ("Your phone got warm, so we paused…").
 * 16 dp radius, 10/14 padding, 18 dp icon, Inter 12/1.4.
 */
@Composable
fun WarningBanner(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(FocusShapes.Banner)
            .background(FocusColors.Blush)
            .padding(vertical = 10.dp, horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = FocusColors.BlushIcon, modifier = Modifier.size(18.dp))
        Text(text, style = FocusType.Banner, color = FocusColors.BlushInk)
    }
}

/**
 * Round initial avatar ("u" in the Home header): 46 dp lilac circle, 2 dp cream
 * border, plus a 1 dp outer ring (CSS `box-shadow: 0 0 0 1px`).
 */
@Composable
fun InitialAvatar(
    initial: String,
    modifier: Modifier = Modifier,
    background: Color = FocusColors.Lilac,
    textColor: Color = FocusColors.LilacAvatarInk,
) {
    Box(
        modifier = modifier
            .size(48.dp) // 46 + 1 dp outer ring on each side
            .border(1.dp, FocusColors.Border, CircleShape)
            .padding(1.dp)
            .clip(CircleShape)
            .background(background)
            .border(2.dp, FocusColors.Card, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, style = FocusType.AvatarInitial, color = textColor)
    }
}
