package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * A Momentum card (README 3.4): [StoicColors.Surface] with a faint ring, radius 24, padding 18.
 * [tinted] adds the sage light from the top, the light top edge and the specks (hero cards);
 * [rim] gives the outline a sage tint.
 */
@Composable
fun StoicCard(
    modifier: Modifier = Modifier,
    tinted: Boolean = false,
    rim: Boolean = false,
    shape: Shape = StoicShapes.Card,
    contentPadding: Dp = 18.dp,
    spacing: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .stoicCard(shape, tinted = tinted, rim = rim)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/**
 * A card whose content is laid out in a row: "Today · 2h 00m", "6-day streak", a group
 * (padding 12 as today). [border] replaces the faint ring (a selected card).
 */
@Composable
fun ContentCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    spacing: Arrangement.Horizontal = Arrangement.SpaceBetween,
    border: Color = StoicColors.Border,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .stoicCard(StoicShapes.Card, ring = border)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(contentPadding),
        horizontalArrangement = spacing,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Top of a tab screen: "Productivity" (Medium 35) with an optional subtitle (Regular 13)
 * 5 dp below, as on Productivity, Leaderboard and Profile.
 */
@Composable
fun ScreenHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = StoicType.ScreenTitle, color = StoicColors.Ink)
        if (subtitle != null) Text(subtitle, style = StoicType.Body, color = StoicColors.Soft)
    }
}

/**
 * A card whose content stacks (Settings, About and the other pushed pages, drawing 05c): the
 * Momentum card with 16 dp inside and [spacing] between the parts. [tinted] for the page's hero
 * card (the account).
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    spacing: Dp = 10.dp,
    tinted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .stoicCard(StoicShapes.Card, tinted = tinted, rim = tinted)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** 1 dp line across the width (between list rows). */
@Composable
fun StoicDivider(modifier: Modifier = Modifier, color: Color = StoicColors.DividerSoft) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/**
 * A session in a list (drawing 05b's Recent sessions): a 46×54 picture (radius 14), title (16/22)
 * over its date (13/17, muted), the time on the right (15/20, soft). 76 dp tall; rows share a card
 * with lines between them. [leading] replaces the icon tile (a session's photo).
 */
@Composable
fun SessionRow(
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = StoicIcons.Film,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(46.dp, 54.dp)
                .clip(StoicShapes.Thumbnail)
                .background(StoicColors.TintTile),
            contentAlignment = Alignment.Center,
        ) {
            if (leading != null) leading() else Icon(icon, contentDescription = null, tint = StoicColors.Accent)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = StoicType.RowTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = StoicType.Label, color = StoicColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(value, style = StoicType.ListValue, color = StoicColors.Soft, softWrap = false)
    }
}

/**
 * A card that opens something (drawing 05b's Study groups): at least 80 tall, an optional icon in
 * a 44 dp sage tile, title (18/23) over its line (13/17, muted), [trailing] (avatars) and a 36 dp
 * round arrow.
 */
@Composable
fun LinkCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = StoicIcons.Group,
    /** For icons whose own size doesn't fit (the Stoic symbol); null = the icon's size. */
    iconSize: Dp? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .stoicCard(StoicShapes.Card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(44.dp).clip(StoicShapes.IconTile).background(StoicColors.TintTile), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = StoicColors.Accent, modifier = if (iconSize != null) Modifier.size(iconSize) else Modifier)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = StoicType.Label, color = StoicColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing()
        GoCircle()
    }
}

/** The 36 dp round arrow at the end of a card that opens something (white 7.5%, soft arrow). */
@Composable
fun GoCircle(modifier: Modifier = Modifier) {
    Box(modifier.size(36.dp).clip(StoicShapes.Pill).background(StoicColors.PillFill), contentAlignment = Alignment.Center) {
        Icon(StoicIcons.kit(KitIcon.Next, 18f, 1.8f), contentDescription = null, tint = StoicColors.Soft)
    }
}

@Preview(widthDp = 390)
@Composable
private fun StoicCardsPreview() = StoicPreview {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenHeader("Progress", subtitle = "A look at the time you made for focus.")
        StoicCard(tinted = true, rim = true) {
            Text("Focus time", style = StoicType.SectionTitleSmall, color = StoicColors.Ink)
            Text("24h 40m", style = StoicType.HeroNumber, color = StoicColors.Ink)
        }
        ContentCard(contentPadding = PaddingValues(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("6-day streak", style = StoicType.RowTitle, color = StoicColors.Ink)
                Text("One focus day from a full week", style = StoicType.Label, color = StoicColors.Muted)
            }
            PillBadge("6 / 7")
        }
        StoicCard {
            SessionRow("Evening Study", "Dec 24 · Study", "2h 00m", onClick = {})
            StoicDivider()
            SessionRow("Morning Reading", "Dec 23 · Reading", "1h 40m", onClick = {})
        }
        LinkCard("Study groups", "Sample Group · 4 members", onClick = {})
    }
}
