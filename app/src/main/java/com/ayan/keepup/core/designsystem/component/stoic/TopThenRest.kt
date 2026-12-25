package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * [top], then [rest] under it, together at least [minHeight] tall: the rest grows to reach the
 * bottom of the screen when there is little to show, and is as long as it needs otherwise (a
 * large system font, a short phone). Put it in a scrolling column; a weight instead would fix the
 * rest to the room left on screen and squeeze or cut its content. Used by Progress (its raised
 * lower half) and the sign-in page (its sheet).
 */
@Composable
fun TopThenRest(minHeight: Dp, top: @Composable () -> Unit, rest: @Composable () -> Unit) {
    Layout(contents = listOf(top, rest)) { (topParts, restParts), constraints ->
        val width = constraints.maxWidth
        val upper = topParts.first().measure(Constraints(minWidth = width, maxWidth = width))
        val restMin = (minHeight.roundToPx() - upper.height).coerceAtLeast(0)
        val lower = restParts.first().measure(Constraints(minWidth = width, maxWidth = width, minHeight = restMin))
        layout(width, upper.height + lower.height) {
            upper.place(0, 0)
            lower.place(0, upper.height)
        }
    }
}
