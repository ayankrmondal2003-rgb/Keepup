package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.designsystem.theme.RecordingColors

/**
 * Sticky note: butter (Home to-do) or dark (recording intention). Slightly rotated,
 * with a rounder bottom-right corner. Rotation, like CSS `transform`, doesn't affect layout.
 *
 * @param maxContentWidth CSS `max-width` of the *content* (padding is added outside it).
 */
@Composable
fun StickyNote(
    modifier: Modifier = Modifier,
    color: Color = FocusColors.Butter,
    shape: Shape = FocusShapes.StickyNote,
    rotationDegrees: Float = -1f,
    contentPadding: PaddingValues = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
    maxContentWidth: Dp = Dp.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .rotate(rotationDegrees)
            .clip(shape)
            .background(color)
            .padding(contentPadding)
            .widthIn(max = maxContentWidth),
        content = content,
    )
}

/**
 * One to-do on the butter sticky note: 15 dp rounded checkbox (1.5 dp brown border,
 * filled with a ✓ when done) + Inter 13 label, struck through when done.
 * The whole row is the tap target.
 */
@Composable
fun TodoRow(
    label: String,
    done: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Optional long-press action (Home uses it to show the remove buttons). */
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    /** Optional content at the end of the row, e.g. a remove button. */
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = if (onLongClick == null) {
        Modifier.toggleable(value = done, role = Role.Checkbox, onValueChange = onToggle)
    } else {
        // toggleable() has no long-press, so use combinedClickable and describe the
        // checkbox state for TalkBack ourselves.
        Modifier
            .combinedClickable(
                role = Role.Checkbox,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
                onClick = { onToggle(!done) },
            )
            .semantics { toggleableState = ToggleableState(done) }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp)
            .then(interaction),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(15.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (done) FocusColors.ButterInk else Color.Transparent)
                .border(1.5.dp, FocusColors.ButterInk, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Text("✓", style = FocusType.Caption.copy(fontSize = 11.sp, lineHeight = 11.sp), color = FocusColors.Butter)
        }
        Text(
            text = label,
            style = FocusType.Body.copy(textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None),
            color = FocusColors.Ink,
            modifier = if (trailing != null) Modifier.weight(1f) else Modifier,
        )
        trailing?.invoke()
    }
}

@Preview(widthDp = 390)
@Composable
private fun StickyNotePreview() = PreviewSurface {
    val done = remember { mutableStateListOf(true, true, false) }
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        StickyNote(Modifier.width(220.dp)) {
            Text("to-do today", style = FocusType.HandHeading, color = FocusColors.Ink, modifier = Modifier.padding(bottom = 4.dp))
            listOf("ch. 7 notes", "20 problems", "revise formulas").forEachIndexed { i, label ->
                TodoRow(label, done[i], { done[i] = it })
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun DarkStickyNotePreview() = PreviewSurface(dark = true) {
    StickyNote(
        color = RecordingColors.Surface,
        shape = FocusShapes.StickyNoteDark,
        rotationDegrees = -1.5f,
        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
        maxContentWidth = 280.dp,
    ) {
        Text(
            "finish ch. 7 and 20 problems. you've got this.",
            style = FocusType.HandNote,
            color = RecordingColors.Text,
            textAlign = TextAlign.Center,
        )
    }
}
