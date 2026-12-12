package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.core.designsystem.theme.RecordingColors

/**
 * Wraps a @Preview in the app theme on the cream (or dark recording) background,
 * so previews in Android Studio look like the mockups.
 */
@Composable
internal fun PreviewSurface(dark: Boolean = false, content: @Composable () -> Unit) {
    FocusTheme {
        Box(
            Modifier
                .background(if (dark) RecordingColors.Background else FocusColors.Background)
                .padding(20.dp),
        ) { content() }
    }
}
