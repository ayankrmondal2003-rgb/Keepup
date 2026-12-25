package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSurfaceSet
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * The Momentum surfaces (README 3.4) as modifiers, so every shared part draws them the same way.
 * CSS "inset" box shadows become innerShadow, outer glows dropShadow (no live blur anywhere).
 * They read the colour set where they are applied (light Momentum L1), so they are composable.
 */

/**
 * CSS `linear-gradient(<angle>deg, …)` for a box of [size]: 0° points up, 90° to the right. Like
 * CSS, the gradient line is just long enough that the corners get the first and last colour.
 */
fun cssLinearGradient(stops: List<Pair<Float, Color>>, angleDegrees: Float, size: Size): Brush {
    val radians = Math.toRadians(angleDegrees.toDouble())
    val direction = Offset(sin(radians).toFloat(), -cos(radians).toFloat())
    val half = (abs(size.width * direction.x) + abs(size.height * direction.y)) / 2f
    val centre = Offset(size.width / 2f, size.height / 2f)
    return Brush.linearGradient(
        *stops.toTypedArray(),
        start = centre - direction * half,
        end = centre + direction * half,
    )
}

/** Where the specks sit in a tinted card's top 56 dp: x in % of the width, y in dp, alpha (kit `specks`). */
private val Specks = listOf(
    Triple(5f, 14f, .7f), Triple(9f, 38f, .45f), Triple(16f, 20f, .5f), Triple(23f, 48f, .35f),
    Triple(33f, 12f, .5f), Triple(47f, 30f, .35f), Triple(58f, 16f, .6f), Triple(66f, 42f, .4f),
    Triple(74f, 14f, .55f), Triple(83f, 34f, .6f), Triple(91f, 18f, .5f), Triple(96f, 46f, .35f),
)

/**
 * A card: [StoicColors.Surface] with a 1 dp ring ([StoicColors.Border], or [StoicColors.Rim] with
 * [rim], or [ring]). [tinted] adds the sage light from the top, the light top edge and the specks
 * (hero cards: Today, Focus time, the group, the profile).
 */
@Composable
@ReadOnlyComposable
fun Modifier.stoicCard(shape: Shape, tinted: Boolean = false, rim: Boolean = false, ring: Color? = null): Modifier {
    val surfaces = StoicSurfaces.current
    return this
        .clip(shape)
        .background(StoicColors.Surface)
        .then(if (tinted) Modifier.drawBehind { drawTint(surfaces) } else Modifier)
        .border(1.dp, ring ?: if (rim) StoicColors.Rim else StoicColors.Border, shape)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTint(surfaces: StoicSurfaceSet) {
    drawRect(Brush.verticalGradient(*surfaces.TintedCard.toTypedArray(), startY = 0f, endY = size.height))
    // The light line on the top edge, fading out 16% from each side.
    val left = size.width * 0.16f
    val right = size.width * 0.84f
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Transparent, 0.5f to surfaces.CardEdge, 1f to Color.Transparent,
            startX = left, endX = right,
        ),
        topLeft = Offset(left, 0f),
        size = Size(right - left, 1.dp.toPx()),
    )
    drawSpecks(surfaces.Speck)
}

/** The specks (none in the light look: its [StoicSurfaceSet.Speck] is clear, light README 1). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSpecks(speck: Color) {
    if (speck.alpha == 0f) return
    Specks.forEach { (x, y, alpha) ->
        drawCircle(speck.copy(alpha = speck.alpha * alpha), radius = 1.dp.toPx(), center = Offset(size.width * x / 100f, y.dp.toPx()))
    }
}

/** The pale card (Ready to focus, the journey): a light sage gradient at [angleDegrees]. */
@Composable
@ReadOnlyComposable
fun Modifier.paleCard(shape: Shape, angleDegrees: Float = 103f): Modifier {
    val surfaces = StoicSurfaces.current
    val stops = surfaces.PaleCard
    return this
        .clip(shape)
        .drawBehind { drawRect(cssLinearGradient(stops, angleDegrees, size)) }
}

/** The sage fill of a main button: 100° gradient, a white line on the top edge and, with [glow], a soft glow. */
@Composable
@ReadOnlyComposable
fun Modifier.sageFill(shape: Shape, glow: Boolean = true): Modifier {
    val surfaces = StoicSurfaces.current
    val stops = StoicSurfaces.SageButton
    return this
        .then(
            if (glow) {
                Modifier.dropShadow(shape, Shadow(radius = 26.dp, color = surfaces.SageButtonGlow, offset = DpOffset(0.dp, 8.dp)))
            } else {
                Modifier
            },
        )
        .clip(shape)
        .drawBehind { drawRect(cssLinearGradient(stops, 100f, size)) }
        .innerShadow(shape, Shadow(radius = 0.dp, color = StoicSurfaces.SageButtonEdge, offset = DpOffset(0.dp, 1.dp)))
}

