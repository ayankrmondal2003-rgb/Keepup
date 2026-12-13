package com.ayan.keepup.feature.recording

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.PillButton
import com.ayan.keepup.core.designsystem.component.PillButtonSize
import com.ayan.keepup.core.designsystem.component.PillButtonVariant
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.designsystem.theme.RecordingColors

/**
 * TEMPORARY (step 4): shows what "Set the mood" handed over. The recording engine
 * (step 5) and the real dimmed Recording screen (step 6) replace it.
 */
@Composable
fun RecordingPlaceholderScreen(subject: String, intention: String?, onDone: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(RecordingColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(subject, style = FocusType.HandRecording, color = RecordingColors.Accent)
        Text(
            intention ?: "(no intention written)",
            style = FocusType.HandNote,
            color = RecordingColors.Text,
            textAlign = TextAlign.Center,
        )
        Text(
            "Recording arrives in the next steps.",
            style = FocusType.StatusPill,
            color = RecordingColors.Secondary,
            textAlign = TextAlign.Center,
        )
        PillButton("Back", onDone, variant = PillButtonVariant.Dark, size = PillButtonSize.Small)
    }
}
