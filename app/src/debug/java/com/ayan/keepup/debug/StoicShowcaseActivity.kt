package com.ayan.keepup.debug

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ayan.keepup.core.designsystem.showcase.StoicShowcase

/**
 * Debug builds only: shows every Stoic design-system piece on the phone (redesign step R1).
 * Start it over adb: `adb shell am start -n com.ayan.keepup/.debug.StoicShowcaseActivity`.
 */
class StoicShowcaseActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Dark status/navigation icons on the light Stoic background, like MainActivity.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent { StoicShowcase() }
    }
}
