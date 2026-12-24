package com.ayan.keepup

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.usecase.InviteLinks
import com.ayan.keepup.domain.usecase.MakeTimelapse
import com.ayan.keepup.domain.usecase.PendingInvite
import com.ayan.keepup.domain.usecase.PendingGroupOpen
import com.ayan.keepup.domain.repository.AlertNotifier
import com.ayan.keepup.core.util.AppVisibility
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.feature.onboarding.OnboardingScreen
import com.ayan.keepup.feature.signin.SignInScreen
import com.ayan.keepup.feature.splash.SPLASH_SETTLED_MS
import com.ayan.keepup.feature.splash.SplashScreen
import com.ayan.keepup.navigation.KeepupNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The app's single activity. Every screen is a composable inside it, and
 * Navigation Compose swaps between them (see [KeepupNavHost]).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var timelapses: MakeTimelapse
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var accounts: AccountRepository
    @Inject lateinit var pendingInvite: PendingInvite
    @Inject lateinit var pendingGroup: PendingGroupOpen
    @Inject lateinit var visibility: AppVisibility
    @Inject lateinit var alertNotifier: AlertNotifier

    /** "Start session" taps on the home-screen widget (A6), each handled once by the nav host. */
    private val recordRequests = Channel<Unit>(Channel.CONFLATED)
    private val openRecord = recordRequests.receiveAsFlow()

    /** The weekly wrap's notification (Part C step 19): the week to open (its Monday, yyyymmdd). */
    private val wrapRequests = Channel<Int>(Channel.CONFLATED)
    private val openWrap = wrapRequests.receiveAsFlow()

    /** Invite links (Part C step 15b): open Ranks, where the waiting code is shown. */
    private val ranksRequests = Channel<Unit>(Channel.CONFLATED)
    private val openRanks = ranksRequests.receiveAsFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened from the widget's button (not on a re-creation, which would open Record again).
        val fromWidget = savedInstanceState == null && intent?.action == ACTION_RECORD
        if (fromWidget) recordRequests.trySend(Unit)
        if (savedInstanceState == null) {
            takeInviteLink(intent)
            takeAlert(intent)
            takeWrap(intent)
        }
        // Time-lapses are only made while the app is on screen (started = visible). This is
        // the only activity, so its start/stop is the whole app's. Group news (step 16) shows as
        // banners while visible and as notifications while hidden; the notification permission is
        // read again on every return (it may have changed in Android's settings).
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                timelapses.onAppVisible()
                alertNotifier.refresh()
                visibility.set(true)
            }

            override fun onStop(owner: LifecycleOwner) {
                timelapses.onAppHidden()
                visibility.set(false)
            }
        })
        // Draw behind the status/navigation bars. We force *dark* bar icons because
        // our background is always light cream, even if the phone is in dark mode
        // (the default "auto" style would pick white icons and make them invisible).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        // The splash plays on a cold start only, not when Android recreates the activity, and not
        // when the widget's "Start session" opened the app (straight to the camera instead).
        val coldStart = savedInstanceState == null && !fromWidget
        setContent {
            StoicTheme {
                var showSplash by rememberSaveable { mutableStateOf(coldStart) }
                // The app is built underneath the splash, but only once the logo reveal has
                // settled: building it during the reveal made the animation skip frames (F62).
                var appReady by rememberSaveable { mutableStateOf(!coldStart) }
                LaunchedEffect(Unit) {
                    if (!appReady) {
                        delay(SPLASH_SETTLED_MS)
                        appReady = true
                    }
                }
                // Onboarding shows once, at the first launch (null = not read yet; the splash covers it).
                val onboardingDone by remember { settings.settings.map { it.onboardingDone }.distinctUntilChanged() }
                    .collectAsStateWithLifecycle(initialValue = null)
                var finishedOnboarding by rememberSaveable { mutableStateOf(false) }
                // Part C step 13 (Figma's prototype: onboarding → Log in): after the onboarding pages, the
                // sign-in screen once, with "Continue without an account". Skipped when signed in already
                // or when this build can't sign in. Back from it returns to the last onboarding page.
                var showingSignIn by rememberSaveable { mutableStateOf(false) }
                var backFromSignIn by rememberSaveable { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                val finishOnboarding = {
                    showingSignIn = false
                    finishedOnboarding = true
                    scope.launch { settings.setOnboardingDone() }
                }
                Box {
                    // Ready before the splash dissolves (Figma: dissolve, 220 ms, ease-out).
                    if (appReady) {
                        when (onboardingDone == true || finishedOnboarding) {
                            true -> KeepupNavHost(openRecord = openRecord, openRanks = openRanks, openWrap = openWrap)
                            false -> when {
                                onboardingDone != false -> Unit
                                showingSignIn -> SignInScreen(
                                    onDone = { finishOnboarding() },
                                    onBack = {
                                        showingSignIn = false
                                        backFromSignIn = true
                                    },
                                )
                                else -> OnboardingScreen(
                                    onDone = {
                                        if (accounts.available && accounts.account.value == null) {
                                            showingSignIn = true
                                        } else {
                                            finishOnboarding()
                                        }
                                    },
                                    startOnLastPage = backFromSignIn,
                                )
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = showSplash,
                        enter = EnterTransition.None,
                        exit = fadeOut(tween(220, easing = CubicBezierEasing(0f, 0f, 0.58f, 1f))),
                    ) {
                        SplashScreen(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }

    /** The app was already open (singleTop): the widget's button still goes to Record. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_RECORD) recordRequests.trySend(Unit)
        takeInviteLink(intent)
        takeAlert(intent)
        takeWrap(intent)
    }

    /** The weekly wrap's notification (step 19): that week's wrap. */
    private fun takeWrap(intent: Intent?) {
        if (intent?.action != ACTION_OPEN_WRAP) return
        val week = intent.getIntExtra(EXTRA_WEEK, 0)
        if (week != 0) wrapRequests.trySend(week)
    }

    /**
     * A tapped group notification (step 16): Ranks on its group. Its "Start a session" button
     * (ACTION_RECORD, handled above) only takes the notification away.
     */
    private fun takeAlert(intent: Intent?) {
        intent?.getStringExtra(EXTRA_ALERT_KEY)?.let { alertNotifier.cancel(listOf(it)) }
        if (intent?.action != ACTION_OPEN_GROUP) return
        intent.getStringExtra(EXTRA_GROUP_ID)?.let(pendingGroup::offer)
        ranksRequests.trySend(Unit)
    }

    /** An invite link (https://stoic-9a515.web.app/join/K7P2QM): its code waits for Ranks. */
    private fun takeInviteLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val data = intent.data ?: return
        val code = InviteLinks.codeIn(data.host, data.path) ?: return
        pendingInvite.offer(code)
        ranksRequests.trySend(Unit)
    }

    companion object {
        /** The home-screen widget's "Start session": open the app on the Record screen. */
        const val ACTION_RECORD = "com.ayan.keepup.action.RECORD"

        /** A group notification (step 16): open Ranks on [EXTRA_GROUP_ID]. */
        const val ACTION_OPEN_GROUP = "com.ayan.keepup.action.OPEN_GROUP"
        const val EXTRA_GROUP_ID = "com.ayan.keepup.extra.GROUP_ID"

        /** The weekly wrap's notification (step 19): open [EXTRA_WEEK]'s wrap (its Monday, yyyymmdd). */
        const val ACTION_OPEN_WRAP = "com.ayan.keepup.action.OPEN_WRAP"
        const val EXTRA_WEEK = "com.ayan.keepup.extra.WEEK"

        /** The notification an intent came from, taken away once it is used. */
        const val EXTRA_ALERT_KEY = "com.ayan.keepup.extra.ALERT_KEY"
    }
}
