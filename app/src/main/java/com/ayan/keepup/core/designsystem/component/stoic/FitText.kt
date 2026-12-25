package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/**
 * One line of text that gets smaller instead of being cut when it doesn't fit its width: a
 * label in a tab, a button or a tile with a large system font (README 8.13). It shrinks down to
 * [minScale] of [style]'s size; only past that does it end in "…". At the normal font size it
 * looks exactly like a plain [Text].
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minScale: Float = 0.7f,
    textAlign: TextAlign? = null,
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        autoSize = TextAutoSize.StepBased(
            minFontSize = style.fontSize * minScale,
            maxFontSize = style.fontSize,
            stepSize = 0.5.sp,
        ),
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = style,
    )
}

/**
 * [FitText] whose colour is read while drawing ([color] is asked each frame): a colour that
 * animates then redraws the text without rebuilding or measuring it again (the bar's labels).
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: ColorProducer,
    modifier: Modifier = Modifier,
    minScale: Float = 0.7f,
) {
    val autoSize = remember(style.fontSize, minScale) {
        TextAutoSize.StepBased(minFontSize = style.fontSize * minScale, maxFontSize = style.fontSize, stepSize = 0.5.sp)
    }
    BasicText(text, modifier = modifier, style = style, overflow = TextOverflow.Ellipsis, maxLines = 1, color = color, autoSize = autoSize)
}
