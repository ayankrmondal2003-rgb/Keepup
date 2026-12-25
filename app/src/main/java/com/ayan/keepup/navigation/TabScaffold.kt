package com.ayan.keepup.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.ayan.keepup.core.designsystem.component.stoic.LocalTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.StoicNavBar
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabs
import com.ayan.keepup.core.designsystem.component.stoic.rememberTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.feature.alerts.AlertBannerHost

/**
 * The five tabs, in bottom-bar order. Record is special: it is not a tab page but opens
 * the full-screen camera on top (the Record screens have no bottom bar).
 */
enum class StoicTab { Progress, Ranks, Record, Studio, Profile }

/**
 * Frame for the tab pages (Momentum, README 8.7): the page fills the whole window on the glow
 * and the floating bar sits over it, with the page fading into the background under the bar.
 * Pages leave the bar's room free at the bottom ([LocalTabBarSpace]; [content] gets it as
 * padding too). News from the user's study groups slides in over the page as a banner (step 16).
 */
@Composable
fun TabScaffold(
    selected: StoicTab,
    onSelect: (StoicTab) -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val space = rememberTabBarSpace()
    Box(Modifier.fillMaxSize().stoicPage()) {
        CompositionLocalProvider(LocalTabBarSpace provides space.pageSpace) {
            content(PaddingValues(bottom = space.pageSpace))
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(space.fadeHeight)
                .background(Brush.verticalGradient(*StoicSurfaces.NavFade.toTypedArray())),
        )
        StoicNavBar(
            items = StoicTabs,
            selectedIndex = selected.ordinal,
            onSelect = { onSelect(StoicTab.entries[it]) },
            modifier = Modifier.align(Alignment.BottomCenter),
            bottom = space.bottom,
        )
        AlertBannerHost(onRanks = selected == StoicTab.Ranks, onOpenRanks = { onSelect(StoicTab.Ranks) })
    }
}
