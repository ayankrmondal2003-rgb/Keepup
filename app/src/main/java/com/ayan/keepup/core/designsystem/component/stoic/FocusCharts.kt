package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * One bar of [FocusBarChart]. [fraction] is its height as a share of the chart's top value
 * (0..1); [best] draws it dark (the best day); [label] goes under it (null = none).
 */
data class ChartBarData(val fraction: Float, val label: String?, val best: Boolean = false)

/**
 * Figma's "Daily bar chart" (Productivity, 310×83 in the FOCUS TIME card): three guides with
 * "8h / 4h / 0h" on the left, rounded bars standing on the bottom guide, letters under them.
 * Laid out in Figma units and stretched to the available width; the height stays 83 dp.
 * Bars are 20 wide in 40-unit slots for a week; with more bars (a month) they get thinner.
 */
@Composable
fun FocusBarChart(
    bars: List<ChartBarData>,
    axisLabels: Triple<String, String, String>,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth().height(CHART_HEIGHT.dp)) {
        val scale = maxWidth.value / CHART_WIDTH
        val slot = BARS_WIDTH / bars.size.coerceAtLeast(1)
        val barWidth = minOf(MAX_BAR_WIDTH, slot * 0.5f)

        Canvas(Modifier.fillMaxSize()) {
            val px = size.width / CHART_WIDTH // Figma unit → px horizontally
            val py = density // Figma unit → px vertically (1 unit = 1 dp)
            listOf(GUIDE_TOP, GUIDE_MID, GUIDE_BOTTOM).forEach { y ->
                drawRect(StoicColors.ChartGuide, Offset(GUIDE_LEFT * px, y * py), Size((CHART_WIDTH - GUIDE_LEFT) * px, 1 * py))
            }
            bars.forEachIndexed { i, bar ->
                if (bar.fraction <= 0f) return@forEachIndexed
                val height = maxOf(MIN_BAR_HEIGHT, bar.fraction.coerceAtMost(1f) * (GUIDE_BOTTOM - GUIDE_TOP))
                val left = BARS_LEFT + slot * i + (slot - barWidth) / 2
                drawRoundRect(
                    color = if (bar.best) StoicColors.ChartBarBest else StoicColors.ChartBar,
                    topLeft = Offset(left * px, (GUIDE_BOTTOM - height) * py),
                    size = Size(barWidth * px, height * py),
                    cornerRadius = CornerRadius(minOf(4f, barWidth / 2) * py),
                )
            }
        }
        // Axis labels, each centred on its guide (11 dp tall lines).
        listOf(axisLabels.first to GUIDE_TOP, axisLabels.second to GUIDE_MID, axisLabels.third to GUIDE_BOTTOM).forEach { (text, y) ->
            Text(text, style = StoicType.Axis, color = StoicColors.Muted, modifier = Modifier.offset(y = (y - 6).dp))
        }
        // Labels under the bars, centred on them.
        bars.forEachIndexed { i, bar ->
            val label = bar.label ?: return@forEachIndexed
            val centre = (BARS_LEFT + slot * (i + 0.5f)) * scale
            Text(
                label,
                style = StoicType.AxisMedium,
                color = StoicColors.Muted,
                textAlign = TextAlign.Center,
                softWrap = false,
                modifier = Modifier
                    .width(LABEL_BOX.dp)
                    .offset(x = (centre - LABEL_BOX / 2).dp, y = LABELS_TOP.dp),
            )
        }
    }
}

// Figma's chart frame (node 32:316), in its own units.
private const val CHART_WIDTH = 310f
private const val CHART_HEIGHT = 83f
private const val GUIDE_LEFT = 23f
private const val GUIDE_TOP = 6f
private const val GUIDE_MID = 35f
private const val GUIDE_BOTTOM = 64f
private const val BARS_LEFT = 25f
private const val BARS_WIDTH = 280f
private const val MAX_BAR_WIDTH = 20f
private const val MIN_BAR_HEIGHT = 2f
private const val LABELS_TOP = 70f
private const val LABEL_BOX = 28f

/** How a day cell under "Activity" looks. */
data class ActivityCellData(
    val label: String,
    /** 0 = none … 4 = most (see [StoicColors.ActivityLevels]). */
    val level: Int,
    val isToday: Boolean = false,
    val future: Boolean = false,
)

/**
 * Figma's "Daily activity" row: equal cells 6 dp apart, radius 6, padding 6, the date in
 * Medium 10. Today has its own fill and a 1 dp border. With more than 7 cells (a month)
 * they wrap into rows of 7, starting at [firstColumn] (0 = Monday), like a calendar.
 */
