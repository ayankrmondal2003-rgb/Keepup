package com.ayan.keepup.debug

import android.app.Activity
import com.ayan.keepup.core.designsystem.theme.UI_SCALE

/**
 * The interface scale a debug still is drawn at: `--ef uiScale 1` draws the drawings' own sizes
 * (to compare with the app's [UI_SCALE]); without it, the app's own scale.
 */
internal fun Activity.stillUiScale(): Float = intent.getFloatExtra("uiScale", UI_SCALE).coerceIn(0.5f, 1.5f)
