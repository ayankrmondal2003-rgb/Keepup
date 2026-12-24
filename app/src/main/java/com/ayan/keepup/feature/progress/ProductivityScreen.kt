package com.ayan.keepup.feature.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.ayan.keepup.core.designsystem.component.stoic.StoicProgressBar
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.ActivityCells
import com.ayan.keepup.core.designsystem.component.stoic.FocusHeatmapGrid
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.FocusBarChart
import com.ayan.keepup.core.designsystem.component.stoic.HeroCard
import com.ayan.keepup.core.designsystem.component.stoic.MetricsRow
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeader
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.StreakCalculator
import com.ayan.keepup.feature.progress.ProductivityViewModel.Companion.toUi
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private val RANGE_LABELS = listOf("Week", "Month", "All time")

/**
 * The Progress tab: Figma "05 · Productivity", with the goals (T7) under today's daily goal. From
 * Sunday 6 pm through Monday it first offers the new weekly wrap (step 19), until it is opened.
 */
@Composable
fun ProductivityScreen(onOpenGoal: (Long) -> Unit, onOpenWrap: (Int) -> Unit = {}, viewModel: ProductivityViewModel = hiltViewModel()) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val wrap by viewModel.wrap.collectAsStateWithLifecycle()
    ProductivityContent(ui, onSelectRange = viewModel::selectRange, onOpenGoal = onOpenGoal, wrap = wrap, onOpenWrap = onOpenWrap)
}

@Composable
private fun ProductivityContent(
    ui: ProductivityUi?,
    onSelectRange: (ProductivityRange) -> Unit,
    onOpenGoal: (Long) -> Unit = {},
    wrap: WrapOfferUi? = null,
    onOpenWrap: (Int) -> Unit = {},
) {
    StoicTabPage(spacing = 13.dp) {
        ScreenHeader("Productivity", subtitle = "A look at the time you made for focus.")
        wrap?.let { LinkCard(it.title, it.subtitle, onClick = { onOpenWrap(it.week) }, icon = StoicIcons.Photo) }
        SegmentedChips(
            options = RANGE_LABELS,
            selectedIndex = (ui?.range ?: ProductivityRange.WEEK).ordinal,
            onSelect = { onSelectRange(ProductivityRange.entries[it]) },
        )
        if (ui == null) return@StoicTabPage

        FocusTimeCard(ui)
        MetricsRow(ui.metrics)
        TodayCard(ui)
        GoalsSection(ui.goals, onOpenGoal)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("Focus by category")
            if (ui.categories.isEmpty()) {
                Text("Nothing here yet. Record a session to see it.", style = StoicType.BodySmall, color = StoicColors.Muted)
            }
            ui.categories.forEach { (name, time) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(name, style = StoicType.BodySmall, color = StoicColors.Muted, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    Text(time, style = StoicType.BodySmallStrong, color = StoicColors.Ink)
                }
            }
            StoicDivider()
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Activity", style = StoicType.RowTitleSmall, color = StoicColors.Ink)
                ui.bestDay?.let { Text(it, style = StoicType.CaptionMedium, color = StoicColors.Muted) }
            }
            ui.activity?.let { ActivityCells(it, firstColumn = ui.activityFirstColumn) }
        }
        FocusBestSection(ui.heatmap)
    }
}

/**
 * Not in Figma (T8): "When you focus best", the picked range's focus by weekday and hour,
 * with the busiest weekday and two-hour window above it.
 */
@Composable
private fun FocusBestSection(heatmap: HeatmapUi?) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader("When you focus best")
        if (heatmap == null) {
            Text("Record a few sessions to see the days and hours you focus most.", style = StoicType.BodySmall, color = StoicColors.Muted)
        } else {
            Text(heatmap.caption, style = StoicType.BodySmall, color = StoicColors.Muted)
            FocusHeatmapGrid(heatmap.levels, description = "Focus by weekday and hour. ${heatmap.caption}", modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Figma "Weekly focus totals": FOCUS TIME + range, the total + comparison, the bar chart. */
@Composable
private fun FocusTimeCard(ui: ProductivityUi) {
    HeroCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("FOCUS TIME", style = StoicType.Overline, color = StoicColors.Primary)
            Text(ui.rangeLabel, style = StoicType.LabelMedium, color = StoicColors.Muted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(ui.total, style = StoicType.HeroNumber, color = StoicColors.Ink, softWrap = false)
            ui.change?.let { Text(it, style = StoicType.CaptionStrong, color = StoicColors.Primary, softWrap = false) }
        }
        FocusBarChart(ui.bars, ui.axis)
    }
}

/** Figma "Today’s daily goal": "✓ Today · 2h 00m" and "Daily goal reached" (or "4h 00m to go"). */
@Composable
private fun TodayCard(ui: ProductivityUi) {
    ContentCard(contentPadding = PaddingValues(11.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (ui.goalReached) StoicIcons.Check else StoicIcons.Clock,
                contentDescription = null,
                tint = StoicColors.Primary,
                modifier = Modifier.size(15.dp),
            )
            Text(ui.today, style = StoicType.RowTitleSmall, color = StoicColors.Ink)
        }
        Text(ui.goalText, style = StoicType.LabelMedium, color = StoicColors.Primary)
    }
}

