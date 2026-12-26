package com.ayan.keepup.core.designsystem.theme

import android.app.UiModeManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import com.ayan.keepup.domain.model.Appearance

/*
 * The window round Stoic's pages (light Momentum, step L1): the system bar icons, the window
 * background and, on Android 12+, the app's own night mode, all following Settings → Appearance.
 */

/**
 * How many always-dark screens (the camera) or dimmed scrims (dialogs) are on show, so the bar icons
 * stay light over them; [sheets]: bottom sheets, whose dim covers only the status bar (the sheet
 * itself lies under the navigation bar, so its icons follow the page's look).
 */
@Stable
class DarkScreens {
    var count by mutableIntStateOf(0)
        internal set
    var sheets by mutableIntStateOf(0)
        internal set
}

/** One per activity, provided by [StoicTheme]. */
val LocalDarkScreens = staticCompositionLocalOf { DarkScreens() }

/**
 * A screen that is always dark, also in the light look (light README 1): the camera. Its content
 * reads the dark colours ([DarkLook]) and the bar icons stay light while it is shown.
 */
@Composable
fun DarkScreen(content: @Composable () -> Unit) {
    val screens = LocalDarkScreens.current
    DisposableEffect(screens) {
        screens.count++
        onDispose { screens.count-- }
    }
    DarkLook(content)
}

/**
 * While it is shown, the bar icons are light (light README 3.3): put it in a sheet's or dialog's dim
 * over the page, where dark icons would sit on the dimmed grey (about 2:1). [bottomSheet]: only the
 * status bar's icons; the navigation bar's sit on the sheet (light in the light look: dark icons).
 */
@Composable
fun LightBarIconsWhileShown(bottomSheet: Boolean = false) {
    val screens = LocalDarkScreens.current
    DisposableEffect(screens, bottomSheet) {
        if (bottomSheet) screens.sheets++ else screens.count++
        onDispose { if (bottomSheet) screens.sheets-- else screens.count-- }
    }
}

/**
 * Keeps the activity's window in step with the look: dark bar icons over light pages, light ones
 * over dark pages and the camera; the window colour (seen for a moment before Compose draws, and
 * behind a page while it slides) the page colour. Call once, inside [StoicTheme].
 */
@Composable
fun StoicWindow(activity: ComponentActivity, light: Boolean) {
    val screens = LocalDarkScreens.current
    val darkNavigation = light && screens.count == 0
    val darkStatus = darkNavigation && screens.sheets == 0
    // Applied again after each configuration change: a change of night mode (Stoic's own on Android
    // 12+, see [applyAppNightMode], or the phone's) puts the bars back to the theme's light icons.
    val uiMode = LocalConfiguration.current.uiMode
    LaunchedEffect(darkStatus, darkNavigation, uiMode) { activity.applyBarIcons(darkStatus, darkNavigation) }
    LaunchedEffect(light, uiMode) { activity.applyWindowColour(light) }
}

/**
 * Draws edge to edge with dark icons ([darkIcons]) or light ones, the navigation bar's apart when
 * [darkNavigation] says so; can be called again to change them.
 */
fun ComponentActivity.applyBarIcons(darkIcons: Boolean, darkNavigation: Boolean = darkIcons) {
    // Both styles are see-through and turn off Android's grey band behind the three system buttons.
    fun style(dark: Boolean) = if (dark) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style(darkIcons), navigationBarStyle = style(darkNavigation))
}

/** The window's own colour: the page colour of the look. */
fun ComponentActivity.applyWindowColour(light: Boolean) {
    val background = if (light) LightColorSet.Background else DarkColorSet.Background
    window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
}

/**
 * Android 12+ only: tells Android the app's night mode, so what Android draws for Stoic before any
 * of its code runs (the start screen) and its resources follow Settings → Appearance instead of the
 * phone's mode. Android keeps it until the app's data is cleared. Older versions have no such
 * setting: there the start screen stays dark (the default look).
 */
fun Context.applyAppNightMode(appearance: Appearance) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val mode = when (appearance) {
        Appearance.DARK -> UiModeManager.MODE_NIGHT_YES
        Appearance.LIGHT -> UiModeManager.MODE_NIGHT_NO
        Appearance.PHONE -> UiModeManager.MODE_NIGHT_AUTO
    }
    getSystemService(UiModeManager::class.java)?.setApplicationNightMode(mode)
}
