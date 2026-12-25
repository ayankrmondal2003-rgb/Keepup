package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.ayan.keepup.core.designsystem.component.SoftPressIndication
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicType
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

/** One entry of the bottom bar; [raised] = Record's round sage button in the middle. */
data class StoicNavItem(val label: String, val icon: ImageVector, val raised: Boolean = false)

/** The five tabs of the Stoic bottom bar, in order. */
val StoicTabs = listOf(
    StoicNavItem("Progress", StoicIcons.NavProgress),
    StoicNavItem("Ranks", StoicIcons.NavRanks),
    StoicNavItem("Record", StoicIcons.NavRecord, raised = true),
    StoicNavItem("Studio", StoicIcons.NavStudio),
    StoicNavItem("Profile", StoicIcons.NavProfile),
)

/**
 * Where the floating bar sits (README 8.7): [bottom] = 8 dp above the system buttons, or 16 dp from
 * the screen's edge when there are none (the bar handles the system inset itself, never both:
 * owner, 23 Dec 2026). Tab pages leave [pageSpace] free at the bottom; the page fades out over
 * [fadeHeight] (132 dp in the drawings, where the bar is 16 dp from the edge).
 */
@Immutable
data class TabBarSpace(val bottom: Dp, val pageSpace: Dp, val fadeHeight: Dp)

@Composable
fun rememberTabBarSpace(): TabBarSpace {
    val density = LocalDensity.current
    val inset = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val bottom = if (inset > 0.dp) inset + 8.dp else 16.dp
    return TabBarSpace(bottom = bottom, pageSpace = 106.dp + bottom, fadeHeight = 116.dp + bottom)
}

/** The room a tab page leaves free at the bottom for the floating bar (12 dp where there is no bar). */
val LocalTabBarSpace = compositionLocalOf { 12.dp }

private val BarHeight = 66.dp
private val RaisedCellWidth = 72.dp
/** How far Record's round button stands above the bar. */
private val Overhang = 20.dp

/**
 * The bottom bar (README 6): a floating glass pill, 66 tall, 16 from the sides, 5 dp inside.
 * Icons 22, labels 12; the selected tab sits in a soft white pill with a sage icon and label.
 * Record is a 58 dp round sage button raised 25 dp above its cell, with a dark ring and a glow.
 * [bottom] is the distance to the screen's bottom edge (see [rememberTabBarSpace]). A newly picked
 * tab's highlight slides over from the last one in 250 ms (README 9); the app draws one bar over all
 * the tab pages, so it stays still while they change.
 */
