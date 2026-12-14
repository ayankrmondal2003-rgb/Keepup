package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * A yes/no question in the Stoic look (not in Figma): a light card with radius 16, the
 * question (SemiBold 17), an explanation, then "keep" (soft) and the action (dark).
 */
@Composable
fun StoicConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        StoicConfirmContent(title, message, confirmText, dismissText, onConfirm, onDismiss)
    }
}

@Composable
private fun StoicConfirmContent(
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
            .clip(StoicShapes.HeroCard)
            .background(StoicColors.Background)
            .padding(20.dp),
    ) {
        Text(title, style = StoicType.SectionTitle, color = StoicColors.Ink)
        Spacer(Modifier.height(8.dp))
        Text(message, style = StoicType.Body, color = StoicColors.Muted)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StoicButton(dismissText, onDismiss, Modifier.weight(1f), color = StoicButtonColor.Soft)
            StoicButton(confirmText, onConfirm, Modifier.weight(1f), color = StoicButtonColor.Dark)
        }
    }
}

@Preview(widthDp = 340)
@Composable
private fun StoicConfirmPreview() = StoicPreview {
    StoicConfirmContent(
        title = "Discard this session?",
        message = "Its video and two hours of focus time will be deleted. This can't be undone.",
        confirmText = "Discard",
        dismissText = "Keep it",
        onConfirm = {},
        onDismiss = {},
    )
}
