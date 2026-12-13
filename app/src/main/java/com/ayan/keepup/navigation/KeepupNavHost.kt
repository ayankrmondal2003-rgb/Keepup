package com.ayan.keepup.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.ayan.keepup.core.designsystem.showcase.DesignShowcase
import com.ayan.keepup.feature.recording.RecordingPlaceholderScreen
import com.ayan.keepup.feature.setup.SetupScreen
import kotlinx.serialization.Serializable

/*
 * Screens are "routes": small @Serializable classes. Navigation turns them into the
 * back stack and restores them after the process is recreated, and a route's fields
 * are the screen's arguments (type-checked, no string URLs).
 */
@Serializable object HomeRoute
@Serializable object SetupRoute
@Serializable data class RecordingRoute(val subject: String, val intention: String? = null)

@Composable
fun KeepupNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = HomeRoute) {
        composable<HomeRoute> {
            // Temporary: the showcase stands in for Home until the real Home screen.
            DesignShowcase(onStartSession = { navController.navigate(SetupRoute) })
        }
        composable<SetupRoute> {
            SetupScreen(
                onBack = { navController.popBackStackSafely() },
                onBegin = { request -> navController.navigate(RecordingRoute(request.subject, request.intention)) },
            )
        }
        composable<RecordingRoute> { entry ->
            val route = entry.toRoute<RecordingRoute>()
            RecordingPlaceholderScreen(
                subject = route.subject,
                intention = route.intention,
                onDone = { navController.popBackStackSafely() },
            )
        }
    }
}

/** Ignores a second quick tap on Back that would otherwise pop the last screen and leave a blank app. */
private fun NavHostController.popBackStackSafely() {
    if (previousBackStackEntry != null) popBackStack()
}
