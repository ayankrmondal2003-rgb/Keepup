package com.ayan.keepup.feature.progress

import androidx.compose.runtime.ReadOnlyComposable
import com.ayan.keepup.core.designsystem.component.stoic.FitText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.ChartKey
import com.ayan.keepup.core.designsystem.component.stoic.FocusHeatmapGrid
import com.ayan.keepup.core.designsystem.component.stoic.FocusMonthBars
import com.ayan.keepup.core.designsystem.component.stoic.FocusTubes
import com.ayan.keepup.core.designsystem.component.stoic.GoalTube
import com.ayan.keepup.core.designsystem.component.stoic.HeadingLink
import com.ayan.keepup.core.designsystem.component.stoic.HeadingNote
import com.ayan.keepup.core.designsystem.component.stoic.MonthCalendar
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.stoicCard
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.usecase.ProductivityRange

/*
 * The raised lower half of Progress (Momentum `01_Progress`): Focus time with its chart, the
 * three tiles, Activity (month), Best day (all time), Goals, Focus by category and When you
 * focus best. Every section heading is a 22/27 title, 28 dp under the section before it.
 */

/**
 * The tinted card with the total, its change (or "Since September 14"), the chart and its key.
 * [picked] is the tube whose time shows in the bubble; [onPick] changes it.
 */
@Composable
internal fun FocusTimeCard(ui: ProductivityUi, picked: Int?, onPick: (Int) -> Unit) {
    StoicCard(tinted = true, rim = true, spacing = 0.dp) {
        Text(ui.total, style = StoicType.HeroNumber, color = StoicColors.Ink, softWrap = false)
        ui.totalNote?.let { note ->
            Row(
                Modifier.padding(top = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (ui.totalRising) Icon(StoicIcons.Rise, contentDescription = null, tint = StoicColors.Accent)
                // A rise is sage; the same or less reads quietly.
                val rising = ui.totalRising || ui.range == ProductivityRange.ALL_TIME
                Text(note, style = StoicType.BodySmallMedium, color = if (rising) StoicColors.Accent else StoicColors.Soft)
            }
        }
        // 61 dp from the total line to the tubes, 39 of them are the bubble's room.
        val chart = ui.chart
        val chartModifier = Modifier.padding(top = 22.dp)
        when (ui.range) {
            ProductivityRange.WEEK -> FocusTubes(chart.tubes, picked, onPick, chart.description, chartModifier)
            ProductivityRange.MONTH -> FocusMonthBars(chart.tubes, picked, onPick, chart.description, chart.monthLabels, chartModifier)
            ProductivityRange.ALL_TIME -> FocusTubes(chart.tubes, picked, onPick, chart.description, chartModifier, tubeWidth = 44.dp)
        }
        ChartKey(chart.key, Modifier.padding(top = if (ui.range == ProductivityRange.MONTH) 16.dp else 18.dp))
    }
}

/** The three tiles: "6" / "Active days" and so on (padding 14/14/13, radius 20). */
@Composable
internal fun StatTiles(metrics: List<Pair<String, String>>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        metrics.forEach { (value, label) ->
            Column(
                Modifier
                    .weight(1f)
                    .stoicCard(StoicShapes.SmallTile)
                    .padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 13.dp)
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                // A large system font shrinks the number and wraps the label (README 8.13).
                FitText(value, style = StoicType.StatValue, color = StoicColors.Ink, minScale = 0.6f)
                Text(label, style = StoicType.Label, color = StoicColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Month only: "Activity · 15 of 19 days" and the calendar of the month's days. */
@Composable
internal fun ActivitySection(calendar: CalendarUi) {
    SectionHeading("Activity", Modifier.padding(top = 28.dp)) { HeadingNote(calendar.summary) }
    StoicCard(Modifier.padding(top = 10.dp), contentPadding = 16.dp) {
        MonthCalendar(calendar.days, calendar.firstColumn, description = "Days with focus this month: ${calendar.summary}")
    }
}

/** All time only: the best day ever, with a trophy. */
@Composable
internal fun BestDayCard(best: BestDayUi) {
    StoicCard(Modifier.padding(top = 10.dp).semantics(mergeDescendants = true) {}, contentPadding = 16.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(StoicColors.TintTile, StoicShapes.IconTile), contentAlignment = Alignment.Center) {
                Icon(StoicIcons.Trophy, contentDescription = null, tint = StoicColors.Accent, modifier = Modifier.size(23.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Best day", style = StoicType.Label, color = StoicColors.Muted)
                Text(best.date, style = StoicType.RowTitle, color = StoicColors.Ink)
            }
            Text(best.time, style = StoicType.StatValue, color = StoicColors.Accent, softWrap = false)
        }
    }
}

/**
 * The user's week / month / year goals (T7): each card with its goal tube; tapping one changes it,
 * "+ Add goal" (id 0) makes one.
 */
@Composable
internal fun GoalsSection(goals: List<GoalRowUi>, onOpenGoal: (Long) -> Unit) {
    SectionHeading("Goals", Modifier.padding(top = 28.dp)) { HeadingLink("+ Add goal", onClick = { onOpenGoal(0) }) }
    if (goals.isEmpty()) {
        EmptyLine("Set the hours you aim for each week, month or year, for all your focus or one category.")
    } else {
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            goals.forEach { goal -> GoalCard(goal, onClick = { onOpenGoal(goal.id) }) }
        }
    }
}

@Composable
private fun GoalCard(goal: GoalRowUi, onClick: () -> Unit) {
    StoicCard(
        Modifier
            .clip(StoicShapes.Card)
            .clickable(role = Role.Button, onClickLabel = "Change goal", onClick = onClick),
        contentPadding = 16.dp,
        spacing = 0.dp,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            Text(goal.title, style = StoicType.ListValue, color = StoicColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = StoicColors.Ink, fontWeight = FontWeight.SemiBold)) { append(goal.done) }
                    append(" of ${goal.target}")
                },
                style = StoicType.BodySmall,
                color = StoicColors.Muted,
                softWrap = false,
            )
        }
        GoalTube(goal.fraction, Modifier.padding(top = 13.dp, bottom = 11.dp), height = 14.dp, glow = false)
        Text(goal.status, style = StoicType.Label, color = if (goal.reached) StoicColors.Accent else StoicColors.Muted)
    }
}

