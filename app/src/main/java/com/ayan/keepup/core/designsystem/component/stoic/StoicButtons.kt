package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.SoftPressIndication
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/*
 * Touch targets: Compose expands the *touch* area of any clickable smaller than 48 dp to
 * 48 dp on its own, so controls can be drawn smaller than that.
 */

/** The two kinds of full-width button (Momentum, README 6). */
enum class StoicButtonColor {
    /** The main thing to do on a page or sheet (one per page): the sage gradient with dark text. */
    Sage,

    /** A quieter choice next to it ("Not now", "Keep it", "Skip"): dark raised, light text. */
    Dark,
}

/**
 * Full-width pill button. An optional 16 dp [icon] sits 8 dp before the text. Heights stay as the
 * screens set them (48 by default); the Momentum screens use 52–56.
 */
@Composable
fun StoicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: StoicButtonColor = StoicButtonColor.Sage,
    height: Dp = 48.dp,
    icon: ImageVector? = null,
    textStyle: TextStyle = if (height >= 52.dp) StoicType.Button else StoicType.ButtonSmall,
    enabled: Boolean = true,
    shape: Shape = StoicShapes.Button,
    /** Drawn after the text instead of before it (onboarding's "Next →"). */
    trailingIcon: ImageVector? = null,
    /** Drawn before the text in its own colours (Google's "G" on "Continue with Google"). */
    leading: (@Composable () -> Unit)? = null,
    /** As wide as its text plus [sidePadding] on each side, instead of the full width ("Invite", "Nudge"). */
    hug: Boolean = false,
    sidePadding: Dp = 0.dp,
    /** The text's colour on a dark button when it is not [StoicColors.Ink] ("Invite" is sage). */
    contentColor: Color? = null,
) {
    val sage = color == StoicButtonColor.Sage
    val content = contentColor ?: if (sage) StoicColors.OnPrimary else StoicColors.Ink
    Row(
        modifier = modifier
            .then(if (hug) Modifier else Modifier.fillMaxWidth())
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .then(if (sage) Modifier.sageFill(shape, glow = enabled) else Modifier.raisedFill(shape))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                // A dark shade on sage, the app's light one on the dark button.
                indication = if (sage) SoftPressIndication.OnLight else SoftPressIndication.OnDark,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = sidePadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        leading?.invoke()
        FitText(text, style = textStyle, color = content)
        if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
    }
}

/**
 * A row of equal-width tabs (only one selected): the selected one sage with dark text, the others
 * dark see-through with [StoicColors.Soft] text, 8 dp apart. The sage pill slides to a newly picked
 * tab in 250 ms (README 9). [height] is a minimum: a large system font makes the tabs taller.
 */
@Composable
fun SegmentedChips(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** 46 by default; Progress's range tabs are 44. */
    height: Dp = 46.dp,
    /** Inside the glass strip over the camera (Record): 2 dp apart, unselected ones without a fill. */
    onCamera: Boolean = false,
) {
    val shape = StoicShapes.Tab
    val gap = if (onCamera) 2.dp else 8.dp
    val count = options.size.coerceAtLeast(1)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cell = (maxWidth - gap * (count - 1)) / count
        val pillX by animateDpAsState((cell + gap) * selectedIndex.coerceIn(0, count - 1), slideSpec(), label = "tab")
        // Behind the labels: each tab's dark well, then the sage pill on the selected one.
        Box(Modifier.matchParentSize()) {
            if (!onCamera) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(count) { Box(Modifier.weight(1f).fillMaxHeight().tabFill(shape)) }
                }
            }
            if (selectedIndex in options.indices) {
                Box(Modifier.offset { IntOffset(pillX.roundToPx(), 0) }.width(cell).fillMaxHeight().sageFill(shape, glow = false))
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val textColor by animateColorAsState(if (selected) StoicColors.OnPrimary else StoicColors.Soft, slideSpec(), label = "tab text")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = height)
                        .clip(shape)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FitText(label, style = if (selected) StoicType.Tab else StoicType.TabUnselected, color = textColor)
                }
            }
        }
    }
}

/** Where a [PillBadge] sits. */
enum class PillBadgeColor {
    /** "Edit profile" on a card: a light round button look (white 8%, [StoicColors.Ink]). */
    OnTint,

