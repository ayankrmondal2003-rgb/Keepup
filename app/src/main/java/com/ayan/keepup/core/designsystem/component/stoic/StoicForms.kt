package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Labelled text field from Log in / Sign up: "Email" (SemiBold 13) 7 dp above a 53 dp
 * box (fill #F6F8F3, 1 dp border, radius 11, 15 dp side padding). A [password] field
 * hides its text and shows a "Show" / "Hide" link on the right.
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
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, style = StoicType.RowTitleSmall, color = StoicColors.Ink)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = StoicType.Input.copy(color = StoicColors.Ink),
            cursorBrush = SolidColor(StoicColors.Primary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(53.dp)
                        .clip(StoicShapes.Input)
                        .background(StoicColors.InputFill)
                        .border(1.dp, StoicColors.BorderForm, StoicShapes.Input)
                        .padding(horizontal = 15.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, style = StoicType.Input, color = StoicColors.MutedForm)
                        innerTextField()
                    }
                    if (password) {
                        Text(
                            if (revealed) "Hide" else "Show",
                            style = StoicType.LinkSmall,
                            color = StoicColors.Link,
                            modifier = Modifier.clickable(role = Role.Button) { revealed = !revealed },
                        )
                    }
                }
            },
        )
    }
}

/**
 * "Log in | Sign up" tabs: each half is 47 dp tall over a 2 dp underline (#42614C when
 * selected, #D7DFD5 otherwise); label SemiBold 14 (selected) or Medium 14.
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
                        color = if (selected) StoicColors.PrimaryDark else StoicColors.MutedForm,
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(StoicShapes.Pill)
                        .background(if (selected) StoicColors.Link else StoicColors.BorderForm),
                )
            }
        }
    }
}

/** A right-aligned SemiBold 13 link: "Forgot password?". */
@Composable
fun FormLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        style = StoicType.RowTitleSmall,
        color = StoicColors.Link,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

@Preview(widthDp = 390)
@Composable
private fun StoicFormsPreview() = StoicPreview(background = StoicColors.FormSheet) {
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
