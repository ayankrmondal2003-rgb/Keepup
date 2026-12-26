package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors

/**
 * The sage dot with its soft ring: someone is focusing now (Ranks' group card, sign-in's sample
 * card). The ring breathes (README 9): it swells from 2 to 4 dp and back every 1.8 s; with
 * Android's animations off it stays at the drawn 4 dp ([rememberBreath]).
 */
@Composable
fun LiveDot(modifier: Modifier = Modifier) {
    val colors = StoicColors.current
    val breath = rememberBreath()
    Box(
        modifier
            .size(8.dp)
            // Its own layer: each breath redraws only the dot, not the whole page.
            .graphicsLayer()
            .drawBehind {
                val b = breath.value
                drawCircle(colors.LiveDotRing, radius = size.minDimension / 2 + (2f + 2f * b).dp.toPx(), alpha = 0.6f + 0.4f * b)
                drawCircle(colors.LiveDot)
            },
    )
}
