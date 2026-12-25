package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Switch (Momentum): a 50×30 track (sage on, white 15% off) with a 24 dp thumb (dark on sage,
 * light grey when off), 3 dp from the edge. The touch area is at least 57×48.
 * Pass a null [onCheckedChange] when a parent row handles the tap (the switch then only shows the state).
 */
@Composable
fun StoicToggle(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    val track by animateColorAsState(if (checked) StoicColors.Accent else StoicColors.ToggleOff, tween(150), label = "track")
    val thumb by animateColorAsState(if (checked) StoicColors.OnPrimary else StoicColors.ToggleThumbOff, tween(150), label = "thumbColour")
    val thumbX by animateDpAsState(if (checked) 23.dp else 3.dp, tween(150), label = "thumb")
    Box(
        modifier = modifier
            // Its own tap target is at least 57×48; inside a row that toggles, only the drawn 50 dp.
            .sizeIn(minWidth = if (onCheckedChange != null) 57.dp else 50.dp, minHeight = StoicSpacing.MinTouchTarget)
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
                .size(width = 50.dp, height = 30.dp)
                .clip(StoicShapes.Pill)
                .background(track),
        ) {
            Box(
                Modifier
                    .offset(x = thumbX, y = 3.dp)
                    .size(24.dp)
                    .clip(StoicShapes.Pill)
                    .background(thumb),
            )
        }
    }
}

/**
 * A 66 dp preference row (drawing 03b): an [icon] (sage when on), the title (16/22) over a
 * description (13/17 Muted), with a [StoicToggle] on the right. The whole row toggles. A row
 * that isn't [enabled] is faded and can't be changed (Do Not Disturb before Android 10).
 */
@Composable
fun PreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (checked) StoicColors.Accent else StoicColors.Soft)
            Spacer(Modifier.width(13.dp))
        }
        // 8 dp before the switch (the drawing's 13 at 390 dp), so the detail fits one line on a 384 dp phone too.
        Column(Modifier.weight(1f).padding(top = 8.dp, bottom = 8.dp, end = 8.dp)) {
            Text(title, style = StoicType.RowTitle, color = StoicColors.Ink)
            Text(description, style = StoicType.Label, color = StoicColors.Muted)
        }
        // The whole row is the switch (one tap target for TalkBack), so the toggle only draws the state.
        StoicToggle(checked = checked, onCheckedChange = null)
    }
}

/**
 * The body of a bottom sheet (Momentum): the dark green ramp with 32 dp top corners and a light
 * top line, a 42×5 grabber, then the title (24/30) with a round close button on the right, then
 * [content] with 20 dp side padding. The caller places it at the bottom of the screen over a
 * [StoicColors.ScrimSheet].
 */
@Composable
fun StoicSheet(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** A line under the title (15/20 Soft), "Choose how long to pause recording." */
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .sheetSurface(StoicShapes.Sheet),
    ) {
        Box(Modifier.fillMaxWidth().height(30.dp), contentAlignment = Alignment.TopCenter) {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .width(42.dp)
                    .height(5.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicColors.Grabber),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = StoicSpacing.SheetHorizontal, end = StoicSpacing.SheetHorizontal, top = 4.dp),
            verticalAlignment = if (subtitle == null) Alignment.CenterVertically else Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = StoicType.SheetTitle, color = StoicColors.Ink)
                if (subtitle != null) Text(subtitle, style = StoicType.Body, color = StoicColors.Soft)
            }
            CloseButton(onClick = onClose, size = 44.dp)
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
        StoicButton("Done", onClick = {}, color = StoicButtonColor.Sage)
    }
}
