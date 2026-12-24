package com.ayan.keepup.feature.recap

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.HeroCard
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.PillBadgeColor
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeader
import com.ayan.keepup.core.designsystem.component.stoic.SessionRow
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * The Recaps page (Phase 4 T9; not in Figma, shown to the owner as a phone still): the new weekly
 * wrap (Sunday 6 pm through Monday, step 19) and this year's Year in Focus (once December has come)
 * as cards on top, then the last weeks, every month with focus and earlier years.
 */
@Composable
fun RecapsScreen(onBack: () -> Unit, onOpen: (year: Int, month: Int, week: Int) -> Unit, viewModel: RecapsViewModel = hiltViewModel()) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    RecapsContent(ui, onBack, onOpen)
}

@Composable
private fun RecapsContent(ui: RecapsUi?, onBack: () -> Unit, onOpen: (Int, Int, Int) -> Unit) {
    StoicPushedPage("Recaps", onBack, spacing = 21.dp) {
        Text(
            "Your weeks, months and years in focus, as story cards to share or save.",
            style = StoicType.BodySmall,
            color = StoicColors.Muted,
        )
        if (ui == null) return@StoicPushedPage
        if (ui.isEmpty) {
            Text("Focus for a minute and your first recap shows up here.", style = StoicType.BodySmall, color = StoicColors.MutedForm)
            return@StoicPushedPage
        }
        ui.freshWeek?.let { WeekCard(it, onOpen) }
        ui.year?.let { YearCard(it, onOpen) }
        if (ui.weeks.isNotEmpty()) RecapList("Weeks", ui.weeks, onOpen)
        if (ui.months.isNotEmpty()) RecapList("Months", ui.months, onOpen)
        if (ui.earlierYears.isNotEmpty()) RecapList("Earlier years", ui.earlierYears, onOpen)
    }
}

/** "YOUR WEEK IN FOCUS" / "Week of Dec 21" / "12h 30m of focus · 9 sessions · so far" (step 19). */
@Composable
private fun WeekCard(entry: RecapEntryUi, onOpen: (Int, Int, Int) -> Unit) {
    HeroCard(
        Modifier.clip(StoicShapes.ProfileCard).clickable(role = Role.Button, onClickLabel = "Open") { onOpen(entry.year, 0, entry.week) },
        shape = StoicShapes.ProfileCard,
        contentPadding = 16.dp,
        spacing = 4.dp,
    ) {
        Text("YOUR WEEK IN FOCUS", style = StoicType.Overline, color = StoicColors.Primary)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(entry.title, style = StoicType.RowTitle, color = StoicColors.Ink, modifier = Modifier.weight(1f))
            PillBadge("See your week", color = PillBadgeColor.OnTint, onClick = { onOpen(entry.year, 0, entry.week) })
        }
        Text("${entry.total} of focus · ${entry.detail}", style = StoicType.BodySmall, color = StoicColors.Muted)
    }
}

/** "YEAR IN FOCUS" / "2026" / "2m of focus · 5 sessions · so far", on the green hero card. */
@Composable
private fun YearCard(entry: RecapEntryUi, onOpen: (Int, Int, Int) -> Unit) {
    HeroCard(
        Modifier.clip(StoicShapes.ProfileCard).clickable(role = Role.Button, onClickLabel = "Open") { onOpen(entry.year, 0, 0) },
        shape = StoicShapes.ProfileCard,
        contentPadding = 16.dp,
        spacing = 4.dp,
    ) {
        Text("YEAR IN FOCUS", style = StoicType.Overline, color = StoicColors.Primary)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(entry.year.toString(), style = StoicType.HeroNumber, color = StoicColors.Ink, modifier = Modifier.weight(1f))
            PillBadge("See your year", color = PillBadgeColor.OnTint, onClick = { onOpen(entry.year, 0, 0) })
        }
        Text("${entry.total} of focus · ${entry.detail}", style = StoicType.BodySmall, color = StoicColors.Muted)
    }
}

@Composable
private fun RecapList(title: String, entries: List<RecapEntryUi>, onOpen: (Int, Int, Int) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        SectionHeader(title)
        entries.forEachIndexed { i, entry ->
            if (i > 0) StoicDivider()
            SessionRow(entry.title, entry.detail, entry.total, onClick = { onOpen(entry.year, entry.month, entry.week) }, icon = StoicIcons.Photo)
        }
    }
}

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun RecapsPreview() = StoicTheme {
    RecapsContent(
        RecapsUi(
            year = RecapEntryUi(2026, 0, "Year in Focus 2026", "312 sessions · so far", "1,392 hours"),
            months = listOf(
                RecapEntryUi(2026, 12, "December 2026", "18 sessions · so far", "24h 10m"),
                RecapEntryUi(2026, 11, "November 2026", "31 sessions", "41h 05m"),
            ),
            earlierYears = listOf(RecapEntryUi(2025, 0, "Year in Focus 2025", "120 sessions", "402h 30m")),
            freshWeek = RecapEntryUi(2026, 0, "Week of Dec 21", "9 sessions · so far", "12h 30m", week = 20261221),
            weeks = listOf(RecapEntryUi(2026, 0, "Week of Dec 14", "7 sessions", "9h 10m", week = 20261214)),
        ),
        onBack = {},
        onOpen = { _, _, _ -> },
    )
}
