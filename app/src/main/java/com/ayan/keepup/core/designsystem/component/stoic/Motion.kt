package com.ayan.keepup.core.designsystem.component.stoic

import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Stable
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext


/*
 * Movement (README 9): tubes fill from the bottom once per visit, the selected tab and the bottom
 * bar's highlight slide, the live dot breathes. Nothing else moves; numbers never count up.
 * Everything here stands still when the phone's "Remove animations" is on.
 */
object StoicMotion {
    /** One tube's fill, from empty to its height. */
    const val TUBE_FILL_MS = 600

    /** Between one tube and the next. */
    const val TUBE_STAGGER_MS = 40

    /** The month's 31 thin bars share this much stagger in all, so the chart doesn't take 2 s. */
    const val BARS_STAGGER_TOTAL_MS = 240

    /** The selected tab's pill and the bottom bar's highlight. */
    const val SLIDE_MS = 250

    /** One breath of the live dot (in and out). */
    const val BREATH_MS = 1800
}

/**
 * False when Android's "Remove animations" is on (Settings → Accessibility; it sets the animator
 * duration scale to 0). Read once per screen: the setting rarely changes while a page is open.
 */
@Composable
fun animationsOn(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}

/** The slide for a selected tab or the bar's highlight: 250 ms, or a jump when animations are off. */
@Composable
fun <T> slideSpec(): AnimationSpec<T> = if (animationsOn()) tween(StoicMotion.SLIDE_MS, easing = FastOutSlowInEasing) else snap()

/**
 * How far each tube of a chart has filled (0..1), for [Modifier.riseInto]. The fill starts the
 * first time a third of the chart is on screen ([startWhenSeen]; pages scroll, so a chart further
 * down fills when it is scrolled to) and runs once: a new visit to the page starts it again, new
 * numbers on the same chart don't. [staggerMs] is the time between two tubes.
 */
class TubeGrowth internal constructor(
    private val clockMs: State<Float>,
    private val staggerMs: Float,
) {
    fun of(index: Int): Float {
        val t = ((clockMs.value - index * staggerMs) / StoicMotion.TUBE_FILL_MS).coerceIn(0f, 1f)
        return FastOutSlowInEasing.transform(t)
    }

    /** Whether a third of the chart is on screen now (set while laying out, read by the effect only). */
    internal val seen = mutableStateOf(false)
    /** The page visit the tubes last filled in. */
    internal var filledInVisit = -1

    /** Put on the chart: its tubes fill once it is seen (again on each visit of its tab page). */
    val startWhenSeen: Modifier = Modifier.onGloballyPositioned { c ->
        val height = c.size.height
        seen.value = height > 0 && c.boundsInWindow().height / height >= SEEN_FRACTION
    }
}

private const val SEEN_FRACTION = 0.3f

@Composable
fun rememberTubeGrowth(count: Int, staggerMs: Int = StoicMotion.TUBE_STAGGER_MS): TubeGrowth {
    val on = animationsOn()
    val total = StoicMotion.TUBE_FILL_MS + staggerMs * (count - 1).coerceAtLeast(0)
    // With "Remove animations" on, the tubes are full from the start.
    val clock = remember { Animatable(if (on) 0f else total.toFloat()) }
    val growth = remember(clock, staggerMs) { TubeGrowth(clock.asState(), staggerMs.toFloat()) }
    val page = LocalPage.current
    if (on) {
        // Reads the page's signals as state inside the effect, so a tab change never rebuilds the chart.
        LaunchedEffect(growth, page) {
            var fill: Job? = null
            snapshotFlow { Triple(page.visit.value, page.shown.value, growth.seen.value) }.collect { (visit, shown, seen) ->
                if (shown && seen && visit != growth.filledInVisit) {
                    growth.filledInVisit = visit
                    fill?.cancel()
                    fill = launch {
                        clock.snapTo(0f)
                        clock.animateTo(total.toFloat(), tween(total, easing = LinearEasing))
                    }
                }
            }
        }
    }
    return growth
}

/**
 * What a page knows about being on screen (a tab page kept built underneath another, TabPages):
 * [shown] while it is the open page; [visit] counts the times it was opened, so motion that plays
 * once per visit (the tubes) plays again. Outside the tab pages a page is always shown, visit 0.
 */
@Stable
class PageSignals(val shown: State<Boolean>, val visit: State<Int>)

val LocalPage = staticCompositionLocalOf { PageSignals(mutableStateOf(true), mutableIntStateOf(0)) }

/**
 * A tube's fill rising into its place from the bottom ([progress] 0 → 1): the fill keeps its full
 * size and slides up inside its own [shape], so its rounded top leads the way. Only drawing
 * changes on each frame: no new layout, and the fill's glows and shades are drawn once (Compose
 * keeps a shadow per exact size; a fill that grew in height made new ones on every frame, M9).
 * Put it before the fill's shadows and background. A glow outside the shape shows once it is full.
 */
fun Modifier.riseInto(shape: Shape, progress: () -> Float): Modifier =
    // Its own layer: each frame redraws only this tube, not the whole page around it.
    graphicsLayer().drawWithCache {
    val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    onDrawWithContent {
        val p = progress().coerceIn(0f, 1f)
        when {
            p >= 1f -> drawContent()
            p > 0f -> clipPath(outline) { translate(top = size.height * (1f - p)) { this@onDrawWithContent.drawContent() } }
        }
    }
}

/**
 * The live dot's breath: 0 → 1 → 0 every [StoicMotion.BREATH_MS]; stays at 1 (the drawn look) when
 * animations are off.
 */
@Composable
fun rememberBreath(): State<Float> {
    // Rests on a tab page that is not on screen, so it never keeps the app drawing in the background.
    if (!animationsOn() || !LocalPage.current.shown.value) return remember { mutableFloatStateOf(1f) }
    val transition = rememberInfiniteTransition(label = "breath")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(StoicMotion.BREATH_MS / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
}
