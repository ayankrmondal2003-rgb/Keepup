package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusType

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
            val topLeft = Offset(center.x - r, center.y - r)
            val arcSize = Size(r * 2, r * 2)
            val stroke = strokeWidth.toPx()
            drawCircle(color = trackColor, radius = r, style = Stroke(stroke))
            val sweep = 360f * progress.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(label, style = FocusType.RingLabel, color = FocusColors.Ink)
    }
}