/** A dark raised fill: "Skip", "Not now", "Invite" ([StoicColors.Raised] with a white 7% ring). */
@Composable
@ReadOnlyComposable
fun Modifier.raisedFill(shape: Shape): Modifier =
    this
        .clip(shape)
        .background(StoicColors.Raised)
        .border(1.dp, StoicColors.RaisedRing, shape)

/** An unselected tab or chip: dark see-through, a faint ring and a shade inside the top. */
@Composable
@ReadOnlyComposable
fun Modifier.tabFill(shape: Shape): Modifier =
    this
        .clip(shape)
        .background(StoicSurfaces.TabFill)
        .innerShadow(shape, Shadow(radius = 12.dp, color = StoicSurfaces.TabShade, offset = DpOffset(0.dp, 5.dp)))
        .border(1.dp, StoicSurfaces.TabRing, shape)

/** A bottom sheet or dialog: the green-black ramp over its first 300 dp and a light line on top. */
@Composable
@ReadOnlyComposable
fun Modifier.sheetSurface(shape: Shape): Modifier {
    val surfaces = StoicSurfaces.current
    return this
        .clip(shape)
        .drawBehind {
            drawRect(
                Brush.verticalGradient(
                    0f to surfaces.SheetTop,
                    0.5f to surfaces.SheetMiddle,
                    1f to surfaces.SheetBottom,
                    startY = 0f,
                    endY = StoicSurfaces.SHEET_RAMP_DP.dp.toPx(),
                ),
            )
        }
        .innerShadow(shape, Shadow(radius = 0.dp, color = surfaces.SheetEdge, offset = DpOffset(0.dp, 1.dp)))
}

/**
 * The round sage fill (Start, Stop, the celebration's star): light from [centreY] of the height,
 * as CSS's circle reaching the farthest corner.
 */
@Composable
@ReadOnlyComposable
fun Modifier.roundSage(centreY: Float): Modifier {
    val surfaces = StoicSurfaces.current
    val stops = surfaces.RoundSage
    return drawBehind {
    val centre = Offset(size.width / 2f, size.height * centreY)
    val radius = hypot(size.width / 2f, size.height * (1f - centreY))
    drawCircle(Brush.radialGradient(*stops.toTypedArray(), center = centre, radius = radius))
    }
}

/**
 * The celebration dialog (drawing 04f): a radial light at its top (90% × 60% of it) over a dark
 * green, a light line on the top edge 14% in from each side, the specks and a faint rim.
 */
@Composable
@ReadOnlyComposable
fun Modifier.celebrationSurface(shape: Shape): Modifier {
    val surfaces = StoicSurfaces.current
    return this
        .clip(shape)
        .background(surfaces.CelebrationBase)
        .drawBehind {
            // An ellipse: a circular gradient scaled to 90% of the width and 60% of the height.
            val rx = size.width * 0.9f
            val ry = size.height * 0.6f
            scale(1f, ry / rx, pivot = Offset(size.width / 2f, 0f)) {
                drawRect(
                    Brush.radialGradient(*surfaces.CelebrationLight.toTypedArray(), center = Offset(size.width / 2f, 0f), radius = rx),
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, size.height * rx / ry),
                )
            }
            val left = size.width * 0.14f
            val right = size.width * 0.86f
            drawRect(
                Brush.horizontalGradient(0f to Color.Transparent, 0.5f to surfaces.CelebrationEdge, 1f to Color.Transparent, startX = left, endX = right),
                topLeft = Offset(left, 0f),
                size = Size(right - left, 1.dp.toPx()),
            )
            drawSpecks(surfaces.Speck)
        }
        .border(1.dp, StoicColors.Rim, shape)
}

/** Glass on a page (the streak pill, the logo button): see-through dark, a light ring, a shade inside the top. */
@Composable
@ReadOnlyComposable
fun Modifier.glassFill(shape: Shape): Modifier =
    this
        .clip(shape)
        .background(StoicSurfaces.Glass)
        .innerShadow(shape, Shadow(radius = 14.dp, color = StoicSurfaces.GlassShade, offset = DpOffset(0.dp, 6.dp)))
        .border(1.dp, StoicSurfaces.GlassRing, shape)

/**
 * A 1 dp dashed outline (days still to come, months without focus): drawn inside the bounds with
 * [cornerRadius], or fully round when it is null.
 */
fun Modifier.dashedOutline(color: Color, cornerRadius: Dp? = null): Modifier =
    drawBehind {
        val stroke = 1.dp.toPx()
        val radius = (cornerRadius?.toPx() ?: (size.minDimension / 2f)) - stroke / 2f
        drawRoundRect(
            color = color,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(radius.coerceAtLeast(0f)),
            style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
        )
    }
