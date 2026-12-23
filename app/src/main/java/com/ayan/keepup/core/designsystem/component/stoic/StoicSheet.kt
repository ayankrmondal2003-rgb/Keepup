package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Switch from the preferences sheet: a 43×26 track (#3E5846 on, #D1DAD0 off) with an
 * 18 dp white thumb, 4 dp from the edge. The touch area is 57×48 like Figma's 57×46 hit box.
 * Pass a null [onCheckedChange] when a parent row handles the tap (the switch then only shows the state).
 */
@Composable
fun StoicToggle(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    val track by animateColorAsState(if (checked) StoicColors.Primary else StoicColors.ToggleOff, tween(150), label = "track")
    val thumbX by animateDpAsState(if (checked) 21.dp else 4.dp, tween(150), label = "thumb")
    Box(
        modifier = modifier
            .sizeIn(minWidth = 57.dp, minHeight = StoicSpacing.MinTouchTarget)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 43.dp, height = 26.dp)
                .clip(StoicShapes.Pill)
                .background(track),
        ) {
            Box(
                Modifier
                    .offset(x = thumbX, y = 4.dp)
                    .size(18.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicColors.Surface),
            )
        }
    }
}

/**
 * A 62 dp preference row: title (SemiBold 14) over a description (Regular 12), with a
 * [StoicToggle] on the right. The whole row toggles. A row that isn't [enabled] is faded
 * and can't be changed (a feature that is not built yet).
 */
@Composable
fun PreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = StoicType.RowTitle, color = StoicColors.Ink)
            Text(description, style = StoicType.BodySmall, color = StoicColors.Muted)
        }
        // The whole row is the switch (one tap target for TalkBack), so the toggle only draws the state.
        StoicToggle(checked = checked, onCheckedChange = null)
    }
}

/**
 * The body of a bottom sheet: #F8F8F2 with 26 dp top corners, a 40×4 grabber, then the
 * title (Medium 25) with a round close button on the right, then [content] with 24 dp side
 * padding. The caller places it at the bottom of the screen over a [StoicColors.ScrimSheet].
 */
@Composable
fun StoicSheet(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(StoicShapes.Sheet)
            .background(StoicColors.Background),
    ) {
        Box(Modifier.fillMaxWidth().height(30.dp), contentAlignment = Alignment.TopCenter) {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicColors.Grabber),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = StoicSpacing.SheetHorizontal, end = StoicSpacing.SheetHorizontal, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = StoicType.SheetTitle, color = StoicColors.Ink, modifier = Modifier.weight(1f))
            CloseButton(onClick = onClose)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = StoicSpacing.SheetHorizontal)
                .padding(top = 16.dp, bottom = 12.dp)
                // The sheet runs under the system navigation bar; keep its content above it.
                .windowInsetsPadding(WindowInsets.navigationBars),
            content = content,
        )
    }
}

/** A short titled point in an explanation: the Do Not Disturb and Lock mode sheets, sign-in. */
@Composable
fun SheetPoint(title: String, text: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = StoicType.RowTitle, color = StoicColors.Ink)
        Text(text, style = StoicType.BodySmall, color = StoicColors.Muted)
    }
}

@Preview(widthDp = 390)
@Composable
private fun StoicSheetPreview() = StoicPreview(background = StoicColors.ScrimSheet, padding = 0.dp) {
    var dnd by remember { mutableStateOf(true) }
    var lock by remember { mutableStateOf(false) }
    var dim by remember { mutableStateOf(true) }
    StoicSheet("Recording preferences", onClose = {}) {
        PreferenceRow("Do Not Disturb", "Silence notifications while recording", dnd, { dnd = it })
        StoicDivider(color = StoicColors.DividerSoft)
        PreferenceRow("Lock mode", "Stay on the recording screen", lock, { lock = it })
        StoicDivider(color = StoicColors.DividerSoft)
        PreferenceRow("Dim screen", "Save battery on long sessions", dim, { dim = it })
        Box(Modifier.height(16.dp))
        StoicButton("Done", onClick = {}, color = StoicButtonColor.Green)
    }
}
