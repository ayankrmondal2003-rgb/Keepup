package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusType

/**
 * A strip of washi tape across the top edge of a polaroid. Positions are measured like
 * CSS `position: absolute` from the polaroid's padding box: [left] from its left edge,
 * [top] (negative = sticking out above the paper).
 */
data class TapeSpec(
    val color: Color,
    val left: Dp,
    val top: Dp,
    val width: Dp,
    val height: Dp,
    val rotationDegrees: Float,
) {
    companion object {
        /** Small strip on Home's "today's pages" polaroids: 42×14, top −8. Colour = pastel @ 80%. */
        fun small(pastel: Color, left: Dp, rotationDegrees: Float) =
            TapeSpec(FocusColors.tape(pastel), left, (-8).dp, 42.dp, 14.dp, rotationDegrees)

        /** Large strip on the Setup/Recap polaroids: 60×18, top −9. */
        fun large(pastel: Color, left: Dp, rotationDegrees: Float) =
            TapeSpec(FocusColors.tape(pastel), left, (-9).dp, 60.dp, 18.dp, rotationDegrees)
    }
}

/**
 * Polaroid photo frame (Home pages, Setup camera preview, Recap video, Circle feed).
 *
 * Mirrors the CSS exactly: paper colour, 1 dp #E5DDCF border, padding on top and
 * sides only, a [contentWidth]-wide inner column, a centred handwritten caption, an
 * optional washi tape strip and a slight rotation. Like CSS transforms, rotation is
 * visual only and doesn't change layout. Outer width = contentWidth + 2×framePadding + 2 dp.
 *
 * @param photo the picture area; give it its own size (e.g. 90×86 on Home).
 * @param captionContent replaces the plain [caption] text (e.g. an editable intention).
 */
@Composable
fun PolaroidCard(
    contentWidth: Dp,
    modifier: Modifier = Modifier,
    caption: String = "",
    framePadding: Dp = 10.dp,
    rotationDegrees: Float = 0f,
    tape: TapeSpec? = null,
    paperColor: Color = FocusColors.PolaroidPaper,
    captionStyle: TextStyle = FocusType.HandCaption,
    captionPadding: PaddingValues = PaddingValues(top = 6.dp, bottom = 8.dp),
    captionContent: (@Composable () -> Unit)? = null,
    photo: @Composable () -> Unit,
) {
    Box(modifier.rotate(rotationDegrees)) {
        Column(
            modifier = Modifier
                .background(paperColor)
                .border(1.dp, FocusColors.Border)
                .padding(1.dp) // keep content inside the 1 dp border (CSS content-box)
                .padding(start = framePadding, end = framePadding, top = framePadding),
        ) {
            Box(Modifier.width(contentWidth)) { photo() }
            Box(Modifier.width(contentWidth).padding(captionPadding), contentAlignment = Alignment.Center) {
                if (captionContent != null) {
                    captionContent()
                } else {
                    Text(
                        text = caption,
                        style = captionStyle,
                        color = FocusColors.Ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (tape != null) {
            Box(
                Modifier
                    .offset(x = tape.left + 1.dp, y = tape.top + 1.dp) // +1: CSS offsets start inside the border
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

@Preview(widthDp = 390)
@Composable
private fun PolaroidCardPreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
        // Home "today's pages"
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            PolaroidCard(
                contentWidth = 102.dp, caption = "chem · 2h 10m", framePadding = 6.dp, rotationDegrees = -3f,
                tape = TapeSpec.small(FocusColors.Butter, 30.dp, 4f), captionStyle = FocusType.HandCaptionSmall,
                captionPadding = PaddingValues(top = 3.dp, bottom = 4.dp),
            ) { PhotoPlaceholder(Modifier.size(90.dp, 86.dp)) }
            PolaroidCard(
                contentWidth = 102.dp, caption = "dsa · 1h 25m", framePadding = 6.dp, rotationDegrees = 2f,
                tape = TapeSpec.small(FocusColors.Blush, 28.dp, -5f), captionStyle = FocusType.HandCaptionSmall,
                captionPadding = PaddingValues(top = 3.dp, bottom = 4.dp), modifier = Modifier.padding(top = 6.dp),
            ) { PhotoPlaceholder(Modifier.size(90.dp, 86.dp)) }
        }
        // Setup camera preview
        PolaroidCard(
            contentWidth = 300.dp, caption = "frame your desk, then breathe", rotationDegrees = -1f,
            tape = TapeSpec.large(FocusColors.SageLight, 120.dp, -3f),
        ) { PhotoPlaceholder(Modifier.fillMaxWidth().height(230.dp), "camera preview") }
        // Recap, blush frame
        PolaroidCard(
            contentWidth = 268.dp, caption = "organic chem, finally", rotationDegrees = 1.5f,
            tape = TapeSpec.large(FocusColors.Blush, 104.dp, 4f), paperColor = FocusColors.Blush,
            captionStyle = FocusType.HandCaptionLarge, captionPadding = PaddingValues(top = 6.dp, bottom = 10.dp),
        ) { PhotoPlaceholder(Modifier.fillMaxWidth().height(270.dp), "time-lapse frame") }
    }
}
