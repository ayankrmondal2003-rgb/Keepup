package com.ayan.keepup.core.designsystem.component.stoic

import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.LocalStoicColors
import com.ayan.keepup.core.designsystem.theme.LocalStoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicColorSet
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSurfaceSet
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces

/**
 * The Momentum page (README 3.4): [StoicColors.Background], the sage glow from the top left
 * corner and the fine grain over it. Put it on a page's outermost layout, which fills the window:
 * then it shows behind the status bar and stands still while the content scrolls. Pages that
 * sit on it never paint a background of their own.
 */
fun Modifier.stoicPage(glow: PageGlow = PageGlow.Corner): Modifier = this then StoicPageElement(glow)

/**
 * Where the page's light sits (CSS "radial-gradient(rx ry at cx cy)": radii as shares of the
 * width and height, the centre as shares of the size).
 */
enum class PageGlow(val stops: (StoicSurfaceSet) -> List<Pair<Float, Color>>, val radiusX: Float, val radiusY: Float, val centreX: Float, val centreY: Float) {
    /** Every page: the top left corner, 150% × 70%. */
    Corner({ it.PageGlow }, 1.5f, 0.7f, 0f, 0f),
    /** First launch and sign-in (06b): the corner, 120% × 60%. */
    FirstLaunch({ it.FirstLaunchGlow }, 1.2f, 0.6f, 0f, 0f),
    /** The splash (06): the middle, 110% × 62%. */
    Centre({ it.SplashGlow }, 1.1f, 0.62f, 0.5f, 0.5f),
}

/** Grain tile size: the 320 px picture is drawn 160 dp wide, as the designs do. */
private val GRAIN_TILE = 160.dp

private data class StoicPageElement(val glow: PageGlow) : ModifierNodeElement<StoicPageNode>() {
    override fun create() = StoicPageNode(glow)
    override fun update(node: StoicPageNode) = node.update(glow)
    override fun InspectorInfo.inspectableProperties() { name = "stoicPage"; properties["glow"] = glow }
}

private class StoicPageNode(private var glowKind: PageGlow) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    // The background never changes while the page is shown, so it is drawn once into its own
    // layer, which Android keeps as a picture: every later frame (a scroll, an animation, a
    // screen change) only puts that picture on the screen instead of drawing the full-screen
    // glow and grain again (M9: that took about a quarter of each frame's graphics time).
    private var layer: GraphicsLayer? = null
    private var recordedSize = IntSize.Zero
    private var recordedDensity = 0f
    private var recordedKind: PageGlow? = null
    private var recordedColors: StoicColorSet? = null
    private var recordedSurfaces: StoicSurfaceSet? = null

    fun update(kind: PageGlow) {
        if (kind == glowKind) return
        glowKind = kind
        invalidateDraw()
    }

    override fun onDetach() {
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
        recordedKind = null
        recordedColors = null
        recordedSurfaces = null
    }

    override fun ContentDrawScope.draw() {
        val pageLayer = layer ?: requireGraphicsContext().createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            layer = it
        }
        val pixels = size.toIntSize()
        // The look in use (light Momentum): switching Appearance draws the page again in the other set.
        val colors = currentValueOf(LocalStoicColors)
        val surfaces = currentValueOf(LocalStoicSurfaces)
        if (pixels != recordedSize || density != recordedDensity || glowKind != recordedKind ||
            colors !== recordedColors || surfaces !== recordedSurfaces
        ) {
            recordedSize = pixels
            recordedDensity = density
            recordedKind = glowKind
            recordedColors = colors
            recordedSurfaces = surfaces
            pageLayer.record(this, layoutDirection, pixels) { drawBackground(glowKind, colors, surfaces) }
        }
        drawLayer(pageLayer)
        drawContent()
    }

    private fun DrawScope.drawBackground(kind: PageGlow, colors: StoicColorSet, surfaces: StoicSurfaceSet) {
        drawRect(colors.Background)
        val centre = Offset(size.width * kind.centreX, size.height * kind.centreY)
        val rx = size.width * kind.radiusX
        val ry = size.height * kind.radiusY
        if (rx > 0f && ry > 0f) {
            // A CSS ellipse gradient: drawn as a circle of the horizontal radius, squeezed vertically.
            val glow = Brush.radialGradient(*kind.stops(surfaces).toTypedArray(), center = centre, radius = rx)
            val squeeze = ry / rx
            scale(scaleX = 1f, scaleY = squeeze, pivot = centre) {
                // The rectangle that the squeeze maps onto the whole page.
                drawRect(glow, topLeft = Offset(0f, centre.y - centre.y / squeeze), size = Size(size.width, size.height / squeeze))
            }
        }
        grainBrush(GRAIN_TILE.toPx())?.let { drawRect(it, alpha = surfaces.GrainAlpha) }
    }

    /** The grain picture repeated across the page, scaled to [tilePx] per tile. */
    private fun grainBrush(tilePx: Float): ShaderBrush? {
        val bitmap = grainBitmap ?: run {
            val resources = currentValueOf(LocalContext).resources
            val options = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeResource(resources, R.drawable.page_grain, options)?.asImageBitmap()
        }?.also { grainBitmap = it } ?: return null
        val shader = ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated)
        shader.setLocalMatrix(Matrix().apply { setScale(tilePx / bitmap.width, tilePx / bitmap.height) })
        return ShaderBrush(shader)
    }

    private companion object {
        /** Decoded once for the whole app (20 kB file, 400 kB in memory). */
        var grainBitmap: androidx.compose.ui.graphics.ImageBitmap? = null
    }
}

/**
 * The scrolling body of a tab screen: below the status bar, 16 dp top and 20 dp side padding,
 * sections [spacing] apart. The tab scaffold draws the page ([stoicPage]) and the bottom bar,
 * so this has no background: the page scrolls below the status bar (owner, R7b) and the glow
 * shows behind it.
 */
@Composable
fun StoicTabPage(
    modifier: Modifier = Modifier,
    spacing: Dp = 13.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StoicSpacing.ScreenHorizontal)
            // The floating bottom bar's room (12 dp outside the tab scaffold).
            .padding(top = StoicSpacing.ScreenTop, bottom = LocalTabBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}
