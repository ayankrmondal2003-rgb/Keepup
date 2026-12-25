package com.ayan.keepup.core.designsystem.theme

import androidx.annotation.StyleRes
import com.ayan.keepup.R

/**
 * Android's own time picker dialog (Settings → Quiet hours) in the look's colours (res/values/themes.xml).
 * Chosen in code: its XML colours would follow the phone's dark mode, not Stoic's Appearance setting.
 */
@StyleRes
fun timePickerTheme(light: Boolean): Int = if (light) R.style.Theme_Stoic_TimePicker_Light else R.style.Theme_Stoic_TimePicker
