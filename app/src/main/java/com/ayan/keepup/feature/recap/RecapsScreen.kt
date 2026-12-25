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
import androidx.compose.foundation.layout.padding
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.GoCircle
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.stoicCard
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
internal fun RecapsContent(ui: RecapsUi?, onBack: () -> Unit, onOpen: (Int, Int, Int) -> Unit) {
    StoicPushedPage("Recaps", onBack) {
        Text(
            "Your weeks, months and years in focus, as story cards to share or save.",
            style = StoicType.Body,
            color = StoicColors.Soft,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        if (ui == null) return@StoicPushedPage
        if (ui.isEmpty) {
            Text("Focus for a minute and your first recap shows up here.", style = StoicType.BodySmall, color = StoicColors.Soft)
            return@StoicPushedPage
        }
        ui.freshWeek?.let { WeekCard(it, onOpen) }
        ui.year?.let { YearCard(it, onOpen) }
        if (ui.weeks.isNotEmpty()) RecapList("Weeks", ui.weeks, onOpen)
        if (ui.months.isNotEmpty()) RecapList("Months", ui.months, onOpen)
        if (ui.earlierYears.isNotEmpty()) RecapList("Earlier years", ui.earlierYears, onOpen)
    }
}

/** "Your week in focus" / "Week of Dec 21" / "12h 30m of focus · 9 sessions · so far" on the tinted card (step 19). */
@Composable
private fun WeekCard(entry: RecapEntryUi, onOpen: (Int, Int, Int) -> Unit) {
    StoicCard(
        Modifier.clip(StoicShapes.Card).clickable(role = Role.Button, onClickLabel = "See your week") { onOpen(entry.year, 0, entry.week) },
        tinted = true,
        rim = true,
        spacing = 2.dp,
    ) {
        Text("Your week in focus", style = StoicType.StatusStrong, color = StoicColors.Accent)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = StoicType.SectionTitle, color = StoicColors.Ink)
                Text("${entry.total} of focus · ${entry.detail}", style = StoicType.BodySmall, color = StoicColors.Soft, modifier = Modifier.padding(top = 2.dp))
            }
            GoCircle()
        }
    }
}

/** "2026" in sage with its soft light, "Year in Focus", "2m of focus · 5 sessions · so far", as Profile's recap box. */
@Composable
private fun YearCard(entry: RecapEntryUi, onOpen: (Int, Int, Int) -> Unit) {
    val surfaces = StoicSurfaces.current
    StoicCard(
        Modifier
            .clip(StoicShapes.Card)
            .drawBehind {
                val radius = 70.dp.toPx()
                val centre = Offset(size.width + 20.dp.toPx() - radius, radius - 20.dp.toPx())
                drawCircle(Brush.radialGradient(*surfaces.RecapGlow.toTypedArray(), center = centre, radius = radius), radius = radius, center = centre)
            }
            .clickable(role = Role.Button, onClickLabel = "See your year") { onOpen(entry.year, 0, 0) },
        tinted = true,
        rim = true,
        spacing = 2.dp,
    ) {
        Text(entry.year.toString(), style = StoicType.HeroNumber, color = StoicColors.Accent)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Year in Focus", style = StoicType.SectionTitleSmall, color = StoicColors.Ink)
                Text("${entry.total} of focus · ${entry.detail}", style = StoicType.BodySmall, color = StoicColors.Soft, modifier = Modifier.padding(top = 2.dp))
            }
            GoCircle()
        }
    }
}

/** A heading, then the recaps as rows in one card (lines between them). */
@Composable
private fun RecapList(title: String, entries: List<RecapEntryUi>, onOpen: (Int, Int, Int) -> Unit) {
    SectionHeading(title, Modifier.padding(top = 12.dp))
    Column(Modifier.fillMaxWidth().stoicCard(StoicShapes.Card).padding(horizontal = 16.dp)) {
        entries.forEachIndexed { i, entry ->
            if (i > 0) StoicDivider()
            SessionRow(
                entry.title, entry.detail, entry.total,
                onClick = { onOpen(entry.year, entry.month, entry.week) },
                icon = StoicIcons.kit(KitIcon.Photo, 20f, 1.6f),
            )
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
