package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.ayan.keepup.core.designsystem.theme.KeepUiScale
import com.ayan.keepup.core.designsystem.theme.LightBarIconsWhileShown
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Every Stoic dialog's frame (README 3.4): its own window over the page, dimmed like a sheet's scrim
 * (about 66% near-black), and the sheet's dark green with radius 32, 20 dp from the screen's sides.
 * The content gets 20 dp of room inside, 24 at the top.
 */
@Composable
fun StoicDialogFrame(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    // A dialog has its own window: on a tab page that is kept built but not on screen, it waits.
    if (!LocalPage.current.shown.value) return
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Android's own dim is 60% black; the drawings' scrim over a page is 66%.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(DIALOG_DIM)
            // While a text field in it has the keyboard, this window decides the bar icons: light over the dim.
            window?.let { WindowCompat.getInsetsController(it, it.decorView).apply { isAppearanceLightStatusBars = false; isAppearanceLightNavigationBars = false } }
        }
        LightBarIconsWhileShown()
        KeepUiScale { StoicDialogSurface(Modifier.padding(horizontal = 20.dp), content) }
    }
}

/** The dialog's surface alone (for previews and stills): the sheet colours, radius 32. */
@Composable
fun StoicDialogSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .sheetSurface(StoicShapes.Dialog)
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
        content = content,
    )
}

/** How dark the page gets behind a dialog. */
private const val DIALOG_DIM = 0.66f

/**
 * A yes/no question (Momentum): the sheet's dark green with radius 32, the question (28/34), an
 * explanation, then "keep" (dark) and the action (sage).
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
    StoicDialogFrame(onDismiss) {
        StoicConfirmContent(title, message, confirmText, dismissText, onConfirm, onDismiss)
    }
}

/** The question's content, inside a dialog's frame (also used by the debug stills). */
@Composable
fun ColumnScope.StoicConfirmContent(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Text(title, style = StoicType.PageTitle, color = StoicColors.Ink)
    Spacer(Modifier.height(8.dp))
    Text(message, style = StoicType.BodyLarge, color = StoicColors.Soft)
    Spacer(Modifier.height(22.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StoicButton(dismissText, onDismiss, Modifier.weight(1f), color = StoicButtonColor.Dark)
        StoicButton(confirmText, onConfirm, Modifier.weight(1f), color = StoicButtonColor.Sage)
    }
}

/**
 * Asks for one line of text: title (28/34), a [StoicTextField], then Cancel (dark) and
 * [confirmText] (sage, enabled once something is typed, unless [allowBlank]). Used for
 * "New category" and the Profile name.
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
    StoicDialogFrame(onDismiss) {
        Text(title, style = StoicType.PageTitle, color = StoicColors.Ink)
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
                Text(helper, style = StoicType.Label, color = StoicColors.Muted, modifier = Modifier.weight(1f))
                Text("${text.length} / $maxLength", style = StoicType.Label, color = StoicColors.Muted)
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StoicButton("Cancel", onDismiss, Modifier.weight(1f), color = StoicButtonColor.Dark)
            StoicButton(confirmText, { onConfirm(text) }, Modifier.weight(1f), enabled = ok)
        }
    }
}

@Preview(widthDp = 340)
@Composable
private fun StoicConfirmPreview() = StoicPreview {
    StoicDialogSurface { StoicConfirmContent(
        title = "Discard this session?",
        message = "Its video and two hours of focus time will be deleted. This can't be undone.",
        confirmText = "Discard",
        dismissText = "Keep it",
        onConfirm = {},
        onDismiss = {},
    ) }
}
