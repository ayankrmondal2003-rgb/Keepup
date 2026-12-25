package com.ayan.keepup.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

/*
 * How screens move (README 9: calm, quick, nothing bouncy). Every page is opaque and starts with
 * the same background, so the new page simply fades in over the old one, which stays still
 * underneath: the background never dims or flickers on the way, and only one layer is see-through.
 *  - Tab to tab: the new tab fades in, 200 ms. The bottom bar sits over all pages and stays put;
 *    only its highlight slides (StoicNavBar).
 *  - A pushed page (Settings, a studio, a recap…): it comes in from a little to the right while it
 *    fades in, 280 ms; Back sends it the same way out, 220 ms.
 *  - Record (the camera): fades in and out, 220 ms.
 * Android's own system setting "Remove animations" turns these into cuts by itself.
 */

private const val TAB_MS = 200
private const val PUSH_MS = 280
private const val POP_MS = 220
private const val CAMERA_MS = 220
/** How far a pushed page travels: an eighth of the screen's width. */
private const val PUSH_SHARE = 0.125f

/** The tab a destination is, or null for the pushed pages and Record. */
internal fun NavDestination.tab(): StoicTab? = when {
    hasRoute<ProgressRoute>() -> StoicTab.Progress
    hasRoute<RanksRoute>() -> StoicTab.Ranks
    hasRoute<StudioRoute>() -> StoicTab.Studio
    hasRoute<ProfileRoute>() -> StoicTab.Profile
    else -> null
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    initialState.destination.tab() != null && targetState.destination.tab() != null

/** The page that comes in on top (a new screen). */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.screenEnter(): EnterTransition = when {
    betweenTabs() -> fadeIn(tween(TAB_MS, easing = LinearOutSlowInEasing))
    targetState.destination.hasRoute<RecordRoute>() -> fadeIn(tween(CAMERA_MS, easing = LinearOutSlowInEasing))
    else -> slideInHorizontally(tween(PUSH_MS, easing = FastOutSlowInEasing)) { (it * PUSH_SHARE).toInt() } +
        fadeIn(tween(PUSH_MS, easing = LinearOutSlowInEasing))
}

/**
 * The page underneath stays exactly as it is until the new one has covered it: a "slide" of zero
 * that lasts as long as the new page's fade (Compose keeps a leaving page only while its own exit
 * runs; with no exit it would vanish at once and the new page would fade in over an empty screen).
 */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.screenExit(): ExitTransition {
    val holdMs = when {
        betweenTabs() -> TAB_MS
        targetState.destination.hasRoute<RecordRoute>() -> CAMERA_MS
        else -> PUSH_MS
    }
    return slideOutHorizontally(tween(holdMs)) { 0 }
}

/** Back: the page underneath is simply there again… */
internal fun screenPopEnter(): EnterTransition = EnterTransition.None

/** …and the page on top leaves the way it came. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.screenPopExit(): ExitTransition = when {
    betweenTabs() -> fadeOut(tween(TAB_MS, easing = FastOutSlowInEasing))
    initialState.destination.hasRoute<RecordRoute>() -> fadeOut(tween(CAMERA_MS, easing = FastOutSlowInEasing))
    else -> slideOutHorizontally(tween(POP_MS, easing = FastOutSlowInEasing)) { (it * PUSH_SHARE).toInt() } +
        fadeOut(tween(POP_MS, easing = FastOutSlowInEasing))
}
