package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusType

/**
 * A strip of washi tape stuck across the top edge of a polaroid.
 * Positions are measured like CSS `position: absolute` from the polaroid's
 * padding box: [left] from its left edge, [top] (negative = above the paper).
 */
data class TapeSpec(
    val color: Color,
    val left: Dp,
    val top: Dp,
    val width: Dp,
    val height: Dp,
    val rotationDegrees: Float,
)

/**
 * Polaroid photo frame used on Home, Setup (camera preview) and Recap (video).
 *
 * Mirrors the CSS: white paper, 1 dp #E5DDCF border, padding (top/sides only),
 * [contentWidth] wide inner column, a centred Caveat caption, an optional tape
 * strip, and a slight rotation. Like CSS transforms, rotation is visual only and
 * does not change layout.
 *
 * @param photo the picture area; give it its own size (e.g. 90×86 on Home).
 */
@Composable
fun Polaroid(
    contentWidth: Dp,
    caption: String,
    modifier: Modifier = Modifier,
    framePadding: Dp = 10.dp,
    rotationDegrees: Float = 0f,
    tape: TapeSpec? = null,
    paperColor: Color = FocusColors.PolaroidPaper,
    captionStyle: TextStyle = FocusType.HandCaption,
    captionPadding: PaddingValues = PaddingValues(top = 6.dp, bottom = 8.dp),
    photo: @Composable () -> Unit,
) {
    Box(modifier.rotate(rotationDegrees)) {
        Column(
            modifier = Modifier
                .background(paperColor)
                .border(1.dp, FocusColors.Border)
                .padding(1.dp) // keep content inside the 1 dp border, like CSS content-box
                .padding(start = framePadding, end = framePadding, top = framePadding),
        ) {
            Box(Modifier.width(contentWidth)) { photo() }
            Text(
                text = caption,
                style = captionStyle,
                color = FocusColors.Ink,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .width(contentWidth)
                    .padding(captionPadding),
            )
        }
        if (tape != null) {
            Box(
                Modifier
                    // +1 dp: CSS offsets start inside the border.
                    .offset(x = tape.left + 1.dp, y = tape.top + 1.dp)
                    .size(tape.width, tape.height)
                    .rotate(tape.rotationDegrees)
                    .background(tape.color),
            )
        }
    }
}

/** Beige stand-in for a photo/video ("camera preview", "time-lapse frame"). */
@Composable
fun PhotoPlaceholder(modifier: Modifier = Modifier, label: String? = null) {
    Box(modifier.background(FocusColors.PhotoPlaceholder), contentAlignment = Alignment.Center) {
        if (label != null) Text(label, style = FocusType.Body, color = FocusColors.Muted)
    }
}
