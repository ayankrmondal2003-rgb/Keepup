package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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

/**
 * Asks for one line of text in the Stoic look (not in Figma): title (SemiBold 17), a
 * [StoicTextField], then Cancel (soft) and [confirmText] (dark, enabled once something is typed,
 * unless [allowBlank]). Used for "New category" and the Profile name.
 */
@Composable
fun StoicTextInputDialog(
    title: String,
    label: String,
    placeholder: String,
    confirmText: String,
    maxLength: Int,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initial: String = "",
    allowBlank: Boolean = false,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Words,
    singleLine: Boolean = true,
    /** A line under the field (with a "12 / 80" count), e.g. where the text will show. */
    helper: String? = null,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val ok = allowBlank || text.isNotBlank()
    // Ready to type: the cursor in the field and the keyboard up as soon as the dialog opens.
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(StoicShapes.HeroCard).background(StoicColors.Background).padding(20.dp)) {
            Text(title, style = StoicType.SectionTitle, color = StoicColors.Ink)
            Spacer(Modifier.height(14.dp))
            StoicTextField(
                value = text,
                onValueChange = { text = it.take(maxLength) },
                label = label,
                placeholder = placeholder,
                keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (ok) onConfirm(text) }),
                singleLine = singleLine,
                focusRequester = focus,
            )
            if (helper != null) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(helper, style = StoicType.Label, color = StoicColors.MutedForm, modifier = Modifier.weight(1f))
                    Text("${text.length} / $maxLength", style = StoicType.Label, color = StoicColors.MutedForm)
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Cancel", onDismiss, Modifier.weight(1f), color = StoicButtonColor.Soft)
                StoicButton(confirmText, { onConfirm(text) }, Modifier.weight(1f), enabled = ok)
            }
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
