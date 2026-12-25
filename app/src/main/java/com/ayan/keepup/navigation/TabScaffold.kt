package com.ayan.keepup.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
 * Frame for a tab page (Momentum, README 8.7): the page fills the whole window on the glow and
 * leaves the floating bar's room free at the bottom ([LocalTabBarSpace]; [content] gets it as
 * padding too). The bar itself is not part of the page: [TabChrome] draws it once over all the
 * tab pages, so it stays still while the pages change under it.
 */
@Composable
fun TabPage(content: @Composable (PaddingValues) -> Unit) {
    val space = rememberTabBarSpace()
    Box(Modifier.fillMaxSize().stoicPage()) {
        CompositionLocalProvider(LocalTabBarSpace provides space.pageSpace) {
            content(PaddingValues(bottom = space.pageSpace))
        }
    }
}

/**
 * What lies over the tab pages: the fade into the background under the bar, the floating bar, and
 * news from the user's study groups sliding in at the top as a banner (step 16). It fades away
 * while a pushed page or Record is open ([visible] false), keeping the selected tab for the way back.
 * The selected tab is read in here, so a tab change recomposes only the bar and the banner host.
 */
@Composable
fun TabChrome(visible: Boolean, tabs: TabState, onSelect: (StoicTab) -> Unit, modifier: Modifier = Modifier) {
    val selected = tabs.selected
    val space = rememberTabBarSpace()
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(CHROME_IN_MS)),
            exit = fadeOut(tween(CHROME_OUT_MS)),
        ) {
            Box(Modifier.fillMaxWidth()) {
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
            }
        }
        // Banners only over a tab page: leaving it counts the one on screen as shown.
        if (visible) AlertBannerHost(onRanks = selected == StoicTab.Ranks, onOpenRanks = { onSelect(StoicTab.Ranks) })
    }
}

private const val CHROME_IN_MS = 200
private const val CHROME_OUT_MS = 120
