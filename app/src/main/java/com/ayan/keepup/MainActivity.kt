package com.ayan.keepup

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.usecase.MakeTimelapse
import com.ayan.keepup.feature.splash.SPLASH_SETTLED_MS
import com.ayan.keepup.feature.splash.SplashScreen
import com.ayan.keepup.navigation.KeepupNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay

/**
 * The app's single activity. Every screen is a composable inside it, and
 * Navigation Compose swaps between them (see [KeepupNavHost]).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var timelapses: MakeTimelapse

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Time-lapses are only made while the app is on screen (started = visible). This is
        // the only activity, so its start/stop is the whole app's.
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = timelapses.onAppVisible()
            override fun onStop(owner: LifecycleOwner) = timelapses.onAppHidden()
        })
        // Draw behind the status/navigation bars. We force *dark* bar icons because
        // our background is always light cream, even if the phone is in dark mode
        // (the default "auto" style would pick white icons and make them invisible).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        // The splash plays on a cold start only, not when Android recreates the activity.
        val coldStart = savedInstanceState == null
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
                Box {
                    // Ready before the splash dissolves (Figma: dissolve, 220 ms, ease-out).
                    if (appReady) KeepupNavHost()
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
}
