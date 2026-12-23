package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/** One entry of the bottom bar. */
data class StoicNavItem(val label: String, val icon: ImageVector)

/** The five tabs of the Stoic bottom bar, in Figma's order. */
val StoicTabs = listOf(
    StoicNavItem("Progress", StoicIcons.NavProgress),
    StoicNavItem("Ranks", StoicIcons.NavRanks),
    StoicNavItem("Record", StoicIcons.NavRecord),
    StoicNavItem("Studio", StoicIcons.NavStudio),
    StoicNavItem("Profile", StoicIcons.NavProfile),
)

/**
 * Bottom bar (not floating any more): full width on #F8F8F2, 19 dp side padding and 10 dp
 * above. Five equal items 3 dp apart: 18 dp icon, 4 dp gap, 10 sp label. The selected item
 * sits in a #E8EEE4 box with radius 11 and a SemiBold #3E5846 label.
 * Below the items: the system navigation bar's own space, or 10 dp when there is none (no
 * nav bar, e.g. in previews). Adding both left an empty band above the system buttons
 * (owner, 23 Dec 2026), so the bar handles the inset itself: callers add none.
 */
@Composable
fun StoicNavBar(
    items: List<StoicNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(StoicColors.Background)
            // union = the larger of the two on each side, never the sum.
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 10.dp)))
            .padding(start = 19.dp, end = 19.dp, top = 10.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            val tint = if (selected) StoicColors.Primary else StoicColors.Muted
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(StoicShapes.Chip)
                    .background(if (selected) StoicColors.Tint else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(item.icon, contentDescription = null, tint = tint)
                Text(item.label, style = if (selected) StoicType.NavSelected else StoicType.Nav, color = tint)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun StoicNavBarPreview() = StoicPreview(padding = 0.dp) {
    var selected by remember { mutableIntStateOf(0) }
    StoicNavBar(StoicTabs, selected, { selected = it })
}
