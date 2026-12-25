package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Labelled text field (Momentum): the label 7 dp above a 56 dp box (the darkest fill, a 1 dp
 * white 12% border that turns sage while the field has focus, radius 20, 16 dp side padding).
 * A [password] field hides its text and shows a "Show" / "Hide" link on the right.
 */
@Composable
fun StoicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = if (password) KeyboardType.Password else KeyboardType.Text,
    ),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    /** False: the text wraps onto up to four lines and the field grows (a session's note). */
    singleLine: Boolean = true,
    /** Lets a dialog put the cursor in the field (and open the keyboard) as it opens. */
    focusRequester: FocusRequester? = null,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // The text and cursor. Text that is already there (editing a title) starts with the cursor at
    // its end; when the caller changes or trims the text, the cursor moves to the end again.
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, style = StoicType.RowTitleSmall, color = StoicColors.Ink)
        BasicTextField(
            value = field,
            onValueChange = { next ->
                field = next
                if (next.text != value) onValueChange(next.text)
            },
            modifier = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 4,
            interactionSource = interaction,
            textStyle = StoicType.Input.copy(color = StoicColors.Ink),
            cursorBrush = SolidColor(StoicColors.Accent),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (singleLine) Modifier.height(56.dp) else Modifier.heightIn(min = 56.dp))
                        .clip(StoicShapes.Input)
                        .background(StoicColors.InputFill)
                        .border(1.dp, if (focused) StoicColors.Accent else StoicColors.BorderForm, StoicShapes.Input)
                        .padding(horizontal = 16.dp, vertical = if (singleLine) 0.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, style = StoicType.Input, color = StoicColors.Muted)
                        innerTextField()
                    }
                    if (password) {
                        Text(
                            if (revealed) "Hide" else "Show",
                            style = StoicType.LinkSmall,
                            color = StoicColors.Accent,
                            modifier = Modifier.clickable(role = Role.Button) { revealed = !revealed },
                        )
                    }
                }
            },
        )
    }
}

/**
 * Two underlined tabs: each half is 47 dp tall over a 2 dp underline (sage when selected, white
 * 12% otherwise); the label light when selected, softer otherwise.
 */
@Composable
fun UnderlineTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().selectableGroup()) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Column(
                Modifier
                    .weight(1f)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) }),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(47.dp), contentAlignment = Alignment.Center) {
                    Text(
                        label,
                        style = if (selected) StoicType.ButtonSmall else StoicType.TabUnselected,
                        color = if (selected) StoicColors.Ink else StoicColors.Soft,
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(StoicShapes.Pill)
                        .background(if (selected) StoicColors.Accent else StoicColors.BorderForm),
                )
            }
        }
    }
}

/** A sage link: "Forgot password?". */
@Composable
fun FormLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        style = StoicType.RowTitleSmall,
        color = StoicColors.Accent,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

@Preview(widthDp = 390)
@Composable
private fun StoicFormsPreview() = StoicPreview(background = StoicColors.Sheet) {
    var tab by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("secret") }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        UnderlineTabs(listOf("Log in", "Sign up"), tab, { tab = it })
        StoicTextField(email, { email = it }, label = "Email", placeholder = "you@example.com")
        StoicTextField(password, { password = it }, label = "Password", placeholder = "Enter your password", password = true)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { FormLink("Forgot password?", onClick = {}) }
    }
}
