package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.Arrangement
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusType

/**
 * Builds a title where one word is italic and coloured, e.g.
 * `accentTitle("Set the mood", "mood")` → "Set the *mood*".
 */
fun accentTitle(text: String, accent: String, accentColor: Color = FocusColors.Sage): AnnotatedString =
    buildAnnotatedString {
        val start = text.indexOf(accent)
        if (start < 0) {
            append(text)
            return@buildAnnotatedString
        }
        append(text.substring(0, start))
        withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = accentColor)) { append(accent) }
        append(text.substring(start + accent.length))
    }

/** Screen title in Fraunces with an italic accent word. */
@Composable
fun AccentTitle(
    text: String,
    accent: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    accentColor: Color = FocusColors.Sage,
) {
    Text(accentTitle(text, accent, accentColor), style = style, color = FocusColors.Ink, modifier = modifier)
}

/** Small muted field label above a group of controls ("timer", "subject", "style"). */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = FocusType.Label, color = FocusColors.Muted, modifier = modifier)
}

/**
 * Section header: italic Fraunces title on the left, optional link on the right,
 * aligned on the text baseline (CSS `align-items: baseline`).
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(title, style = FocusType.SectionTitle, color = FocusColors.Ink, modifier = Modifier.alignByBaseline())
        if (actionText != null) {
            TextLink(actionText, onClick = onAction, modifier = Modifier.alignByBaseline())
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 390)
@Composable
private fun TextBitsPreview() = PreviewSurface {
    androidx.compose.foundation.layout.Column {
        AccentTitle("Good afternoon, you", "you", FocusType.TitleHome)
        AccentTitle("Study circle", "circle", FocusType.TitleHome, accentColor = FocusColors.CircleAccent)
        FieldLabel("timer")
        SectionHeader("today's pages", actionText = "see journal")
    }
}
