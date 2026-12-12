package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.designsystem.theme.RecordingColors

/**
 * Daily-goal ring from the Home hero card: 104 dp box, radius 44, 9 dp stroke,
 * cream track, sage progress with round caps, starting at 12 o'clock.
 *
 * @param progress 0f..1f (values above 1 are drawn as a full ring).
 */
@Composable
fun ProgressRing(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    radius: Dp = 44.dp,
    strokeWidth: Dp = 9.dp,
    trackColor: Color = FocusColors.Card,
    progressColor: Color = FocusColors.Sage,
    contentDescription: String = label,
) {
    Box(
        modifier = modifier
            .size(size)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = radius.toPx()
            val stroke = strokeWidth.toPx()
            drawCircle(color = trackColor, radius = r, style = Stroke(stroke))
            val sweep = 360f * progress.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(label, style = FocusType.RingLabel, color = FocusColors.Ink)
    }
}

/** State of one dot in [ProgressDots]. */
enum class DotState { Done, Current, Upcoming }

/**
 * The row of 10 dp dots under the recording timer (10 dp gap):
 * done = solid accent, current = accent ring + 40% fill, upcoming = grey ring.
 */
@Composable
fun ProgressDots(dots: List<DotState>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        dots.forEach { state ->
            val base = Modifier.size(10.dp).clip(CircleShape)
            val styled = when (state) {
                DotState.Done -> base.background(RecordingColors.Accent)
                DotState.Current -> base.background(RecordingColors.AccentFaint).border(1.5.dp, RecordingColors.Accent, CircleShape)
                DotState.Upcoming -> base.border(1.5.dp, RecordingColors.InactiveDot, CircleShape)
            }
            Box(styled)
        }
    }
}

/**
 * Circle "our goal this week" bar: 12 dp pill with a cream track, filled by
 * coloured parts (one per friend). Fractions are of the whole bar (0..1).
 */
@Composable
fun SegmentedGoalBar(parts: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(FocusShapes.Pill)
            .background(FocusColors.Card),
    ) {
        parts.forEach { (fraction, color) ->
            if (fraction > 0f) Box(Modifier.fillMaxHeight().weight(fraction).background(color))
        }
        val rest = 1f - parts.sumOf { it.first.toDouble() }.toFloat()
        if (rest > 0f) Box(Modifier.fillMaxHeight().weight(rest))
    }
}

@Preview(widthDp = 390)
@Composable
private fun ProgressRingPreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.background(FocusColors.SageLight)) { ProgressRing(0.76f, "76%") }
        SegmentedGoalBar(
            listOf(
                0.20f to FocusColors.LilacSelectedBorder, 0.18f to FocusColors.Terracotta, 0.15f to FocusColors.Sage,
                0.13f to FocusColors.Mustard, 0.14f to FocusColors.LilacMid,
            ),
        )
    }
}

@Preview(widthDp = 200)
@Composable
private fun ProgressDotsPreview() = PreviewSurface(dark = true) {
    ProgressDots(listOf(DotState.Done, DotState.Current, DotState.Upcoming, DotState.Upcoming))
}
