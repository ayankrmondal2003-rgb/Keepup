package com.ayan.keepup.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.ayan.keepup.feature.circle.CircleScreen
import com.ayan.keepup.feature.home.HomeScreen
import com.ayan.keepup.feature.journal.JournalScreen
import com.ayan.keepup.feature.recap.RecapScreen
import com.ayan.keepup.feature.recording.RecordingScreen
import com.ayan.keepup.feature.settings.SettingsScreen
import com.ayan.keepup.feature.setup.SetupScreen
import kotlinx.serialization.Serializable

/*
 * Screens are "routes": small @Serializable classes. Navigation turns them into the
 * back stack and restores them after the process is recreated, and a route's fields
 * are the screen's arguments (type-checked, no string URLs).
 */
@Serializable object HomeRoute
@Serializable object JournalRoute
@Serializable object CircleRoute
@Serializable object SetupRoute
@Serializable data class RecordingRoute(val subject: String, val intention: String? = null)
@Serializable data class RecapRoute(val sessionId: Long)
@Serializable object SettingsRoute

@Composable
fun KeepupNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = HomeRoute) {
        composable<HomeRoute> {
            TabScaffold(KeepupTab.Home, navController::navigateToTab) { padding ->
                HomeScreen(
                    onStartSession = { navController.navigate(SetupRoute) },
                    onOpenJournal = { navController.navigateToTab(KeepupTab.Journal) },
                    onOpenCircle = { navController.navigateToTab(KeepupTab.Circle) },
                    onOpenSession = { id -> navController.navigate(RecapRoute(id)) },
                    contentPadding = padding,
                )
            }
        }
        composable<JournalRoute> {
            TabScaffold(KeepupTab.Journal, navController::navigateToTab) { padding ->
                JournalScreen(
                    contentPadding = padding,
                    onStartSession = { navController.navigate(SetupRoute) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                )
            }
        }
        composable<CircleRoute> {
            TabScaffold(KeepupTab.Circle, navController::navigateToTab) { padding ->
                CircleScreen(contentPadding = padding)
            }
        }
        composable<SetupRoute> {
            SetupScreen(
                onBack = { navController.popBackStackSafely() },
                onBegin = { request -> navController.navigate(RecordingRoute(request.subject, request.intention)) },
            )
        }
        composable<RecordingRoute> { entry ->
            val route = entry.toRoute<RecordingRoute>()
            RecordingScreen(
                subject = route.subject,
                intention = route.intention,
                // The recap replaces Set the mood and Recording, so Back from it goes Home.
                onFinished = { sessionId ->
                    navController.navigate(RecapRoute(sessionId)) { popUpTo(HomeRoute) }
                },
                onLeave = { navController.popBackStack(HomeRoute, inclusive = false) },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = { navController.popBackStackSafely() })
        }
        composable<RecapRoute> {
            // RecapViewModel reads sessionId from the route itself.
            RecapScreen(onLeave = { navController.popBackStack(HomeRoute, inclusive = false) })
        }
    }
}

/**
 * Switches tabs the usual Android way: Home stays at the bottom of the back stack (so
 * Back from Journal returns Home), re-tapping a tab doesn't stack copies, and each
 * tab keeps its scroll position.
 */
private fun NavHostController.navigateToTab(tab: KeepupTab) {
    val route: Any = when (tab) {
        KeepupTab.Home -> HomeRoute
        KeepupTab.Journal -> JournalRoute
        KeepupTab.Circle -> CircleRoute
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
