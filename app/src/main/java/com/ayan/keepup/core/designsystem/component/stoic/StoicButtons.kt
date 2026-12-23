package com.ayan.keepup.core.designsystem.component.stoic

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/*
 * Touch targets: Compose expands the *touch* area of any clickable smaller than 48 dp to
 * 48 dp on its own, so we can draw 36–43 dp controls exactly like Figma.
 */

/** Fill colours of the full-width buttons in Figma. */
enum class StoicButtonColor(val background: Color, val content: Color) {
    /** "Log in", "Share video" (#31463A). */
    Dark(StoicColors.PrimaryDark, StoicColors.OnPrimary),

    /** "Done" in the preferences sheet (#3E5846). */
    Green(StoicColors.Primary, StoicColors.OnPrimary),

    /** A quieter choice next to a main button (light green, dark text). */
    Soft(StoicColors.Tint, StoicColors.PrimaryDark),

    /** "Skip" on onboarding: white with a 1 dp border, green text. */
    Outline(StoicColors.Surface, StoicColors.Primary),
}

/**
 * Full-width button with radius 12. Heights in Figma: 54 (Log in), 52 (Resume), 48 (Share
 * video, Done). An optional 16 dp [icon] sits 8 dp before the text.
 */
@Composable
fun StoicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: StoicButtonColor = StoicButtonColor.Dark,
    height: Dp = 48.dp,
    icon: ImageVector? = null,
    textStyle: TextStyle = if (height >= 52.dp) StoicType.Button else StoicType.ButtonSmall,
    enabled: Boolean = true,
    shape: Shape = StoicShapes.Button,
    /** Drawn after the text instead of before it (onboarding's "Next →"). */
    trailingIcon: ImageVector? = null,
    /** Drawn before the text in its own colours (Google's "G" on "Continue with Google"). */
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(color.background)
            .then(if (color == StoicButtonColor.Outline) Modifier.border(1.dp, StoicColors.IllustrationBorder, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color.content, modifier = Modifier.size(16.dp))
        leading?.invoke()
        Text(text, style = textStyle, color = color.content)
        if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, tint = color.content, modifier = Modifier.size(16.dp))
    }
}

/** Looks of a row of equal-width choices. */
enum class SegmentedStyle {
    /** Week / Month / All time: 43 tall, radius 11, light green when selected. */
    Soft,

    /** Video / Photo post in the studio: 41 tall, radius 10, dark green when selected. */
    Solid,
}

/**
 * A row of equal-width choices (only one selected). [Soft] is the Productivity range
 * picker, [Solid] the studio's export tabs.
 */
@Composable
fun SegmentedChips(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: SegmentedStyle = SegmentedStyle.Soft,
) {
    val soft = style == SegmentedStyle.Soft
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(if (soft) 7.dp else 8.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val shape = if (soft) StoicShapes.Chip else StoicShapes.Tab
            val background: Color
            val border: Color?
            val textColor: Color
            when {
                soft && selected -> { background = StoicColors.Tint; border = StoicColors.BorderSelected; textColor = StoicColors.Primary }
                soft -> { background = StoicColors.Surface; border = StoicColors.Border; textColor = StoicColors.Muted }
                selected -> { background = StoicColors.PrimaryDark; border = null; textColor = StoicColors.OnPrimary }
                else -> { background = StoicColors.Surface; border = StoicColors.BorderStudio; textColor = StoicColors.PrimaryDark }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (soft) 43.dp else 41.dp)
                    .clip(shape)
                    .background(background)
                    .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                val textStyle = when {
                    !soft -> StoicType.Tab
                    selected -> StoicType.ChipSelected
                    else -> StoicType.Chip
                }
                Text(label, style = textStyle, color = textColor)
            }
        }
    }
}

/** Where a [PillBadge] sits: on a light green card or on the page/a white card. */
enum class PillBadgeColor(val background: Color, val content: Color) {
    /** "Edit profile" on the green summary card. */
    OnTint(StoicColors.Surface, StoicColors.Primary),

    /** "6 / 7" on a white card, "18s clip" in the studio. */
    Tint(StoicColors.Tint, StoicColors.Primary),
}

/**
 * Small rounded badge: "Edit profile", "6 / 7" (padding 11×7, SemiBold 11) or, with
 * [compact], "18s clip" (padding 9×5, SemiBold 10).
 */
@Composable
fun PillBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: PillBadgeColor = PillBadgeColor.Tint,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .clip(StoicShapes.Pill)
            .background(color.background)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = if (compact) 9.dp else 11.dp, vertical = if (compact) 5.dp else 7.dp),
    ) {
        Text(
            text,
            style = if (compact) StoicType.CaptionStrong else StoicType.LabelStrong,
            color = if (compact) StoicColors.PrimaryDark else color.content,
        )
    }
}

/**
 * Round light-green close button: 40 dp with an 18 dp cross (sheets) or, [small], 36/16
 * (menus). [size] overrides the circle (the share sheet's is 42).
 */
@Composable
fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier, small: Boolean = false, size: Dp? = null) {
    Box(
        modifier = modifier
            .size(size ?: if (small) 36.dp else 40.dp)
            .clip(StoicShapes.Pill)
            .background(StoicColors.Tint)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (small) StoicIcons.CloseSmall else StoicIcons.Close,
            contentDescription = "Close",
            tint = if (small) StoicColors.PrimaryDark else StoicColors.Primary,
        )
    }
}

/** A break length tile in the "Take a break" menu: 98×55, radius 10. */
@Composable
fun OptionTile(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(55.dp)
            .clip(StoicShapes.Tab)
            .background(if (selected) StoicColors.PrimaryDark else StoicColors.Tint)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = StoicType.OptionTile,
            color = if (selected) StoicColors.OnPrimary else StoicColors.PrimaryDark,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun StoicButtonsPreview() = StoicPreview {
    var range by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StoicButton("Log in", onClick = {}, height = 54.dp)
        StoicButton("Share video", onClick = {}, icon = StoicIcons.Share)
        StoicButton("Done", onClick = {}, color = StoicButtonColor.Green)
        SegmentedChips(listOf("Week", "Month", "All time"), range, { range = it })
        SegmentedChips(listOf("Video", "Photo post"), tab, { tab = it }, style = SegmentedStyle.Solid)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PillBadge("6 / 7")
            PillBadge("18s clip", compact = true)
            CloseButton(onClick = {})
            CloseButton(onClick = {}, small = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OptionTile("5 min", selected = true, onClick = {}, modifier = Modifier.weight(1f))
            OptionTile("10 min", selected = false, onClick = {}, modifier = Modifier.weight(1f))
            OptionTile("15 min", selected = false, onClick = {}, modifier = Modifier.weight(1f))
        }
    }
}
