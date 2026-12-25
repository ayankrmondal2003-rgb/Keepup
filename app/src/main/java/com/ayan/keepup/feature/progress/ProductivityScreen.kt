package com.ayan.keepup.feature.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.HeadingNote
import com.ayan.keepup.core.designsystem.component.stoic.LocalTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.StreakCalculator
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private val RANGE_LABELS = listOf("Week", "Month", "All time")

/**
 * The Progress tab (Momentum `01_Progress`): the logo, streak and picture, the headline, the
 * start card, today against the daily goal, then a raised lower half with Focus time
 * (Week / Month / All time), the goals (T7), the categories and when the user focuses best (T8).
 * From Sunday 6 pm through Monday it also offers the new weekly wrap (step 19), until opened.
 */
@Composable
fun ProductivityScreen(
    onOpenGoal: (Long) -> Unit,
    onOpenWrap: (Int) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenRecord: () -> Unit,
    viewModel: ProductivityViewModel = hiltViewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val wrap by viewModel.wrap.collectAsStateWithLifecycle()
    ProductivityContent(
        ui,
        onSelectRange = viewModel::selectRange,
        onOpenGoal = onOpenGoal,
        wrap = wrap,
        onOpenWrap = onOpenWrap,
        onOpenProfile = onOpenProfile,
        onOpenRecord = onOpenRecord,
    )
}

/** The page itself; internal so the debug stills screen can draw it with sample sessions. */
@Composable
internal fun ProductivityContent(
    ui: ProductivityUi?,
    onSelectRange: (ProductivityRange) -> Unit,
    onOpenGoal: (Long) -> Unit = {},
    wrap: WrapOfferUi? = null,
    onOpenWrap: (Int) -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenRecord: () -> Unit = {},
) {
    // The page scrolls under the status bar (as every tab page); the lower half reaches the bottom.
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        val viewport = maxHeight
        if (ui == null) return@BoxWithConstraints
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopThenLowerHalf(
                minHeight = viewport,
                top = {
                    Column(Modifier.padding(horizontal = StoicSpacing.ScreenHorizontal).padding(top = StoicSpacing.ScreenTop)) {
                        ProgressHeader(ui.streak, ui.initial, onOpenProfile)
                        ProgressHeadline(ui.dateLine)
                        Box(Modifier.padding(top = 22.dp)) { StartCard(ui.timerLine, onStart = onOpenRecord) }
                        wrap?.let { Box(Modifier.padding(top = 14.dp)) { WrapCard(it, onOpen = { onOpenWrap(it.week) }) } }
                        Box(Modifier.padding(top = 14.dp)) { TodayCard(ui.today) }
                    }
                },
                lowerHalf = { LowerHalf(ui, onSelectRange, onOpenGoal, Modifier.padding(top = 24.dp)) },
            )
        }
    }
}

/**
 * [top], then [lowerHalf] under it, together at least [minHeight] tall: the lower half grows to
 * reach the bottom of the screen when there is little to show, and is as long as it needs
 * otherwise. (A weight would fix it to the room left on screen and squeeze its content.)
 */
@Composable
private fun TopThenLowerHalf(minHeight: Dp, top: @Composable () -> Unit, lowerHalf: @Composable () -> Unit) {
    Layout(contents = listOf(top, lowerHalf)) { (topParts, lowerParts), constraints ->
        val width = constraints.maxWidth
        val upper = topParts.first().measure(Constraints(minWidth = width, maxWidth = width))
        val lowerMin = (minHeight.roundToPx() - upper.height).coerceAtLeast(0)
        val lower = lowerParts.first().measure(Constraints(minWidth = width, maxWidth = width, minHeight = lowerMin))
        layout(width, upper.height + lower.height) {
            upper.place(0, 0)
            lower.place(0, upper.height)
        }
    }
}

/** The raised lower half: the Sheet colour, top corners 32 with a faint white line along them. */
@Composable
private fun LowerHalf(
    ui: ProductivityUi,
    onSelectRange: (ProductivityRange) -> Unit,
    onOpenGoal: (Long) -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    Column(
        modifier
            .fillMaxWidth()
            .background(StoicColors.Sheet, shape)
            .innerShadow(shape, Shadow(radius = 0.dp, color = StoicSurfaces.RaisedHalfEdge, offset = DpOffset(0.dp, 1.dp)))
            // The bar's room at the bottom (122 dp in the drawing, where the bar is 16 dp from the edge).
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = LocalTabBarSpace.current),
    ) {
        SectionHeading("Focus time") { HeadingNote(ui.rangeLabel) }
        SegmentedChips(
            options = RANGE_LABELS,
            selectedIndex = ui.range.ordinal,
            onSelect = { onSelectRange(ProductivityRange.entries[it]) },
            modifier = Modifier.padding(top = 14.dp),
            height = 44.dp,
        )
        // The tube the user tapped (−1: none yet, so the best one shows); a new range starts afresh.
        var tapped by rememberSaveable(ui.range) { mutableIntStateOf(-1) }
        val picked = if (tapped in ui.chart.tubes.indices) tapped else ui.chart.picked
        Box(Modifier.padding(top = 14.dp)) { FocusTimeCard(ui, picked, onPick = { tapped = it }) }
        Box(Modifier.padding(top = 10.dp)) { StatTiles(ui.metrics) }
        ui.calendar?.let { ActivitySection(it) }
        ui.bestDay?.let { BestDayCard(it) }
        GoalsSection(ui.goals, onOpenGoal)
        CategoriesSection(ui.categories)
        FocusBestSection(ui.heatmap)
    }
}

// ---- Previews only: made-up sessions (never shown in the app) ------------------------------------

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
    val prefs = ProgressPrefs(dailyGoalMinutes = 360, timer = TimerSettings(mode = TimerMode.Pomodoro))
    return summary.toUi(today, prefs).copy(
        goals = goals.map { goalRow(com.ayan.keepup.domain.usecase.PeriodTotals.progress(it, sessions, today, zone), today) },
        heatmap = com.ayan.keepup.domain.usecase.FocusHeatmapCalculator.of(sessions, summary.firstDay, summary.lastDay, zone).toUi(),
    )
}

@Composable
private fun ProgressPreview(range: ProductivityRange) = StoicTheme {
    CompositionLocalProvider(LocalTabBarSpace provides 122.dp) {
        Box(Modifier.fillMaxSize().stoicPage()) { ProductivityContent(previewUi(range), onSelectRange = {}) }
    }
}

@Preview(widthDp = 390, heightDp = 2300)
@Composable
private fun ProductivityWeekPreview() = ProgressPreview(ProductivityRange.WEEK)

@Preview(widthDp = 390, heightDp = 2600)
@Composable
private fun ProductivityMonthPreview() = ProgressPreview(ProductivityRange.MONTH)

@Preview(widthDp = 390, heightDp = 2300)
@Composable
private fun ProductivityAllTimePreview() = ProgressPreview(ProductivityRange.ALL_TIME)
