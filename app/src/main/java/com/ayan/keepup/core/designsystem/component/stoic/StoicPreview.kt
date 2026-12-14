package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme

/** Wraps a @Preview in [StoicTheme] on the Stoic background (26 dp padding like the screens). */
@Composable
internal fun StoicPreview(
    background: Color = StoicColors.Background,
    padding: Dp = 26.dp,
    content: @Composable () -> Unit,
) {
    StoicTheme {
        Box(Modifier.background(background).padding(padding)) { content() }
    }
}