/**
 * Not in Figma (T7): the user's week / month / year goals, each a white card with its progress;
 * tapping one changes it, "+ Add goal" (id 0) makes one.
 */
@Composable
private fun GoalsSection(goals: List<GoalRowUi>, onOpenGoal: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader("Goals", action = "+ Add goal", onAction = { onOpenGoal(0) })
        if (goals.isEmpty()) {
            Text(
                "Set the hours you aim for each week, month or year, for all your focus or one category.",
                style = StoicType.BodySmall,
                color = StoicColors.Muted,
            )
        }
        goals.forEach { goal -> GoalCard(goal, onClick = { onOpenGoal(goal.id) }) }
    }
}

@Composable
private fun GoalCard(goal: GoalRowUi, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.Border, StoicShapes.Card)
            .clickable(role = Role.Button, onClickLabel = "Change goal", onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(goal.title, style = StoicType.RowTitleSmall, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(goal.amount, style = StoicType.BodySmallStrong, color = StoicColors.Ink, softWrap = false)
        }
        StoicProgressBar(goal.fraction, fill = if (goal.reached) StoicColors.Primary else StoicColors.ProgressFill)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (goal.reached) Icon(StoicIcons.Check, contentDescription = null, tint = StoicColors.Primary, modifier = Modifier.size(13.dp))
            Text(goal.status, style = StoicType.Label, color = if (goal.reached) StoicColors.Primary else StoicColors.Muted)
        }
    }
}

// ---- Previews: Figma's example week (May 18–24, Sunday the 24th is today) -----------------------

private fun previewUi(range: ProductivityRange): ProductivityUi {
    val zone = ZoneId.of("UTC")
    val hours = listOf(0.27, 3.9, 2.9, 4.9, 7.8, 2.6, 2.0)
    val sessions = hours.mapIndexed { i, h ->
        val start = LocalDateTime.of(2026, 5, 18 + i, 9, 0).atZone(zone).toInstant().toEpochMilli()
        com.ayan.keepup.domain.model.ProductivitySession(
            subject = if (i % 3 == 0) "Deep work" else "Study",
            startTimeMillis = start,
            endTimeMillis = start + (h * 3_600_000).toLong(),
            creditedSeconds = (h * 3600).toLong(),
        )
    }
    val today = LocalDate.of(2026, 5, 24)
    val goals = listOf(
        com.ayan.keepup.domain.model.Goal(1, com.ayan.keepup.domain.model.GoalPeriod.WEEK, null, 20 * 60),
        com.ayan.keepup.domain.model.Goal(2, com.ayan.keepup.domain.model.GoalPeriod.MONTH, "Study", 60 * 60),
    )
    val summary = ProductivityCalculator(StreakCalculator()).summarize(sessions, range, today, zone)
    return summary.toUi(today, 120).copy(
        goals = goals.map { goalRow(com.ayan.keepup.domain.usecase.PeriodTotals.progress(it, sessions, today, zone), today) },
        heatmap = com.ayan.keepup.domain.usecase.FocusHeatmapCalculator.of(sessions, summary.firstDay, summary.lastDay, zone).toUi(),
    )
}

@Preview(widthDp = 390, heightDp = 1350)
@Composable
private fun ProductivityWeekPreview() = StoicTheme { ProductivityContent(previewUi(ProductivityRange.WEEK), onSelectRange = {}) }

@Preview(widthDp = 390, heightDp = 1150)
@Composable
private fun ProductivityMonthPreview() = StoicTheme { ProductivityContent(previewUi(ProductivityRange.MONTH), onSelectRange = {}) }

@Preview(widthDp = 390, heightDp = 800)
@Composable
private fun ProductivityAllTimePreview() = StoicTheme { ProductivityContent(previewUi(ProductivityRange.ALL_TIME), onSelectRange = {}) }
