package com.ayan.keepup.core.designsystem.component.stoic

import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * A section's title in the Momentum pages (the drawings' `h2`): 22/27 on the left, at least 32
 * tall, with something on the right: a [HeadingNote] ("Dec 14–20", "Resets every Monday") or a
 * [HeadingLink] ("+ Add goal", "Change").
 */
@Composable
fun SectionHeading(title: String, modifier: Modifier = Modifier, right: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = StoicType.SectionTitle, color = StoicColors.Ink, modifier = Modifier.weight(1f).semantics { heading() })
        right()
    }
}

/** A quiet note beside a section title: 14/19, [StoicColors.Muted]. */
@Composable
fun HeadingNote(text: String) {
    Text(text, style = StoicType.BodySmall, color = StoicColors.Muted, maxLines = 1)
}

/** A sage link beside a section title (14/19 Medium) with a 48 dp tall touch area round it. */
@Composable
fun HeadingLink(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Text(
        text,
        style = StoicType.BodySmallMedium,
        color = StoicColors.Accent,
        modifier = Modifier
            .clip(StoicShapes.Pill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = StoicSpacing.MinTouchTarget)
            .padding(horizontal = 6.dp, vertical = 14.dp),
    )
}
