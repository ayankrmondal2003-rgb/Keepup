package com.ayan.keepup

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.domain.usecase.MakeTimelapse
import com.ayan.keepup.navigation.KeepupNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The app's single activity. Every screen is a composable inside it, and
 * Navigation Compose swaps between them (see [KeepupNavHost]).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var timelapses: MakeTimelapse

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Time-lapses are only made while Keepup is on screen (started = visible). This is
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
        setContent {
            FocusTheme {
                KeepupNavHost()
            }
        }
    }
}
