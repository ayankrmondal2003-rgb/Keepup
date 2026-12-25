package com.ayan.keepup.debug

import android.app.Activity
import androidx.activity.ComponentActivity
import com.ayan.keepup.core.designsystem.theme.UI_SCALE
import com.ayan.keepup.core.designsystem.theme.applyBarIcons
import com.ayan.keepup.core.designsystem.theme.applyWindowColour

/**
 * The interface scale a debug still is drawn at: `--ef uiScale 1` draws the drawings' own sizes
 * (to compare with the app's [UI_SCALE]); without it, the app's own scale.
 */
internal fun Activity.stillUiScale(): Float = intent.getFloatExtra("uiScale", UI_SCALE).coerceIn(0.5f, 1.5f)

/** `--ez light true` draws a still in the light look (light Momentum), to compare both looks. */
internal fun Activity.stillLight(): Boolean = intent.getBooleanExtra("light", false)

/**
 * Edge to edge with the bar icons and window colour of the look: as the app (light icons on the
 * dark look, dark ones on the light look). Record's still stays dark ([lightPages] false).
 */
internal fun ComponentActivity.applyStillWindow(lightPages: Boolean = stillLight()) {
    applyBarIcons(darkIcons = lightPages)
    if (lightPages) applyWindowColour(light = true)
}
