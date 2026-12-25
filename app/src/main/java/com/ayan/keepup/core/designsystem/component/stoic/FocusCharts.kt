package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicType

/*
 * The Momentum charts (README 6): glass tubes that fill with light (week, all time), the month's
 * thin bars, the goal tube, the month calendar and the weekday × hour heatmap.
 */

/** How tall a chart's tubes are, and the room the picked day's bubble takes above them. */
private val TubeHeight = 156.dp
private val BubbleSpace = 39.dp

/**
 * One tube (a day or a month) or one thin bar of a month. [fraction] is its share of a full tube
 * (0..1); [bubble] is what the bubble says when it is picked; [description] is read by TalkBack.
 */
data class TubeData(
    val fraction: Float,
    val bubble: String,
    val description: String,
    val label: String? = null,
    /** The best day (or month) of the chart: the brightest fill and a glow. */
    val best: Boolean = false,
    /** Today (or this month): its letter in white SemiBold with a sage dot under it. */
    val current: Boolean = false,
    /** A dashed outline instead of the glass: a day still to come, or a month without any focus. */
    val dashed: Boolean = false,
    /** Can be tapped to show its time (days still to come can't). */
    val pickable: Boolean = true,
    /** Any focus at all: a small fill shows even when [fraction] rounds to nothing. */
    val hasFocus: Boolean = fraction > 0f,
)

/** The fill's colours from the top: the best one, then by its share of a full tube (README 3.3). */
@Composable
@ReadOnlyComposable
private fun fillStops(tube: TubeData): List<Pair<Float, Color>> = when {
    tube.best -> StoicSurfaces.TubeBest
    tube.fraction >= 0.66f -> StoicSurfaces.TubeHigh
    tube.fraction >= 0.45f -> StoicSurfaces.TubeMid
    else -> StoicSurfaces.TubeLow
}

/**
 * The week's 7 days or all time's 6 months as glass tubes standing apart ([tubeWidth] 36 or 44),
 * their labels under them. Tapping anywhere above a tube picks it ([onPick]); the picked one shows
 * its time in a sage bubble. [description] is the one sentence TalkBack reads for the whole chart.
 * The tubes fill from the bottom when the chart first appears (README 9), 40 ms apart.
 */
