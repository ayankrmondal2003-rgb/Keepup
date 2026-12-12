package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/*
 * Touch targets: Compose automatically expands the *touch* area of any clickable
 * smaller than 48 dp to 48 dp (it is part of hit-testing, not layout). That lets
 * us draw 44 dp circles exactly like the mockups while still meeting the 48 dp
 * minimum from the brief.
 */

/**
 * Big sage pill: "Start a study session", "Begin quietly" (58 dp, Inter 16/500, white).
 * Recap's "Share to story" style is the same with `height = 54.dp, textStyle = FocusType.ButtonEmphasis`.
 */
@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    height: Dp = 58.dp,
    textStyle: TextStyle = FocusType.ButtonLarge,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(FocusShapes.Pill)
            .background(FocusColors.Sage)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = FocusColors.White, modifier = Modifier.size(18.dp))
        }
        Text(text, style = textStyle, color = FocusColors.White)
    }
}

/** Cream outlined pill: "Save video" (54 dp, 1 dp #D9CFBE border, Inter 14). */
@Composable
fun SecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(FocusShapes.Pill)
            .background(FocusColors.Card)
            .border(1.dp, FocusColors.BorderStrong, FocusShapes.Pill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = FocusType.Button, color = FocusColors.Ink)
    }
}

/**
 * Icon-only button, 44 dp drawn (48 dp touch area). Used for the Setup back
 * chevron (transparent), the camera switch (cream @ 90%) and the Recap trash.
 */
@Composable
fun IconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp,
    iconTint: Color = FocusColors.Ink,
    background: Color = Color.Transparent,
    borderColor: Color? = null,
    size: Dp = 44.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = iconTint, modifier = Modifier.size(iconSize))
    }
}

/** Small text link, e.g. "see journal" (Inter 12, sage dark). */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = FocusType.Label,
        color = FocusColors.SageDark,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
    )
}
