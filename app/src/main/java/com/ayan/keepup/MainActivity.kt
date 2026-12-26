package com.ayan.keepup

import com.ayan.keepup.domain.model.Appearance
import androidx.lifecycle.lifecycleScope
import android.os.SystemClock
import android.view.ViewTreeObserver
import android.view.View
import android.content.res.Configuration
import com.ayan.keepup.core.designsystem.theme.applyAppNightMode
import com.ayan.keepup.core.designsystem.theme.applyWindowColour
import com.ayan.keepup.core.designsystem.theme.applyBarIcons
import com.ayan.keepup.core.designsystem.theme.StoicWindow
import androidx.compose.foundation.isSystemInDarkTheme
import kotlinx.coroutines.flow.first
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
    @Inject lateinit var pendingFollow: com.ayan.keepup.domain.usecase.PendingFollow
    @Inject lateinit var pendingGroup: PendingGroupOpen
    @Inject lateinit var pendingFriends: com.ayan.keepup.domain.usecase.PendingFriendsOpen
    @Inject lateinit var visibility: AppVisibility
    @Inject lateinit var alertNotifier: AlertNotifier

    /** "Start session" taps on the home-screen widget (A6), each handled once by the nav host. */
    private val recordRequests = Channel<Unit>(Channel.CONFLATED)
    private val openRecord = recordRequests.receiveAsFlow()

    /** The weekly wrap's notification (Part C step 19): the week to open (its Monday, yyyymmdd). */
    private val wrapRequests = Channel<Int>(Channel.CONFLATED)
    private val openWrap = wrapRequests.receiveAsFlow()
    private val sessionRequests = Channel<Long>(Channel.CONFLATED)
    private val openSession = sessionRequests.receiveAsFlow()

    /** Invite links (Part C step 15b): open Ranks, where the waiting code is shown. */
    private val ranksRequests = Channel<Unit>(Channel.CONFLATED)
    private val openRanks = ranksRequests.receiveAsFlow()

    /** Follow links (Tier 2 S1): open People, where the waiting code is shown. */
    private val peopleRequests = Channel<Unit>(Channel.CONFLATED)
    private val openPeople = peopleRequests.receiveAsFlow()

    /**
     * Holds the activity's first frame until [ready] (at most a second), as Android's splash
     * library does: while a draw is refused, Android keeps showing its own start screen.
     */
    private fun holdFirstFrameUntil(ready: () -> Boolean) {
        val content = findViewById<View>(android.R.id.content)
        val since = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready() && SystemClock.uptimeMillis() - since < FIRST_FRAME_WAIT_MS) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    /** The configuration's dark mode: the phone's, or on Android 12+ the app's own once it is set. */
    private fun isPhoneDark(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened from the widget's button (not on a re-creation, which would open Record again).
        val fromWidget = savedInstanceState == null && intent?.action == ACTION_RECORD
        if (fromWidget) recordRequests.trySend(Unit)
        if (savedInstanceState == null) {
            takeInviteLink(intent)
            takeAlert(intent)
            takeWrap(intent)
            takeSession(intent)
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
        // Settings → Appearance (light Momentum, L1). The first frame waits until it is read, so
        // the splash is drawn in the right look straight away (no dark frame before a light one).
        // Android keeps showing its own start screen meanwhile; the settings are tiny and the app
        // already started reading them, so this takes a few milliseconds. (Not runBlocking: that
        // froze the start on the F62, as the read never finished while the main thread waited.)
        // Bars: light icons on the dark look, dark ones on the light look (StoicWindow keeps them
        // in step afterwards); both turn off Android's grey band behind the three system buttons.
        applyBarIcons(darkIcons = false)
        val firstAppearance = mutableStateOf<Appearance?>(null)
        lifecycleScope.launch {
            val appearance = settings.settings.first().appearance
            val light = appearance.isLight(phoneIsDark = isPhoneDark())
            applyBarIcons(darkIcons = light)
            if (light) applyWindowColour(light = true)
            firstAppearance.value = appearance
        }
        holdFirstFrameUntil { firstAppearance.value != null }
        // The splash plays on a cold start only, not when Android recreates the activity, and not
        // when the widget's "Start session" opened the app (straight to the camera instead).
        val coldStart = savedInstanceState == null && !fromWidget
        setContent {
            val startAppearance = firstAppearance.value ?: return@setContent
            val appearance by remember { settings.settings.map { it.appearance }.distinctUntilChanged() }
                .collectAsStateWithLifecycle(initialValue = startAppearance)
            // Android 12+: Android's own start screen and resources follow the choice too.
            LaunchedEffect(appearance) { applyAppNightMode(appearance) }
            // "Same as phone" follows the phone's dark mode at once (the activity is not re-created
            // when it changes: android:configChanges="uiMode").
            val light = appearance.isLight(phoneIsDark = isSystemInDarkTheme())
            StoicTheme(light = light) {
                StoicWindow(this@MainActivity, light)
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
                            // Under the splash all four tab pages are built at once, while nothing moves.
                            true -> KeepupNavHost(buildTabsAtOnce = showSplash, openRecord = openRecord, openRanks = openRanks, openWrap = openWrap, openSession = openSession, openPeople = openPeople, onOpenFriends = pendingFriends::offer)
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
        takeSession(intent)
    }

    /** A kudos notification (Tier 2 S3): that session's studio. */
    private fun takeSession(intent: Intent?) {
        if (intent?.action != ACTION_OPEN_SESSION) return
        intent.getStringExtra(EXTRA_GROUP_ID)?.toLongOrNull()?.let { sessionRequests.trySend(it) }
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

    /**
     * An invite link (https://stoic-9a515.web.app/join/K7P2QM): its code waits for Ranks. A follow
     * link (…/follow/K7P2QM, Tier 2 S1): its code waits for People.
     */
    private fun takeInviteLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val data = intent.data ?: return
        com.ayan.keepup.domain.usecase.FollowLinks.codeIn(data.host, data.path)?.let { follow ->
            pendingFollow.offer(follow)
            peopleRequests.trySend(Unit)
            return
        }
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

        /** A kudos notification (Tier 2 S3): open the studio of the session in [EXTRA_GROUP_ID]. */
        const val ACTION_OPEN_SESSION = "com.ayan.keepup.action.OPEN_SESSION"

        /** The notification an intent came from, taken away once it is used. */
        const val EXTRA_ALERT_KEY = "com.ayan.keepup.extra.ALERT_KEY"
    }
}

/** The longest the first frame waits for the stored look (it normally takes a few milliseconds). */
private const val FIRST_FRAME_WAIT_MS = 1000L
