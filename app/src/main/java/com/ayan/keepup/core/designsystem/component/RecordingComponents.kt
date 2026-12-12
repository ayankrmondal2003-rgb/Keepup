package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.designsystem.theme.RecordingColors

/** "● recording softly" — 7 dp blush dot + Inter 12 label, 7 dp gap. */
@Composable
fun RecordingIndicator(text: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(RecordingColors.RecDot))
        Text(text, style = FocusType.StatusPill, color = RecordingColors.RecLabel)
    }
}

/** Dark status pill: "screen resting · battery 64%" (8/14 padding, Inter 12). */
@Composable
fun RecordingStatusPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(FocusShapes.Pill)
            .background(RecordingColors.Surface)
            .padding(vertical = 8.dp, horizontal = 14.dp),
    ) {
        Text(text, style = FocusType.StatusPill, color = RecordingColors.Secondary)
    }
}

/**
 * Big timer "1:42:07": hours and minutes in light text, the ":seconds" part muted.
 * [mainPart] e.g. "1:42", [secondsPart] e.g. ":07".
 */
@Composable
fun RecordingTimerText(mainPart: String, secondsPart: String, modifier: Modifier = Modifier) {
    Text(
        text = buildAnnotatedString {
            append(mainPart)
            withStyle(SpanStyle(color = RecordingColors.Muted)) { append(secondsPart) }
        },
        style = FocusType.RecordingTimer,
        color = RecordingColors.Text,
        modifier = modifier,
    )
}

/** Outlined round control (pause/resume): 58 dp, 1 dp #3A3832 ring, 18 dp icon. */
@Composable
fun RecordingRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    iconSize: Dp = 18.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, RecordingColors.Outline, CircleShape)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = RecordingColors.Body, modifier = Modifier.size(iconSize))
    }
}

/** Main "end session" button: 72 dp sage-grey circle with a 20 dp dark rounded square. */
@Composable
fun RecordingStopButton(onClick: () -> Unit, modifier: Modifier = Modifier, contentDescription: String = "End session") {
    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(RecordingColors.Accent)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(RecordingColors.Background))
    }
}