@Composable
fun FocusTubes(
    tubes: List<TubeData>,
    picked: Int?,
    onPick: (Int) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    tubeWidth: Dp = 36.dp,
) {
    val growth = rememberTubeGrowth(tubes.size)
    BoxWithConstraints(modifier.fillMaxWidth().then(growth.startWhenSeen).semantics { contentDescription = description }) {
        val count = tubes.size.coerceAtLeast(1)
        val gap = if (count > 1) ((maxWidth - tubeWidth * count) / (count - 1)).coerceAtLeast(0.dp) else 0.dp
        val step = tubeWidth + gap
        Column {
            PickedBubble(picked?.let { tubes.getOrNull(it)?.bubble }, centre = tubeWidth / 2 + step * (picked ?: 0))
            Row(
                Modifier
                    .fillMaxWidth()
                    .pickByPosition(tubes, step) { onPick(it) },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                tubes.forEachIndexed { i, tube ->
                    Column(
                        Modifier.tubeSemantics(tube, i == picked) { onPick(i) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        GlassTube(tube, Modifier.size(tubeWidth, TubeHeight)) { growth.of(i) }
                        Text(
                            tube.label.orEmpty(),
                            style = if (tube.current) StoicType.LabelStrong else StoicType.LabelMedium,
                            color = if (tube.current) StoicColors.Ink else StoicColors.Muted,
                            softWrap = false,
                            modifier = Modifier.padding(top = 9.dp),
                        )
                        Box(
                            Modifier
                                .padding(top = 4.dp)
                                .size(4.dp)
                                .background(if (tube.current) StoicColors.Accent else Color.Transparent, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The month as thin bars, 3 dp apart (radius 4, a faint track behind each). [labels] are the
 * day numbers shown under it (index → "8"). Tapping picks the nearest day, as in [FocusTubes].
 */
@Composable
fun FocusMonthBars(
    bars: List<TubeData>,
    picked: Int?,
    onPick: (Int) -> Unit,
    description: String,
    labels: List<Pair<Int, String>>,
    modifier: Modifier = Modifier,
) {
    // 31 bars share the stagger of about seven tubes, so the month fills as quickly as a week.
    val growth = rememberTubeGrowth(bars.size, staggerMs = StoicMotion.BARS_STAGGER_TOTAL_MS / (bars.size - 1).coerceAtLeast(1))
    BoxWithConstraints(modifier.fillMaxWidth().then(growth.startWhenSeen).semantics { contentDescription = description }) {
        val count = bars.size.coerceAtLeast(1)
        val gap = 3.dp
        val column = (maxWidth - gap * (count - 1)) / count
        val step = column + gap
        Column {
            PickedBubble(picked?.let { bars.getOrNull(it)?.bubble }, centre = column / 2 + step * (picked ?: 0))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(TubeHeight)
                    .pickByPosition(bars, step) { onPick(it) },
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                bars.forEachIndexed { i, bar ->
                    MonthBar(bar, Modifier.weight(1f).fillMaxHeight().tubeSemantics(bar, i == picked) { onPick(i) }) { growth.of(i) }
                }
            }
            Box(Modifier.fillMaxWidth().padding(top = 9.dp).height(17.dp)) {
                labels.forEach { (index, text) ->
                    Text(
                        text,
                        style = StoicType.LabelMedium,
                        color = StoicColors.Muted,
                        softWrap = false,
                        modifier = Modifier.centredAt(column / 2 + step * index),
                    )
                }
            }
        }
    }
}

/** Picks the tube under a tap: the one whose slot ([step] wide) holds x. Days still to come are skipped. */
private fun Modifier.pickByPosition(tubes: List<TubeData>, step: Dp, onPick: (Int) -> Unit): Modifier =
    pointerInput(tubes, step) {
        detectTapGestures { offset ->
            val index = (offset.x / step.toPx()).toInt().coerceIn(0, tubes.lastIndex)
            if (tubes.getOrNull(index)?.pickable == true) onPick(index)
        }
    }

/** Each tube is its own TalkBack item: "Friday, 6h 40m", selectable when it can be picked. */
private fun Modifier.tubeSemantics(tube: TubeData, isPicked: Boolean, onPick: () -> Unit): Modifier =
    clearAndSetSemantics {
        contentDescription = tube.description
        if (tube.pickable) {
            role = Role.Button
            selected = isPicked
            onClick { onPick(); true }
        }
    }

/** Places a child with its centre at [x] (inside the parent's width), for labels and the bubble. */
private fun Modifier.centredAt(x: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    val left = (x.roundToPx() - placeable.width / 2).coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
    layout(constraints.maxWidth, placeable.height) { placeable.place(left, 0) }
}

/**
 * The sage bubble above the picked tube (29 tall, a 6 dp pointer down to it). It stays inside
 * the chart near the edges; the pointer always points at [centre].
 */
@Composable
private fun PickedBubble(text: String?, centre: Dp) {
    val colors = StoicColors.current
    Box(Modifier.fillMaxWidth().height(BubbleSpace)) {
        if (text == null) return@Box
        Canvas(Modifier.fillMaxSize()) {
            val x = centre.toPx()
            val top = 28.dp.toPx()
            val half = 6.dp.toPx()
            drawPath(
                Path().apply {
                    moveTo(x - half, top)
                    lineTo(x + half, top)
                    lineTo(x, top + 6.dp.toPx())
                    close()
                },
                colors.Accent,
            )
        }
        Box(
            Modifier
                .centredAt(centre)
                .height(29.dp)
                .background(StoicColors.Accent, CircleShape)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, style = StoicType.LabelStrong, color = StoicColors.OnPrimary, softWrap = false, maxLines = 1)
        }
    }
}

/**
 * One glass tube: the dark glass with a 1 dp outline that fades from sage at the top, and a fill
 * 2 dp inside it, standing on the bottom. Dashed when it is still to come.
 */
@Composable
private fun GlassTube(tube: TubeData, modifier: Modifier, growth: () -> Float = { 1f }) {
    val shape = CircleShape
    Box(
        modifier.then(
            if (tube.dashed) {
                Modifier.dashedOutline(StoicColors.FutureDay)
            } else {
                Modifier
                    .background(StoicSurfaces.TubeGlass, shape)
                    .border(1.dp, Brush.verticalGradient(listOf(StoicSurfaces.TubeOutlineTop, StoicSurfaces.TubeOutlineBottom)), shape)
            },
        ),
    ) {
        if (tube.dashed || !tube.hasFocus) return@Box
        // The fill is at most 6 dp shorter than the tube; a little focus still shows as a sliver.
        val fill = max(MinFill, (TubeHeight - 6.dp) * tube.fraction.coerceIn(0f, 1f))
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(2.dp)
                .fillMaxWidth()
                .height(fill)
                .riseInto(shape, growth)
                .then(if (tube.best) Modifier.dropShadow(shape, Shadow(radius = 22.dp, color = StoicSurfaces.TubeBestGlow)) else Modifier)
                .background(Brush.verticalGradient(*fillStops(tube).toTypedArray()), shape)
                .innerShadow(
                    shape,
                    if (tube.best) {
                        Shadow(radius = 9.dp, color = StoicSurfaces.TubeBestInnerGlow, spread = 2.dp)
                    } else {
                        Shadow(radius = 9.dp, color = StoicSurfaces.TubeShade, spread = 1.dp)
                    },
                ),
        )
    }
}

private val MinFill = 6.dp

/** One thin bar of the month: a faint track (dashed when still to come) and its fill from the bottom. */
@Composable
private fun MonthBar(bar: TubeData, modifier: Modifier, growth: () -> Float = { 1f }) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier.then(
            if (bar.dashed) Modifier.dashedOutline(StoicColors.FutureDayMonth, 4.dp) else Modifier.background(StoicSurfaces.MonthBarTrack, shape),
        ),
    ) {
        if (bar.dashed || !bar.hasFocus) return@Box
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(max(3.dp, TubeHeight * bar.fraction.coerceIn(0f, 1f)))
                .riseInto(shape, growth)
                .then(if (bar.best) Modifier.dropShadow(shape, Shadow(radius = 16.dp, color = StoicSurfaces.MonthBarBestGlow)) else Modifier)
                .background(Brush.verticalGradient(*fillStops(bar).toTypedArray()), shape),
        )
    }
}

/** The line under a chart: a little tube for a key and what a full tube means. */
@Composable
fun ChartKey(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        StoicDivider()
        Row(
            Modifier.padding(top = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp, 18.dp).background(Brush.verticalGradient(StoicSurfaces.TubeKey), RoundedCornerShape(4.dp)))
            Text(text, style = StoicType.Label, color = StoicColors.Muted)
        }
    }
}

/**
 * The goal tube (README 6, replaces the old progress line): a glowing sage fill, a small sage tick
 * after it, then the hatched rest. [height] 32 on Today, 14 for goals and storage. A little
 * progress still shows as a circle; a full goal is only the full tube; nothing yet = only the rest.
 */
@Composable
fun GoalTube(fraction: Float, modifier: Modifier = Modifier, height: Dp = 32.dp, glow: Boolean = true) {
    val hatchLine = StoicSurfaces.HatchLine
    val share = fraction.coerceIn(0f, 1f)
    val pill = CircleShape
    BoxWithConstraints(modifier.fillMaxWidth().height(height)) {
        val full = share >= 1f
        val tick = 4.dp
        val gap = 4.dp
        val fillWidth = if (full) maxWidth else (maxWidth * share).coerceIn(height, max(height, maxWidth - tick - gap * 2))
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            if (share > 0f) {
                Box(
                    Modifier
                        .width(fillWidth)
                        .fillMaxHeight()
                        .then(if (glow) Modifier.dropShadow(pill, Shadow(radius = 24.dp, color = StoicSurfaces.GoalTubeGlow)) else Modifier)
                        .background(Brush.verticalGradient(*StoicSurfaces.GoalTube.toTypedArray()), pill)
                        .innerShadow(pill, Shadow(radius = height * 0.34f, color = StoicSurfaces.GoalTubeInnerGlow, spread = max(1.dp, height * 0.09f)))
                        .border(1.dp, StoicSurfaces.GoalTubeRing, pill),
                )
            }
            if (!full) {
                if (share > 0f) {
                    Box(Modifier.size(tick, max(5.dp, height * 0.34f)).background(StoicColors.Accent, RoundedCornerShape(2.dp)))
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pill)
                        .background(StoicSurfaces.HatchBase)
                        .drawBehind { drawHatch(hatchLine) }
                        .border(1.dp, StoicSurfaces.HatchRing, pill),
                )
            }
        }
    }
}

