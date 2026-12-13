package com.ayan.keepup.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusType

/** TEMPORARY: stands in for the Journal and Study circle tabs until step 8 builds them. */
@Composable
fun ComingSoonTab(title: String, accent: String, accentColor: Color, line: String, contentPadding: PaddingValues) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(contentPadding)
            .padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, top = FocusSpacing.ScreenTopTab),
    ) {
        AccentTitle(title, accent, FocusType.TitleHome, accentColor = accentColor)
        Text(line, style = FocusType.HandCaption, color = FocusColors.Muted, modifier = Modifier.padding(top = 6.dp))
    }
}
