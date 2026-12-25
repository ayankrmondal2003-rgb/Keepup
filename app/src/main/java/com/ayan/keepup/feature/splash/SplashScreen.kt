package com.ayan.keepup.feature.splash

import com.ayan.keepup.core.designsystem.theme.UnscaledUi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.keepup.core.designsystem.component.stoic.PageGlow
import com.ayan.keepup.core.designsystem.component.stoic.StoicSymbol
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType

/** How long the splash stays before [SplashScreen] calls onFinished (Figma: "after delay 1.55 s"). */
const val SPLASH_DURATION_MS = 1_550

/** The reveal has finished moving by then (46 % of Figma's 2 s timeline = 0.92 s). */
const val SPLASH_SETTLED_MS = 950L

/** CSS "ease-out", which Figma's keyframes use. */
private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/** Figma's splash wordmark: Inter Medium 59.8 / 65, letter spacing −2.6 (Inter like every wordmark). */
private val SplashWordmark = StoicType.wordmark(59.8f).copy(lineHeight = 65.sp, letterSpacing = (-2.6).sp)

/**
 * "00 · Splash" (Momentum 06: today's logo and reveal, on the glow round the middle): the Stoic
 * symbol (108 dp box) over the wordmark, centred, with Figma's logo reveal. One clock runs from 0 to 1 over the 2 s Figma timeline and each element
 * reads its own keyframe window from it:
 * - symbol: opacity 0.42 → 1 over 0–31 %, scale 0.91 → 1 and 13 dp lower → in place over 0–39 %;
 * - wordmark: waits until 9 %, then opacity 0.17 → 1 and 9 dp lower → in place until 46 %.
 * Everything has settled after 0.92 s; [onFinished] is called after [SPLASH_DURATION_MS].
 */
@Composable
fun SplashScreen(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val clock = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        clock.animateTo(SPLASH_DURATION_MS / 2_000f, tween(SPLASH_DURATION_MS, easing = LinearEasing))
        finish()
    }
    // The splash keeps the drawings' own size whatever the interface scale (the logo never changes).
    UnscaledUi {
        val density = LocalDensity.current
        Column(
            modifier = modifier
                .fillMaxSize()
                .stoicPage(PageGlow.Centre)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            StoicSymbol(
                size = 108.dp,
                modifier = Modifier.graphicsLayer {
                    val t = clock.value
                    val scale = lerp(0.91f, 1f, window(t, 0f, 0.39f))
                    alpha = lerp(0.42f, 1f, window(t, 0f, 0.31f))
                    scaleX = scale
                    scaleY = scale
                    translationY = with(density) { lerp(13f, 0f, window(t, 0f, 0.39f)).dp.toPx() }
                },
            )
            Text(
                "Stoic",
                style = SplashWordmark,
                color = StoicColors.Logo,
                modifier = Modifier.graphicsLayer {
                    val p = window(clock.value, 0.09f, 0.46f)
                    alpha = lerp(0.17f, 1f, p)
                    translationY = with(density) { lerp(9f, 0f, p).dp.toPx() }
                },
            )
        }
    }
}

/** Eased progress (0..1) of a keyframe that runs from [start] to [end] of the timeline. */
private fun window(t: Float, start: Float, end: Float): Float =
    EaseOut.transform(((t - start) / (end - start)).coerceIn(0f, 1f))

private fun lerp(from: Float, to: Float, fraction: Float) = from + (to - from) * fraction

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun SplashPreview() = StoicTheme { SplashScreen(onFinished = {}) }
