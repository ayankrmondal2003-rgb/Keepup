package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/**
 * A question before something that can't be undone ("Discard this session?").
 * Not in the mockups, so it reuses the content-card look: cream card, hairline
 * border, 24 dp corners, italic Fraunces title and two pill buttons.
 *
 * Tapping outside or pressing Back counts as [onDismiss] (nothing happens).
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        ConfirmDialogContent(title, message, confirmText, dismissText, onConfirm, onDismiss)
    }
}

@Composable
private fun ConfirmDialogContent(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(FocusShapes.Card)
            .background(FocusColors.Card)
            .border(1.dp, FocusColors.Border, FocusShapes.Card)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = FocusType.SectionTitle, color = FocusColors.Ink)
        Text(message, style = FocusType.BodyRelaxed, color = FocusColors.Muted)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(dismissText, onDismiss, Modifier.weight(1f), PillButtonVariant.Secondary, PillButtonSize.Medium)
            PillButton(confirmText, onConfirm, Modifier.weight(1f), PillButtonVariant.Dark, PillButtonSize.Medium)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ConfirmDialogPreview() = PreviewSurface {
    ConfirmDialogContent(
        title = "Discard this session?",
        message = "Its video and two hours of study time will be deleted. This can't be undone.",
        confirmText = "Discard",
        dismissText = "Keep it",
        onConfirm = {},
        onDismiss = {},
    )
}