/** How long a share of the category bar at least is, so a small category still shows. */
private const val MIN_SHARE = 0.04f

/** The bar's segments: the first four categories in their colours, the rest as one. */
@Composable
@ReadOnlyComposable
private fun categorySegments(categories: List<CategoryUi>): List<Pair<Float, Color>> {
    val total = categories.sumOf { it.seconds }.coerceAtLeast(1).toFloat()
    val own = categories.take(StoicColors.Categories.size).mapIndexed { i, c -> c.seconds / total to StoicColors.Categories[i] }
    val rest = categories.drop(StoicColors.Categories.size).sumOf { it.seconds } / total
    return (own + if (rest > 0f) listOf(rest to StoicColors.CategoryRest) else emptyList())
        .map { (share, colour) -> share.coerceAtLeast(MIN_SHARE) to colour }
}

/** Focus by category: a bar of shares and a row per category with its time. */
@Composable
internal fun CategoriesSection(categories: List<CategoryUi>) {
    SectionHeading("Focus by category", Modifier.padding(top = 28.dp))
    if (categories.isEmpty()) {
        EmptyLine("Nothing here yet. Record a session to see it.")
        return
    }
    StoicCard(Modifier.padding(top = 10.dp), spacing = 0.dp) {
        val segments = categorySegments(categories)
        Row(Modifier.fillMaxWidth().height(26.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            segments.forEachIndexed { i, (share, colour) ->
                val first = i == 0
                val last = i == segments.lastIndex
                val shape = RoundedCornerShape(
                    topStart = if (first) 13.dp else 5.dp,
                    bottomStart = if (first) 13.dp else 5.dp,
                    topEnd = if (last) 13.dp else 5.dp,
                    bottomEnd = if (last) 13.dp else 5.dp,
                )
                Box(Modifier.weight(share).fillMaxHeight().background(colour, shape))
            }
        }
        Column(Modifier.padding(top = 8.dp)) {
            categories.forEachIndexed { i, category ->
                val colour = StoicColors.Categories.getOrElse(i) { StoicColors.CategoryRest }
                CategoryRow(category, colour)
                if (i < categories.lastIndex) StoicDivider()
            }
        }
    }
}

@Composable
private fun CategoryRow(category: CategoryUi, colour: Color) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 42.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).background(colour, CircleShape))
        Text(category.name, style = StoicType.ListValue, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(category.time, style = StoicType.ListValue, color = StoicColors.Soft, softWrap = false)
    }
}

/** When you focus best (T8): "Most focus on Fridays, 7–9 pm" and the weekday × hour grid. */
@Composable
internal fun FocusBestSection(heatmap: HeatmapUi?) {
    SectionHeading("When you focus best", Modifier.padding(top = 28.dp))
    if (heatmap == null) {
        EmptyLine("Record a few sessions to see the days and hours you focus most.")
        return
    }
    StoicCard(Modifier.padding(top = 10.dp), spacing = 0.dp) {
        Text(
            buildAnnotatedString {
                append("Most focus on ")
                withStyle(SpanStyle(color = StoicColors.Ink)) { append("${heatmap.day},") }
                append("\n")
                withStyle(SpanStyle(color = StoicColors.Accent)) { append(heatmap.window) }
            },
            style = StoicType.SectionTitle,
            color = StoicColors.Muted,
            modifier = Modifier.semantics { contentDescription = heatmap.caption },
        )
        FocusHeatmapGrid(heatmap.levels, description = "Focus by weekday and hour. ${heatmap.caption}", modifier = Modifier.padding(top = 16.dp))
    }
}

/** What a section says while it has nothing to show (not drawn in Momentum: shown to the owner first). */
@Composable
private fun EmptyLine(text: String) {
    Text(text, style = StoicType.Body, color = StoicColors.Soft, modifier = Modifier.padding(top = 8.dp))
}
