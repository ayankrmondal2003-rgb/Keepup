package com.ayan.keepup.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.FloatingPillNavBar
import com.ayan.keepup.core.designsystem.component.KeepupNavItems
import com.ayan.keepup.core.designsystem.theme.FocusColors

/** The three tabs, in nav-bar order. */
enum class KeepupTab { Home, Journal, Circle }

/**
 * Frame for the tab screens: the floating pill nav bar (64 dp tall, 12 dp from the
 * sides, 14 dp above the bottom, as in the mockups) over the screen's content.
 * [content] receives the bottom padding it needs to scroll clear of the bar.
 */
@Composable
fun TabScaffold(
    selected: KeepupTab,
    onSelect: (KeepupTab) -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(FocusColors.Background)) {
        val systemNavBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        content(PaddingValues(bottom = 64.dp + 14.dp + 16.dp + systemNavBar))
        FloatingPillNavBar(
            items = KeepupNavItems,
            selectedIndex = selected.ordinal,
            onSelect = { onSelect(KeepupTab.entries[it]) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
        )
    }
}