@Composable
fun StoicNavBar(
    items: List<StoicNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    bottom: Dp = rememberTabBarSpace().bottom,
) {
    val pill = CircleShape
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = bottom)
            .height(BarHeight + Overhang),
    ) {
        // The glass: a fill from the top, a white top line and ring, a deep shadow under it.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(BarHeight)
                .dropShadow(pill, Shadow(radius = 36.dp, color = StoicSurfaces.NavBarShadow, offset = DpOffset(0.dp, 16.dp)))
                .background(Brush.verticalGradient(listOf(StoicSurfaces.NavBarTop, StoicSurfaces.NavBarBottom)), pill)
                .innerShadow(pill, Shadow(radius = 0.dp, color = StoicSurfaces.NavBarEdge, offset = DpOffset(0.dp, 1.dp)))
                .border(1.dp, StoicSurfaces.NavBarRing, pill),
        )
        // The newest bar claims the highlight; this page's bar and the one fading out both follow it.
        val position = remember { Animatable(selectedIndex.toFloat()) }
        val target = selectedIndex
        val spec = slideSpec<Float>()
        // A new target while it slides: it glides on from where it is now (the Animatable keeps its value).
        LaunchedEffect(target) { position.animateTo(target.toFloat(), spec) }
        BoxWithConstraints(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(BarHeight)
                .padding(5.dp),
        ) {
            val plain = items.count { !it.raised }.coerceAtLeast(1)
            val cell = (maxWidth - RaisedCellWidth * items.count { it.raised }) / plain
            val widths = items.map { if (it.raised) RaisedCellWidth else cell }
            val centres = widths.indices.map { i -> widths.take(i).fold(0.dp) { sum, w -> sum + w } + widths[i] / 2 }
            if (items.getOrNull(target)?.raised == false) {
                Box(
                    Modifier
                        .offset {
                            val p = position.value.coerceIn(0f, items.lastIndex.toFloat())
                            val low = floor(p).toInt()
                            val high = ceil(p).toInt()
                            val centre = lerp(centres[low], centres[high], p - low)
                            IntOffset((centre - cell / 2).roundToPx(), 0)
                        }
                        .width(cell)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(SelectedItem)
                        .innerShadow(CircleShape, Shadow(radius = 0.dp, color = StoicSurfaces.NavSelectedEdge, offset = DpOffset(0.dp, 1.dp))),
                )
            }
            Row(Modifier.fillMaxSize().selectableGroup()) {
                items.forEachIndexed { index, item ->
                    if (item.raised) {
                        RaisedCell(item.label, onClick = { onSelect(index) }, Modifier.width(RaisedCellWidth).fillMaxHeight())
                    } else {
                        NavCell(item, selected = index == target, onClick = { onSelect(index) }, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
        // Record's button sits over the middle cell (two equal cells on each side keep it centred).
        val raised = items.indexOfFirst { it.raised }
        if (raised >= 0) RaisedButton(onClick = { onSelect(raised) }, Modifier.align(Alignment.TopCenter))
    }
}

/** The selected item: a pill from white 17% at the top to 7.5% (dark look), with a white 20% line on top. */
private val SelectedItem: Brush
    @Composable @ReadOnlyComposable get() = Brush.verticalGradient(listOf(StoicSurfaces.NavSelectedTop, StoicSurfaces.NavSelectedBottom))

/** One tab: icon and label. The highlight behind the selected one is drawn by the bar, so it can slide. */
@Composable
private fun NavCell(item: StoicNavItem, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    // Read only by the icon and while drawing the label: the colour change never rebuilds the cell.
    val tint = animateColorAsState(if (selected) StoicColors.Accent else StoicColors.OnGlass, slideSpec(), label = "nav tint")
    Column(
        modifier
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        NavIcon(item.icon, tint)
        FitText(item.label, style = if (selected) StoicType.NavSelected else StoicType.Nav, color = { tint.value })
    }
}

/** The cell's icon: the only part that is rebuilt while its colour changes. */
@Composable
private fun NavIcon(icon: ImageVector, tint: State<Color>) {
    Icon(icon, contentDescription = null, tint = tint.value)
}

/** Record's cell: only its label, at the bottom; the whole cell opens Record (TalkBack reads it). */
@Composable
private fun RaisedCell(label: String, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier.clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Text(label, style = StoicType.NavSelected, color = StoicColors.Ink, modifier = Modifier.padding(bottom = 7.dp))
    }
}

/**
 * The round sage Record button: a radial light from 42% of its height, a white ring, a 5 dp dark
 * halo over the bar and a sage glow; a camera inside. TalkBack uses the cell under it.
 */
@Composable
private fun RaisedButton(onClick: () -> Unit, modifier: Modifier) {
    val roundSage = StoicSurfaces.RoundSage
    Box(
        modifier
            .size(58.dp)
            .dropShadow(CircleShape, Shadow(radius = 28.dp, color = StoicSurfaces.RoundSageGlow, offset = DpOffset(0.dp, 8.dp)))
            .dropShadow(CircleShape, Shadow(radius = 0.dp, color = StoicSurfaces.RoundSageHalo, spread = 5.dp))
            .clip(CircleShape)
            .drawBehind {
                val centre = Offset(size.width / 2f, size.height * 0.42f)
                // CSS's circle reaches the farthest corner.
                val radius = hypot(size.width / 2f, size.height * 0.58f)
                drawRect(Brush.radialGradient(*roundSage.toTypedArray(), center = centre, radius = radius))
            }
            .border(1.dp, StoicSurfaces.RoundSageRing, CircleShape)
            .clickable(interactionSource = null, indication = SoftPressIndication.OnLight, onClick = onClick)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        // The owner's choice (24 Dec 2026): a camera instead of the drawing's ring and dot.
        Icon(StoicIcons.RecordCamera, contentDescription = null, tint = StoicColors.OnPrimary)
    }
}

@Preview(widthDp = 390, heightDp = 140)
@Composable
private fun StoicNavBarPreview() = StoicPreview(padding = 0.dp) {
    var selected by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxWidth().height(140.dp)) {
        StoicNavBar(StoicTabs, selected, { selected = it }, Modifier.align(Alignment.BottomCenter), bottom = 16.dp)
    }
}
