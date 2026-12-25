package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * `SegmentBar` (README 6): [count] rounded parts in a row, [done] of them filled with [color] and
 * the next one filled [part] (0..1) from the left. Rounds on Record. Decoration: say the rounds in text.
 */
@Composable
fun SegmentBar(
    count: Int,
    done: Int,
    modifier: Modifier = Modifier,
    part: Float = 0f,
    height: Dp = 7.dp,
    gap: Dp = 6.dp,
    color: Color = StoicColors.Accent,
    empty: Color = StoicCameraColors.SegmentEmpty,
) {
    Row(modifier.height(height), horizontalArrangement = Arrangement.spacedBy(gap)) {
        repeat(count) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (i < done) color else empty),
            ) {
                if (i == done && part > 0f) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(part.coerceIn(0f, 1f)).clip(CircleShape).background(color))
                }
            }
        }
    }
}

/**
 * `TickRing` (README 6): the break countdown. 60 ticks round a 300 dp circle from the top,
 * clockwise (radius 126 to 144, every fifth to 148, 3.5 dp thick, round ends); the first
 * [ticksLeft] are sage (the time left), the rest faint. [content] sits in the middle.
 */
@Composable
fun TickRing(ticksLeft: Int, modifier: Modifier = Modifier, ticks: Int = 60, content: @Composable () -> Unit) {
    val colors = StoicColors.current
    Box(modifier.size(300.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(300.dp)) {
            // The drawing's 300-unit grid, scaled to this box.
            val unit = size.minDimension / 300f
            val centre = Offset(size.width / 2f, size.height / 2f)
            for (i in 0 until ticks) {
                val angle = i.toDouble() / ticks * 2 * PI - PI / 2
                val inner = 126f * unit
                val outer = (if (i % 5 == 0) 148f else 144f) * unit
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                drawLine(
                    color = if (i < ticksLeft) colors.Accent else StoicCameraColors.TickOff,
                    start = Offset(centre.x + inner * dx, centre.y + inner * dy),
                    end = Offset(centre.x + outer * dx, centre.y + outer * dy),
                    strokeWidth = 3.5f * unit,
                    cap = StrokeCap.Round,
                )
            }
        }
        content()
    }
}

/**
 * Focus quality (README 6, drawing 04c): a [size] ring [thickness] thick, its [fraction] in sage
 * from the top clockwise with round ends, the rest [StoicColors.ScoreTrack]; [content] (the score)
 * in the middle.
 */
@Composable
fun ScoreRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 62.dp,
    thickness: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = StoicColors.current
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = thickness.toPx()
            // The drawing's circle: radius 27 of 31, so the line ends 1 dp inside the edge.
            val inset = stroke / 2f + 1.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            drawArc(colors.ScoreTrack, 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            val sweep = 360f * fraction.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(
                    colors.Accent, -90f, sweep, useCenter = false, topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

@Preview(widthDp = 390, heightDp = 420)
@Composable
private fun RoundPartsPreview() = StoicPreview(background = StoicColors.Background, padding = 0.dp) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SegmentBar(count = 4, done = 1, part = 0.5f, modifier = Modifier.width(214.dp))
        TickRing(ticksLeft = 54) {}
    }
}
