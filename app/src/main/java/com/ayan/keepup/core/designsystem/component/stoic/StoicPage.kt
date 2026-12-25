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
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces

/**
 * The Momentum page (README 3.4): [StoicColors.Background], the sage glow from the top left
 * corner and the fine grain over it. Put it on a page's outermost layout, which fills the window:
 * then it shows behind the status bar and stands still while the content scrolls. Pages that
 * sit on it never paint a background of their own.
 */
fun Modifier.stoicPage(): Modifier = this then StoicPageElement

/** Grain tile size: the 320 px picture is drawn 160 dp wide, as the designs do. */
private val GRAIN_TILE = 160.dp

private object StoicPageElement : ModifierNodeElement<StoicPageNode>() {
    override fun create() = StoicPageNode()
    override fun update(node: StoicPageNode) = Unit
    override fun hashCode() = 1
    override fun equals(other: Any?) = other === this
    override fun InspectorInfo.inspectableProperties() { name = "stoicPage" }
}

private class StoicPageNode : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    // Kept until the size or density changes, so a scroll or an animation redraws without new objects.
    private var cachedSize = Size.Unspecified
    private var cachedDensity = 0f
    private var glow: Brush? = null
    private var grain: ShaderBrush? = null

    override fun ContentDrawScope.draw() {
        if (size != cachedSize || density != cachedDensity) {
            cachedSize = size
            cachedDensity = density
            // CSS "radial-gradient(150% 70% at 0% 0%)": an ellipse centred on the corner with radii
            // 150% of the width and 70% of the height. Drawn as a circle of the horizontal radius,
            // squeezed vertically.
            glow = Brush.radialGradient(
                *StoicSurfaces.PageGlow.toTypedArray(),
                center = Offset.Zero,
                radius = size.width * 1.5f,
            )
            grain = grainBrush(GRAIN_TILE.toPx())
        }
        drawRect(StoicColors.Background)
        val rx = size.width * 1.5f
        val ry = size.height * 0.7f
        if (rx > 0f && ry > 0f) {
            scale(scaleX = 1f, scaleY = ry / rx, pivot = Offset.Zero) {
                drawRect(glow!!, size = Size(size.width, size.height * rx / ry))
            }
        }
        grain?.let { drawRect(it, alpha = StoicSurfaces.GRAIN_ALPHA) }
        drawContent()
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
