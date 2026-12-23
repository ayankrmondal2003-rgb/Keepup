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
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Light green card without a border: "FOCUS TIME" (radius 16, padding 14) and the
 * Profile summary (pass [StoicShapes.ProfileCard] and 16 dp padding).
 */
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    shape: Shape = StoicShapes.HeroCard,
    contentPadding: Dp = 14.dp,
    spacing: Dp = 7.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(StoicColors.Tint)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/**
 * White card with a 1 dp border and radius 12: "Today · 2h 00m", "6-day streak",
 * "Night Owls". Content is laid out in a row (padding 11–12).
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
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, border, StoicShapes.Card)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(contentPadding),
        horizontalArrangement = spacing,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * A value over its label: "6" / "Active days" (Medium 20 over Regular 11, 4 dp apart).
 * Like Figma, a long value ("108h 25m") never wraps: it may run into the 13 dp gap.
 */
@Composable
fun Metric(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, style = StoicType.MetricValue, color = StoicColors.Ink, softWrap = false, overflow = TextOverflow.Visible)
        Text(label, style = StoicType.Label, color = StoicColors.Muted, softWrap = false, overflow = TextOverflow.Visible)
    }
}

/** Three (or more) [Metric]s sharing the width equally, 13 dp apart. */
@Composable
fun MetricsRow(metrics: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        metrics.forEach { (value, label) -> Metric(value, label, Modifier.weight(1f)) }
    }
}

/**
 * Top of a tab screen: "Productivity" (Medium 35) with an optional subtitle (Regular 13)
 * 5 dp below, as on Productivity, Leaderboard and Profile.
 */
@Composable
fun ScreenHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, style = StoicType.ScreenTitle, color = StoicColors.Ink)
        if (subtitle != null) Text(subtitle, style = StoicType.Body, color = StoicColors.Muted)
    }
}

/** "Recent sessions" + "View all ›" (SemiBold 17 and Medium 12). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = StoicType.SectionTitle, color = StoicColors.Ink)
        if (action != null) {
            Text(
                action,
                style = StoicType.BodySmallMedium,
                color = StoicColors.Muted,
                modifier = if (onAction != null) Modifier.clickable(role = Role.Button, onClick = onAction) else Modifier,
            )
        }
    }
}

/**
 * White card with a 1 dp border and radius 12 whose content stacks (Settings, About; not in Figma,
 * same look as [ContentCard]): padding 14, [spacing] between the parts.
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    spacing: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.Border, StoicShapes.Card)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** 1 dp line across the width (between list rows). */
@Composable
fun StoicDivider(modifier: Modifier = Modifier, color: Color = StoicColors.Border) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/**
 * A session in a list: film tile, title + subtitle, value and chevron ("Evening study",
 * "May 24 · Study", "2h 00m", ›). 6 dp above and below, 8 dp between the parts.
 */
@Composable
fun SessionRow(
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = StoicIcons.Film,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(35.dp)
                .clip(StoicShapes.IconTile)
                .background(StoicColors.Tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = StoicColors.Primary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = StoicType.RowTitleSmall, color = StoicColors.Ink, maxLines = 1)
            Text(subtitle, style = StoicType.Label, color = StoicColors.Muted, maxLines = 1)
        }
        Text(value, style = StoicType.BodySmallStrong, color = StoicColors.Ink)
        Icon(StoicIcons.Next, contentDescription = null, tint = StoicColors.Primary)
    }
}

/** A white card that opens something: icon, title + subtitle, chevron ("Night Owls"). */
@Composable
fun LinkCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = StoicIcons.Group,
    /** For icons whose own size doesn't fit (the Stoic symbol); null = the icon's size. */
    iconSize: Dp? = null,
) {
    ContentCard(modifier, spacing = Arrangement.spacedBy(10.dp), onClick = onClick) {
        Icon(icon, contentDescription = null, tint = StoicColors.Primary, modifier = if (iconSize != null) Modifier.size(iconSize) else Modifier)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = StoicType.RowTitleSmall, color = StoicColors.Ink, maxLines = 1)
            Text(subtitle, style = StoicType.Label, color = StoicColors.Muted, maxLines = 1)
        }
        Icon(StoicIcons.Next, contentDescription = null, tint = StoicColors.Primary)
    }
}

@Preview(widthDp = 390)
@Composable
private fun StoicCardsPreview() = StoicPreview {
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        HeroCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("FOCUS TIME", style = StoicType.Overline, color = StoicColors.Primary)
                Text("May 18–24", style = StoicType.LabelMedium, color = StoicColors.Muted)
            }
            Text("24h 40m", style = StoicType.HeroNumber, color = StoicColors.Ink)
        }
        MetricsRow(listOf("6" to "Active days", "12" to "Sessions", "6 days" to "Current streak"))
        ContentCard(contentPadding = PaddingValues(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("6-day streak", style = StoicType.RowTitle, color = StoicColors.Ink)
                Text("One focus day from a full week", style = StoicType.Label, color = StoicColors.Muted)
            }
            PillBadge("6 / 7")
        }
        SectionHeader("Recent sessions", action = "View all ›", onAction = {})
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SessionRow("Evening study", "May 24 · Study", "2h 00m", onClick = {})
            StoicDivider()
            SessionRow("Design sprint", "May 23 · Deep work", "2h 40m", onClick = {})
        }
        LinkCard("Night Owls", "Your study group · 18 members", onClick = {})
    }
}
