package com.ayan.keepup.navigation

import androidx.activity.compose.BackHandler
import com.ayan.keepup.core.designsystem.theme.DarkScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.feature.about.AboutScreen
import com.ayan.keepup.feature.goals.GoalScreen
import com.ayan.keepup.feature.journey.JourneyScreen
import com.ayan.keepup.feature.people.PeopleScreen
import com.ayan.keepup.feature.people.PersonScreen
import com.ayan.keepup.feature.recap.RecapScreen
import com.ayan.keepup.feature.recap.RecapsScreen
import com.ayan.keepup.feature.trophies.TrophiesScreen
import com.ayan.keepup.feature.profile.ProfileScreen
import com.ayan.keepup.feature.progress.ProductivityScreen
import com.ayan.keepup.feature.ranks.RanksScreen
import com.ayan.keepup.feature.record.RecordScreen
import com.ayan.keepup.feature.settings.SettingsScreen
import com.ayan.keepup.feature.signin.SignInScreen
import com.ayan.keepup.feature.studio.StudioScreen
import com.ayan.keepup.feature.studio.TimelapseStudioScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.Serializable

/*
 * Screens are "routes": small @Serializable classes. Navigation turns them into the
 * back stack and restores them after the process is recreated, and a route's fields
 * are the screen's arguments (type-checked, no string URLs).
 */
/** The four tab pages (Progress, Ranks, Studio, Profile): one screen that keeps them all built (TabPages). */
@Serializable object TabsRoute
@Serializable object RecordRoute
/** The Time-lapse studio of one session (after Stop, or from the Studio tab). */
/** [justRecorded]: opened straight after Stop, so what the session reached is celebrated (T6). */
@Serializable data class TimelapseStudioRoute(val sessionId: Long, val justRecorded: Boolean = false)
@Serializable object SettingsRoute
@Serializable object AboutRoute
/** Set up, change or end the journey ("Day 47 of JEE prep"), from Profile or the studio (T4). */
@Serializable object JourneyRoute
@Serializable object TrophiesRoute
/** The list of weekly wraps, monthly recaps and Years in Focus (Phase 4 T9, Part C step 19). */
@Serializable object RecapsRoute
/**
 * One recap: a month ([month] 1–12) or, with [month] 0, the whole year; with [week] (its Monday,
 * yyyymmdd) the weekly wrap of that week instead (step 19).
 */
@Serializable data class RecapRoute(val year: Int, val month: Int = 0, val week: Int = 0)
/** Make a goal ([goalId] 0) or change one, from Productivity (T7). */
@Serializable data class GoalRoute(val goalId: Long = 0)
/** Sign in with Google (Part C step 13), from Ranks and Settings. */
@Serializable object SignInRoute
/** Followers, following and requests (Tier 2 S1), from Profile or a follow link. */
@Serializable object PeopleRoute
/** Someone's page (S1); [name] as the list showed it, so the title is there before the card loads. */
@Serializable data class PersonRoute(val uid: String, val name: String = "")

/**
 * The tab screen ([TabsRoute]: Progress, Ranks, Studio, Profile, kept built by TabPages) is the
 * bottom of the back stack (Home is gone in the Stoic design); it opens on Progress. Record is a
 * full-screen camera opened on top of the tab it was tapped from. [openRecord] asks for Record from outside
 * (the home-screen widget's "Start session"); [openRanks] for Ranks (an invite link, step 15b).
 */