@Composable
fun ActivityCells(cells: List<ActivityCellData>, modifier: Modifier = Modifier, firstColumn: Int = 0) {
    val padded: List<ActivityCellData?> = List(firstColumn) { null } + cells
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        padded.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until 7).forEach { i ->
                    val cell = week.getOrNull(i)
                    if (cell == null) Spacer(Modifier.weight(1f)) else ActivityCell(cell, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ActivityCell(cell: ActivityCellData, modifier: Modifier) {
    val fill = when {
        cell.isToday -> StoicColors.ActivityToday
        cell.future -> StoicColors.ActivityLevels[0]
        else -> StoicColors.ActivityLevels[cell.level.coerceIn(0, StoicColors.ActivityLevels.lastIndex)]
    }
    Box(
        modifier
            .clip(StoicShapes.DayCell)
            .background(fill)
            .then(if (cell.isToday) Modifier.border(1.dp, StoicColors.ActivityTodayBorder, StoicShapes.DayCell) else Modifier)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            cell.label,
            style = StoicType.CaptionMedium,
            color = if (cell.future) StoicColors.Muted else StoicColors.Ink,
            softWrap = false,
        )
    }
}

/**
 * "When you focus best" (Phase 4 T8; not in Figma): 7 rows (Monday first) × 24 hours of small
 * rounded cells in the Activity colours, weekday letters on the left, "12 am / 6 am / 12 pm /
 * 6 pm" under the columns they start. [levels] = 168 values 0..4, `levels[day * 24 + hour]`.
 */
@Composable
fun FocusHeatmapGrid(
    levels: List<Int>,
    description: String,
    modifier: Modifier = Modifier,
    dayLabels: List<String> = listOf("M", "T", "W", "T", "F", "S", "S"),
    hourLabels: List<Pair<Int, String>> = listOf(0 to "12 am", 6 to "6 am", 12 to "12 pm", 18 to "6 pm"),
) {
    val gridHeight = HEAT_ROW * 7 + HEAT_ROW_GAP * 6
    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(HEAT_LABEL_COLUMN.dp), verticalArrangement = Arrangement.spacedBy(HEAT_ROW_GAP.dp)) {
                dayLabels.forEach { letter ->
                    Box(Modifier.height(HEAT_ROW.dp), contentAlignment = Alignment.CenterStart) {
                        Text(letter, style = StoicType.AxisMedium, color = StoicColors.Muted, softWrap = false)
                    }
                }
            }
            Canvas(Modifier.weight(1f).height(gridHeight.dp)) {
                val gap = HEAT_GAP.dp.toPx()
                val cellWidth = (size.width - gap * 23) / 24
                val cellHeight = HEAT_ROW.dp.toPx()
                val rowGap = HEAT_ROW_GAP.dp.toPx()
                val radius = CornerRadius(HEAT_RADIUS.dp.toPx())
                for (day in 0 until 7) {
                    for (hour in 0 until 24) {
                        val level = levels.getOrElse(day * 24 + hour) { 0 }.coerceIn(0, StoicColors.ActivityLevels.lastIndex)
                        drawRoundRect(
                            color = StoicColors.ActivityLevels[level],
                            topLeft = Offset(hour * (cellWidth + gap), day * (cellHeight + rowGap)),
                            size = Size(cellWidth, cellHeight),
                            cornerRadius = radius,
                        )
                    }
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(start = HEAT_LABEL_COLUMN.dp)) {
            val column = (maxWidth - (HEAT_GAP * 23).dp) / 24 + HEAT_GAP.dp
            hourLabels.forEach { (hour, text) ->
                Text(text, style = StoicType.Axis, color = StoicColors.Muted, softWrap = false, modifier = Modifier.offset(x = column * hour))
            }
        }
    }
}

private const val HEAT_LABEL_COLUMN = 16f
private const val HEAT_ROW = 13f
private const val HEAT_ROW_GAP = 3f
private const val HEAT_GAP = 2f
private const val HEAT_RADIUS = 2.5f

@Preview(widthDp = 390)
@Composable
private fun FocusChartsPreview() = StoicPreview {
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        HeroCard {
            FocusBarChart(
                bars = listOf(0.03f, 0.49f, 0.37f, 0.61f, 0.98f, 0.33f, 0.24f).zip(listOf("M", "T", "W", "T", "F", "S", "S"))
                    .mapIndexed { i, (f, l) -> ChartBarData(f, l, best = i == 4) },
                axisLabels = Triple("8h", "4h", "0h"),
            )
        }
        ActivityCells(
            listOf(0, 3, 1, 3, 4, 1, 0).mapIndexed { i, level ->
                ActivityCellData("${18 + i}", level, isToday = i == 6)
            },
        )
        ActivityCells(
            (1..31).map { ActivityCellData("$it", it % 5, isToday = it == 21, future = it > 21) },
            firstColumn = 1,
        )
        // Evenings on weekdays, mornings at the weekend.
        FocusHeatmapGrid(
            levels = List(7 * 24) { i ->
                val day = i / 24
                val hour = i % 24
                when {
                    day < 5 && hour in 17..21 -> 1 + (hour + day) % 4
                    day >= 5 && hour in 9..11 -> 2 + hour % 3
                    else -> 0
                }
            },
            description = "Most focus on Mondays · 7–9 pm",
        )
    }
}