/** 1 dp lines every 5 dp, leaning like CSS's 104° stripes (the goal tube's rest, the group goal's rest). */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHatch(lineColor: Color) {
    val step = 5.dp.toPx()
    val line = 1.dp.toPx()
    val reach = size.width + size.height
    rotate(14f) {
        var x = -reach
        while (x < reach * 2) {
            drawLine(lineColor, Offset(x, -reach), Offset(x, reach * 2), strokeWidth = line)
            x += step
        }
    }
}

/** One day of [MonthCalendar]: its date, focus level 0..4 and whether it is today or still to come. */
data class CalendarDay(val label: String, val level: Int, val isToday: Boolean = false, val future: Boolean = false)

/**
 * The month as a calendar (Progress, Month): weekday letters, then rows of 7 days 6 dp apart (36
 * tall, radius 12) in the activity colours; the 1st sits under its weekday ([firstColumn], 0 =
 * Monday). Today has a white ring outside it; days still to come are dashed.
 */
@Composable
fun MonthCalendar(
    days: List<CalendarDay>,
    firstColumn: Int,
    description: String,
    modifier: Modifier = Modifier,
    weekdays: List<String> = listOf("M", "T", "W", "T", "F", "S", "S"),
) {
    val padded: List<CalendarDay?> = List(firstColumn) { null } + days
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            weekdays.forEach {
                Text(it, style = StoicType.AxisMedium, color = StoicColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        padded.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until 7).forEach { i ->
                    val day = week.getOrNull(i)
                    if (day == null) Spacer(Modifier.weight(1f)) else CalendarCell(day, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CalendarCell(day: CalendarDay, modifier: Modifier) {
    val todayRing = StoicColors.ActivityTodayRing
    val level = day.level.coerceIn(0, StoicColors.ActivityLevels.lastIndex)
    Box(
        modifier
            .height(36.dp)
            .then(if (day.isToday) Modifier.drawBehind { drawTodayRing(todayRing) } else Modifier)
            .then(
                if (day.future) {
                    Modifier.dashedOutline(StoicColors.FutureDayMonth, 12.dp)
                } else {
                    Modifier.background(StoicColors.ActivityLevels[level], StoicShapes.DayCell)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.label,
            style = if (level > 2 && !day.future) StoicType.LabelStrong else StoicType.LabelMedium,
            color = if (day.future) StoicColors.Muted else StoicColors.ActivityText[level],
            softWrap = false,
        )
    }
}

/** A 1.5 dp white ring 2 dp outside today's cell (CSS: 0 0 0 2px card, 0 0 0 3.5px white). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTodayRing(ringColor: Color) {
    val ring = 1.5.dp.toPx()
    val out = 2.dp.toPx() + ring / 2f
    drawRoundRect(
        ringColor,
        topLeft = Offset(-out, -out),
        size = Size(size.width + out * 2, size.height + out * 2),
        cornerRadius = CornerRadius(12.dp.toPx() + out),
        style = Stroke(ring),
    )
}

/**
 * "When you focus best" (Phase 4 T8): 7 rows (Monday first) × 24 hours of small rounded cells in
 * the activity colours, weekday letters on the left, "12 am / 6 am / 12 pm / 6 pm" under the
 * columns they start. [levels] = 168 values 0..4, `levels[day * 24 + hour]`.
 */
@Composable
fun FocusHeatmapGrid(
    levels: List<Int>,
    description: String,
    modifier: Modifier = Modifier,
    dayLabels: List<String> = listOf("M", "T", "W", "T", "F", "S", "S"),
    hourLabels: List<Pair<Int, String>> = listOf(0 to "12 am", 6 to "6 am", 12 to "12 pm", 18 to "6 pm"),
) {
    val colors = StoicColors.current
    val gridHeight = HEAT_ROW * 7 + HEAT_ROW_GAP * 6
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        val level = levels.getOrElse(day * 24 + hour) { 0 }.coerceIn(0, colors.ActivityLevels.lastIndex)
                        drawRoundRect(
                            color = colors.ActivityLevels[level],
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
                Text(text, style = StoicType.AxisSmall, color = StoicColors.Muted, softWrap = false, modifier = Modifier.offset(x = column * hour))
            }
        }
    }
}

// The design's heatmap (README 7): letters 11 wide + 8 apart, cells 14 tall, 2.5 apart, radius 3.5.
private const val HEAT_LABEL_COLUMN = 19f
private const val HEAT_ROW = 14f
private const val HEAT_ROW_GAP = 3f
private const val HEAT_GAP = 2.5f
private const val HEAT_RADIUS = 3.5f

@Preview(widthDp = 390)
@Composable
private fun FocusChartsPreview() = StoicPreview {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val week = listOf(190, 285, 140, 330, 400, 250, null).zip(listOf("M", "T", "W", "T", "F", "S", "S"))
        FocusTubes(
            tubes = week.mapIndexed { i, (minutes, letter) ->
                TubeData(
                    fraction = (minutes ?: 0) / 360f,
                    bubble = "${(minutes ?: 0) / 60}h ${(minutes ?: 0) % 60}m",
                    description = letter,
                    label = letter,
                    best = i == 4,
                    current = i == 5,
                    dashed = minutes == null,
                    pickable = minutes != null,
                )
            },
            picked = 4,
            onPick = {},
            description = "Focus each day this week",
        )
        ChartKey("A full tube is your 6h daily goal. Tap a day to see it.")
        FocusMonthBars(
            bars = (1..31).map { d ->
                val minutes = if (d % 3 == 0) 0 else (d * 37) % 400
                TubeData((minutes / 360f), "Dec $d", "Dec $d", best = d == 18, dashed = d > 19, pickable = d <= 19)
            },
            picked = 17,
            onPick = {},
            description = "Focus each day this month",
            labels = listOf(0 to "1", 7 to "8", 14 to "15", 21 to "22", 28 to "29"),
        )
        GoalTube(0.69f)
        GoalTube(0.886f, height = 14.dp, glow = false)
        GoalTube(0.02f, height = 14.dp, glow = false)
        GoalTube(1f, height = 14.dp, glow = false)
        MonthCalendar(
            (1..31).map { CalendarDay("$it", (it * 7) % 5, isToday = it == 19, future = it > 19) },
            firstColumn = 1,
            description = "15 of 19 days with focus",
        )
        FocusHeatmapGrid(
            levels = List(7 * 24) { i ->
                val day = i / 24
                val hour = i % 24
                if (day < 5 && hour in 17..21) 1 + (hour + day) % 4 else 0
            },
            description = "Most focus on Fridays, 7–9 pm",
        )
    }
}
