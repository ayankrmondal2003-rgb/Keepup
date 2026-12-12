package com.ayan.keepup.core.designsystem.component

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/** One destination in the [FloatingPillNavBar]. Active colours differ per tab (sage / lilac). */
data class NavBarItem(
    val label: String,
    val icon: ImageVector,
    val activeBackground: Color = FocusColors.SageLight,
    val activeContent: Color = FocusColors.SageInk,
    /** The HTML draws inactive Journal/Circle icons at 21 dp, Home at 20 dp. */
    val inactiveIconSize: Dp = 21.dp,
)

/**
 * Floating bottom bar from the mockups: a 64 dp cream pill with a hairline border.
 * The active tab is a 44 dp pastel pill with icon + label (Inter 13/600); the
 * others are 44 dp icon-only buttons in muted ink.
 *
 * Placement (12 dp from the sides, 14 dp from the bottom, above the system bar) is
 * up to the screen scaffold.
 */
@Composable
fun FloatingPillNavBar(
    items: List<NavBarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(FocusShapes.Pill)
            .background(FocusColors.Card)
            .border(1.dp, FocusColors.Border, FocusShapes.Pill)
            .padding(horizontal = 18.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(FocusShapes.Pill)
                    .background(if (selected) item.activeBackground else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
                    .semantics { if (!selected) contentDescription = item.label }
                    .animateContentSize()
                    .then(if (selected) Modifier.padding(horizontal = 14.dp) else Modifier.size(44.dp)),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = if (selected) item.activeContent else FocusColors.Muted,
                    modifier = Modifier.size(if (selected) 20.dp else item.inactiveIconSize),
                )
                if (selected) Text(item.label, style = FocusType.NavLabel, color = item.activeContent, maxLines = 1)
            }
        }
    }
}

/** The app's three tabs, with the colours from the mockups. */
val KeepupNavItems = listOf(
    NavBarItem("Home", FocusIcons.Home, inactiveIconSize = 20.dp),
    NavBarItem("Journal", FocusIcons.Journal),
    NavBarItem("Circle", FocusIcons.Circle, activeBackground = FocusColors.Lilac, activeContent = FocusColors.LilacInk),
)

@Preview(widthDp = 390)
@Composable
private fun FloatingPillNavBarPreview() = PreviewSurface {
    var selected by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FloatingPillNavBar(KeepupNavItems, selected, { selected = it })
        FloatingPillNavBar(KeepupNavItems, 1, {})
        FloatingPillNavBar(KeepupNavItems, 2, {})
        Box(Modifier.height(4.dp))
    }
}
