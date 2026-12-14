package com.ayan.keepup.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ayan.keepup.feature.journal.JournalScreen
import com.ayan.keepup.feature.profile.ProfileScreen
import com.ayan.keepup.feature.ranks.RanksScreen
import com.ayan.keepup.feature.record.RecordScreen
import com.ayan.keepup.feature.settings.SettingsScreen
import com.ayan.keepup.feature.studio.StudioScreen
import com.ayan.keepup.feature.studio.TimelapseStudioScreen
import kotlinx.serialization.Serializable

/*
 * Screens are "routes": small @Serializable classes. Navigation turns them into the
 * back stack and restores them after the process is recreated, and a route's fields
 * are the screen's arguments (type-checked, no string URLs).
 */
@Serializable object ProgressRoute
@Serializable object RanksRoute
@Serializable object StudioRoute
@Serializable object ProfileRoute
@Serializable object RecordRoute
/** The Time-lapse studio of one session (after Stop, or from the Studio tab). */
@Serializable data class TimelapseStudioRoute(val sessionId: Long)
@Serializable object SettingsRoute

/**
 * Progress is the first tab and the bottom of the back stack (Home is gone in the Stoic
 * design). Until R7 the Progress tab shows the Journal. Record is a full-screen camera
 * opened on top of the tab it was tapped from.
 */
@Composable
fun KeepupNavHost(navController: NavHostController = rememberNavController()) {
    val onSelectTab: (StoicTab) -> Unit = { tab -> navController.openTab(tab) }
    NavHost(navController = navController, startDestination = ProgressRoute) {
        composable<ProgressRoute> {
            TabScaffold(StoicTab.Progress, onSelectTab) { padding ->
                JournalScreen(
                    contentPadding = padding,
                    onStartSession = { navController.navigate(RecordRoute) { launchSingleTop = true } },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                )
            }
        }
        composable<RanksRoute> {
            TabScaffold(StoicTab.Ranks, onSelectTab) { RanksScreen() }
        }
        composable<StudioRoute> {
            TabScaffold(StoicTab.Studio, onSelectTab) {
                StudioScreen(onOpenSession = { id -> navController.navigate(TimelapseStudioRoute(id)) })
            }
        }
        composable<ProfileRoute> {
            TabScaffold(StoicTab.Profile, onSelectTab) {
                ProfileScreen(onOpenSettings = { navController.navigate(SettingsRoute) })
            }
        }
        composable<RecordRoute> {
            RecordScreen(
                // The studio replaces the Record screen, so Back from it returns to the tab
                // the session was started from.
                onFinished = { sessionId ->
                    navController.navigate(TimelapseStudioRoute(sessionId)) { popUpTo<RecordRoute> { inclusive = true } }
                },
                onLeave = { navController.popBackStack<RecordRoute>(inclusive = true) },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = { navController.popBackStackSafely() })
        }
        composable<TimelapseStudioRoute> {
            // TimelapseStudioViewModel reads sessionId from the route itself.
            TimelapseStudioScreen(onLeave = { navController.popBackStackSafely() })
        }
    }
}

/**
 * Opens a tab the usual Android way: Progress stays at the bottom of the back stack (so
 * Back from another tab returns to Progress), re-tapping a tab doesn't stack copies, and
 * each tab keeps its scroll position. Record instead opens the camera on top.
 */
private fun NavHostController.openTab(tab: StoicTab) {
    val route: Any = when (tab) {
        StoicTab.Progress -> ProgressRoute
        StoicTab.Ranks -> RanksRoute
        StoicTab.Studio -> StudioRoute
        StoicTab.Profile -> ProfileRoute
        StoicTab.Record -> {
            navigate(RecordRoute) { launchSingleTop = true }
            return
        }
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Ignores a second quick tap on Back that would otherwise pop the last screen and leave a blank app. */
private fun NavHostController.popBackStackSafely() {
    if (previousBackStackEntry != null) popBackStack()
}
