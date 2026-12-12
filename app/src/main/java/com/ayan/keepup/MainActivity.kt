package com.ayan.keepup

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ayan.keepup.core.designsystem.showcase.DesignShowcase
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * The app's single activity. Every screen is a composable inside it;
 * Navigation Compose (added in step 4) will swap between them.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the status/navigation bars. We force *dark* bar icons because
        // our background is always light cream, even if the phone is in dark mode
        // (the default "auto" style would pick white icons and make them invisible).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            FocusTheme {
                // Temporary: design-system showcase until real screens arrive in step 4.
                DesignShowcase()
            }
        }
    }
}