    /** "6 / 7", "18s clip": the small pill (white 7.5%, [StoicColors.Soft]). */
    Tint,
}

/**
 * Small pill: "Edit profile", "6 / 7" (13/17, 30 tall) or, with [compact], "18s clip" (26 tall).
 */
@Composable
fun PillBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: PillBadgeColor = PillBadgeColor.Tint,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val onCard = color == PillBadgeColor.OnTint
    Box(
        modifier = modifier
            .clip(StoicShapes.Pill)
            .background(if (onCard) StoicColors.RoundButton else StoicColors.PillFill)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 4.dp else 6.5.dp),
    ) {
        Text(
            text,
            style = if (onCard) StoicType.LabelStrong else StoicType.LabelMedium,
            color = if (onCard) StoicColors.Ink else StoicColors.Soft,
        )
    }
}

/**
 * Round close button (white 8%, a light cross): 40 dp with an 18 dp cross (sheets) or, [small],
 * 36/16 (menus). [size] overrides the circle (the share sheet's is 42).
 */
@Composable
fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier, small: Boolean = false, size: Dp? = null) {
    Box(
        modifier = modifier
            .size(size ?: if (small) 36.dp else 40.dp)
            .clip(StoicShapes.Pill)
            .background(StoicColors.RoundButton)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (small) StoicIcons.CloseSmall else StoicIcons.Close,
            contentDescription = "Close",
            tint = StoicColors.Ink,
        )
    }
}

/**
 * A round icon button on a page (drawing 04c): page glass with a light [icon] (the Time-lapse
 * studio's back button, 48 dp), or with [raised] the dark raised fill (the 56 dp "Save to your
 * gallery" button next to Share). Never smaller than 48 dp to touch.
 */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    raised: Boolean = false,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.45f)
            .then(if (raised) Modifier.raisedFill(CircleShape) else Modifier.glassFill(CircleShape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = StoicColors.Ink)
    }
}

/**
 * A break length tile in the "Take a break" sheet (drawing 03e): 112 tall, "5" (34/40) + " min",
 * an arrow in a 32 dp circle at the top right. The picked one is sage, the others a dark card.
 */
@Composable
fun OptionTile(
    minutes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = StoicShapes.Card
    val ink = if (selected) StoicColors.OnPrimary else StoicColors.Ink
    Column(
        modifier = modifier
            .height(112.dp)
            .then(if (selected) Modifier.sageFill(shape) else Modifier.stoicCard(shape, ring = StoicColors.RaisedRing))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$minutes minutes" }
            .padding(horizontal = 15.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier
                .align(Alignment.End)
                .size(32.dp)
                .clip(StoicShapes.Pill)
                .background(if (selected) StoicColors.OnPrimary else StoicColors.RoundButton),
            contentAlignment = Alignment.Center,
        ) {
            Icon(StoicIcons.kit(KitIcon.Arrow, 17f, 1.9f), contentDescription = null, tint = if (selected) StoicColors.Accent else StoicColors.Soft)
        }
        Text(
            buildAnnotatedString {
                append("$minutes")
                withStyle(StoicType.TimerLine.toSpanStyle()) { append(" min") }
            },
            style = StoicType.OptionTile,
            color = ink,
            maxLines = 1,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun StoicButtonsPreview() = StoicPreview {
    var range by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StoicButton("Continue", onClick = {}, height = 54.dp)
        StoicButton("Share video", onClick = {}, icon = StoicIcons.Share)
        StoicButton("Not now", onClick = {}, color = StoicButtonColor.Dark)
        SegmentedChips(listOf("Week", "Month", "All time"), range, { range = it })
        SegmentedChips(listOf("Video", "Photo post"), tab, { tab = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PillBadge("6 / 7")
            PillBadge("18s clip", compact = true)
            CloseButton(onClick = {})
            CloseButton(onClick = {}, small = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OptionTile(5, selected = true, onClick = {}, modifier = Modifier.weight(1f))
            OptionTile(10, selected = false, onClick = {}, modifier = Modifier.weight(1f))
            OptionTile(15, selected = false, onClick = {}, modifier = Modifier.weight(1f))
        }
    }
}
