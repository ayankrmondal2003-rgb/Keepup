package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/*
 * Touch targets: Compose automatically expands the *touch* area of any clickable
 * smaller than 48 dp to 48 dp (part of hit-testing, not layout). So we can draw
 * 34–44 dp pills/circles exactly like the mockups and still meet the 48 dp rule.
 */

/** Colour schemes of the pill buttons found in the mockups. */
enum class PillButtonVariant(
    val background: Color,
    val content: Color,
    val border: Color?,
) {
    /** "Start a study session", "Begin quietly", "Share to story". */
    Primary(FocusColors.Sage, FocusColors.White, null),

    /** "Save video", "Invite": cream with a hairline border. */
    Secondary(FocusColors.Card, FocusColors.Ink, FocusColors.BorderStrong),

    /** "Send a nudge": near-black ink pill. */
    Dark(FocusColors.Ink, FocusColors.Card, null),

    /** "3 notes": transparent with a hairline border. */
    Outline(Color.Transparent, FocusColors.InkSoft, FocusColors.Border),

    /** "Cheer · 14": blush. */
    Blush(FocusColors.Blush, FocusColors.BlushInk, null),

    /** "Cheered · 15": terracotta, after cheering. */
    Terracotta(FocusColors.Terracotta, FocusColors.White, null),
}

/** Heights/text sizes of the pill buttons found in the mockups. */
enum class PillButtonSize(val height: Dp, val fontSizeSp: Int, val horizontalPadding: Dp) {
    /** 58 dp, 16 sp: main call to action. */
    Large(58.dp, 16, 24.dp),

    /** 54 dp, 14 sp: Recap's bottom buttons. */
    Medium(54.dp, 14, 20.dp),

    /** 40 dp, 13 sp: "Invite". */
    Small(40.dp, 13, 16.dp),

    /** 36 dp, 12 sp: "Send a nudge". */
    Compact(36.dp, 12, 14.dp),

    /** 34 dp, 12 sp: "Cheer · 14", "3 notes". */
    Tiny(34.dp, 12, 12.dp),
}

/**
 * Pill-shaped button. Doesn't stretch by itself: pass `Modifier.fillMaxWidth()` or
 * `Modifier.weight(…)` for full-width buttons. Primary uses Inter Medium (500) as
 * in the HTML; the other variants use Regular.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PillButtonVariant = PillButtonVariant.Primary,
    size: PillButtonSize = PillButtonSize.Large,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val textStyle = FocusType.Body.copy(
        fontSize = size.fontSizeSp.sp,
        fontWeight = if (variant == PillButtonVariant.Primary) FontWeight.Medium else FontWeight.Normal,
    )
    Row(
        modifier = modifier
            .height(size.height)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(FocusShapes.Pill)
            .background(variant.background)
            .then(if (variant.border != null) Modifier.border(1.dp, variant.border, FocusShapes.Pill) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = size.horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = variant.content, modifier = Modifier.size(18.dp))
        }
        Text(text, style = textStyle, color = variant.content, maxLines = 1)
    }
}

/**
 * Icon-only circle, 44 dp drawn by default (48 dp touch area). Used for the back
 * chevron, the camera switch (cream @ 90%), the Recap trash and Journal settings.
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

@Preview(widthDp = 390)
@Composable
private fun PillButtonPreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PillButton("Start a study session", {}, Modifier.fillMaxWidth(), leadingIcon = FocusIcons.Sparkle)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Save video", {}, Modifier.weight(1f), PillButtonVariant.Secondary, PillButtonSize.Medium)
            PillButton("Share to story", {}, Modifier.weight(1.4f), size = PillButtonSize.Medium, enabled = false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PillButton("Invite", {}, variant = PillButtonVariant.Secondary, size = PillButtonSize.Small)
            PillButton("Send a nudge", {}, variant = PillButtonVariant.Dark, size = PillButtonSize.Compact)
            PillButton("Cheer · 14", {}, variant = PillButtonVariant.Blush, size = PillButtonSize.Tiny)
            PillButton("3 notes", {}, variant = PillButtonVariant.Outline, size = PillButtonSize.Tiny)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconCircleButton(FocusIcons.Back, "Back", {}, iconSize = 22.dp)
            IconCircleButton(FocusIcons.SwitchCamera, "Switch camera", {}, background = FocusColors.Card)
            IconCircleButton(FocusIcons.Settings, "Settings", {}, iconSize = 19.dp, iconTint = FocusColors.InkSoft, background = FocusColors.Card, borderColor = FocusColors.Border)
            TextLink("see journal", {})
        }
    }
}
