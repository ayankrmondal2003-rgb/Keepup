package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSpacing

/**
 * The scrolling body of a tab screen: below the status bar, 16 dp top and 26 dp side
 * padding, sections [spacing] apart (13 on Productivity, 17 on Leaderboard, 21 on Profile).
 * The bottom bar is drawn by the tab scaffold, below this page.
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
            .background(StoicColors.Background)
            // Status bar padding outside the scrolling part: the page scrolls below the status
            // bar, which keeps the plain background behind it (owner, R7b).
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StoicSpacing.ScreenHorizontal)
            .padding(top = StoicSpacing.ScreenTop, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}
