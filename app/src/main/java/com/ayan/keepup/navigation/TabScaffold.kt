package com.ayan.keepup.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ayan.keepup.core.designsystem.component.stoic.StoicNavBar
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabs
import com.ayan.keepup.core.designsystem.theme.StoicColors

/**
 * The five tabs, in bottom-bar order. Record is special: it is not a tab page but opens
 * the full-screen camera on top (Figma's Record screens have no bottom bar).
 */
enum class StoicTab { Progress, Ranks, Record, Studio, Profile }

/**
 * Frame for the tab pages: the page fills the space above Figma's bottom bar (full width,
 * on the background, above the system navigation bar). [content] gets the padding it should
 * leave free; with the bar below the page that is none, but older pages still take it.
 */
@Composable
fun TabScaffold(
    selected: StoicTab,
    onSelect: (StoicTab) -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(StoicColors.Background)) {
        Box(Modifier.weight(1f).fillMaxWidth()) { content(PaddingValues()) }
        StoicNavBar(
            items = StoicTabs,
            selectedIndex = selected.ordinal,
            onSelect = { onSelect(StoicTab.entries[it]) },
            modifier = Modifier
                .background(StoicColors.Background)
                .navigationBarsPadding(),
        )
    }
}