@Composable
fun KeepupNavHost(
    navController: NavHostController = rememberNavController(),
    buildTabsAtOnce: Boolean = false,
    openRecord: Flow<Unit> = emptyFlow(),
    openRanks: Flow<Unit> = emptyFlow(),
    openWrap: Flow<Int> = emptyFlow(),
    openSession: Flow<Long> = emptyFlow(),
    openPeople: Flow<Unit> = emptyFlow(),
    /** S2: tells Ranks to show the Friends chip (People's "See their sessions"). */
    onOpenFriends: () -> Unit = {},
) {
    val tabs = rememberTabState()
    val onSelectTab: (StoicTab) -> Unit = { tab -> navController.openTab(tab, tabs) }
    LaunchedEffect(openRecord) {
        openRecord.collect { navController.navigate(RecordRoute) { launchSingleTop = true } }
    }
    LaunchedEffect(openRanks) {
        openRanks.collect {
            // Never over a session on the Record screen: the invite waits until Ranks is opened.
            if (navController.currentDestination?.hasRoute<RecordRoute>() != true) navController.openTab(StoicTab.Ranks, tabs)
        }
    }
    val openWeek: (Int) -> Unit = { week -> navController.navigate(RecapRoute(year = week / 10_000, week = week)) { launchSingleTop = true } }
    LaunchedEffect(openWrap) {
        // The weekly wrap's notification (step 19); never over a session on the Record screen.
        openWrap.collect { week -> if (navController.currentDestination?.hasRoute<RecordRoute>() != true) openWeek(week) }
    }
    LaunchedEffect(openSession) {
        // A kudos notification (S3): the session's studio; never over a session on the Record screen.
        openSession.collect { id ->
            if (navController.currentDestination?.hasRoute<RecordRoute>() != true) navController.navigate(TimelapseStudioRoute(id)) { launchSingleTop = true }
        }
    }
    LaunchedEffect(openPeople) {
        // A follow link (S1); never over a session on the Record screen (it waits in PendingFollow).
        openPeople.collect {
            if (navController.currentDestination?.hasRoute<RecordRoute>() != true) navController.navigate(PeopleRoute) { launchSingleTop = true }
        }
    }
    // The bar is drawn once, over all the tab pages (TabChrome), so it stays still while they change.
    val entry by navController.currentBackStackEntryAsState()
    // While a pushed page or Record is open the bar is hidden; it comes back on the tab it left.
    val onTabs = entry?.destination?.hasRoute<TabsRoute>() == true
    // No background of its own: every page paints its own (and the window's is below).
    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = TabsRoute,
            enterTransition = { screenEnter() },
            exitTransition = { screenExit() },
            popEnterTransition = { screenPopEnter() },
            popExitTransition = { screenPopExit() },
        ) {
            composable<TabsRoute> {
                // Back from another tab returns to Progress; Back on Progress leaves the app.
                BackHandler(enabled = tabs.selected != StoicTab.Progress) { tabs.select(StoicTab.Progress) }
                TabPages(tabs, buildAllAtOnce = buildTabsAtOnce) { tab ->
                    TabPage {
                        when (tab) {
                            StoicTab.Progress -> ProductivityScreen(
                                onOpenGoal = { id -> navController.navigate(GoalRoute(id)) },
                                onOpenWrap = openWeek,
                                // The streak pill and the picture open Profile; the start card opens Record (it never starts by itself).
                                onOpenProfile = { onSelectTab(StoicTab.Profile) },
                                onOpenRecord = { onSelectTab(StoicTab.Record) },
                            )
                            StoicTab.Ranks -> RanksScreen(
                                onSignIn = { navController.navigate(SignInRoute) },
                                onOpenPeople = { navController.navigate(PeopleRoute) },
                                onOpenPerson = { uid, name -> navController.navigate(PersonRoute(uid, name)) },
                            )
                            StoicTab.Studio -> StudioScreen(onOpenSession = { id -> navController.navigate(TimelapseStudioRoute(id)) })
                            StoicTab.Profile -> ProfileScreen(
                                onOpenSettings = { navController.navigate(SettingsRoute) },
                                onOpenSession = { id -> navController.navigate(TimelapseStudioRoute(id)) },
                                onViewAllSessions = { onSelectTab(StoicTab.Studio) },
                                onOpenGroups = { onSelectTab(StoicTab.Ranks) },
                                onOpenJourney = { navController.navigate(JourneyRoute) },
                                onOpenTrophies = { navController.navigate(TrophiesRoute) },
                                onOpenRecaps = { navController.navigate(RecapsRoute) },
                                onOpenPeople = { navController.navigate(PeopleRoute) },
                            )
                            StoicTab.Record -> Unit
                        }
                    }
                }
            }
            composable<RecordRoute> {
                // Always dark, also in the light look: everything over the camera (light README 1).
                DarkScreen {
                    RecordScreen(
                        // The studio replaces the Record screen, so Back from it returns to the tab
                        // the session was started from.
                        onFinished = { sessionId ->
                            navController.navigate(TimelapseStudioRoute(sessionId, justRecorded = true)) { popUpTo<RecordRoute> { inclusive = true } }
                        },
                        onLeave = { navController.popBackStack<RecordRoute>(inclusive = true) },
                    )
                }
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    onBack = { navController.popBackStackSafely() },
                    onOpenAbout = { navController.navigate(AboutRoute) },
                    onSignIn = { navController.navigate(SignInRoute) },
                )
            }
            composable<SignInRoute> {
                // Signed in, "Continue without an account" and Back all return to where it was opened.
                SignInScreen(onDone = { navController.popBackStackSafely() })
            }
            composable<PeopleRoute> {
                PeopleScreen(
                    onBack = { navController.popBackStackSafely() },
                    onOpenPerson = { uid, name -> navController.navigate(PersonRoute(uid, name)) },
                    onSignIn = { navController.navigate(SignInRoute) },
                    onOpenFriends = {
                        onOpenFriends()
                        navController.openTab(StoicTab.Ranks, tabs)
                    },
                )
            }
            composable<PersonRoute> {
                // PersonViewModel reads uid and name from the route itself.
                PersonScreen(onBack = { navController.popBackStackSafely() })
            }
            composable<AboutRoute> {
                AboutScreen(onBack = { navController.popBackStackSafely() })
            }
            composable<JourneyRoute> {
                JourneyScreen(onBack = { navController.popBackStackSafely() })
            }
            composable<GoalRoute> {
                // GoalViewModel reads goalId from the route itself.
                GoalScreen(onBack = { navController.popBackStackSafely() })
            }
            composable<TrophiesRoute> {
                TrophiesScreen(
                    onBack = { navController.popBackStackSafely() },
                    onOpenSession = { id -> navController.navigate(TimelapseStudioRoute(id)) },
                )
            }
            composable<RecapsRoute> {
                RecapsScreen(
                    onBack = { navController.popBackStackSafely() },
                    onOpen = { year, month, week -> navController.navigate(RecapRoute(year, month, week)) },
                )
            }
            composable<RecapRoute> {
                // RecapViewModel reads year, month and week from the route itself.
                RecapScreen(onBack = { navController.popBackStackSafely() })
            }
            composable<TimelapseStudioRoute> {
                // TimelapseStudioViewModel reads sessionId from the route itself.
                TimelapseStudioScreen(
                    onLeave = { navController.popBackStackSafely() },
                    onOpenJourney = { navController.navigate(JourneyRoute) },
                )
            }
        }
        TabChrome(visible = onTabs, tabs = tabs, onSelect = onSelectTab)
    }
}

/**
 * Opens a tab: its page comes up on the tab screen, and any page pushed over the tabs closes (as the
 * old tab routes did). Record instead opens the camera on top.
 */
private fun NavHostController.openTab(tab: StoicTab, tabs: TabState) {
    if (tab == StoicTab.Record) {
        navigate(RecordRoute) { launchSingleTop = true }
        return
    }
    tabs.select(tab)
    if (currentDestination?.hasRoute<TabsRoute>() != true) popBackStack<TabsRoute>(inclusive = false)
}

/** Ignores a second quick tap on Back that would otherwise pop the last screen and leave a blank app. */
private fun NavHostController.popBackStackSafely() {
    if (previousBackStackEntry != null) popBackStack()
}
