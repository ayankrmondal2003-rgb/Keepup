package com.ayan.keepup.feature.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ayan.keepup.core.designsystem.component.stoic.BadgeRing
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.MilestoneCard

/**
 * What a session that was just recorded reached (Phase 4 T6; not in Figma, shown as a phone
 * still): the first card big (ring with its badge, or a star for a record), any others as small
 * rows under it, then "Nice" (soft) and "Make a sticker" (dark, opens the Milestone sticker).
 */
@Composable
fun CelebrationDialog(cards: List<MilestoneCard>, onMakeSticker: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) { CelebrationContent(cards, onMakeSticker, onDismiss) }
}

@Composable
private fun CelebrationContent(cards: List<MilestoneCard>, onMakeSticker: () -> Unit, onDismiss: () -> Unit) {
    val first = cards.first()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.HeroCard)
            .background(StoicColors.Background)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BadgeRing(first.badge, 96.dp, ring = 2.5.dp, textStyle = StoicType.BadgeLarge)
        Spacer(Modifier.height(16.dp))
        Text(caption(first), style = StoicType.Overline, color = StoicColors.Primary)
        Spacer(Modifier.height(6.dp))
        Text(first.title, style = StoicType.SectionTitle, color = StoicColors.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(first.detail, style = StoicType.Body, color = StoicColors.Muted, textAlign = TextAlign.Center)
        if (cards.size > 1) {
            Spacer(Modifier.height(16.dp))
            StoicDivider()
            cards.drop(1).forEach { card ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BadgeRing(card.badge, 36.dp, textStyle = StoicType.LabelStrong)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(card.title, style = StoicType.RowTitleSmall, color = StoicColors.Ink)
                        Text(card.detail, style = StoicType.Label, color = StoicColors.Muted)
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StoicButton("Nice", onDismiss, Modifier.weight(1f), color = StoicButtonColor.Soft)
            StoicButton("Make a sticker", onMakeSticker, Modifier.weight(1f), color = StoicButtonColor.Dark)
        }
    }
}

private fun caption(card: MilestoneCard) = when (card.kind) {
    MilestoneCard.Kind.MILESTONE -> "MILESTONE"
    MilestoneCard.Kind.RECORD -> "NEW RECORD"
}

@Preview(widthDp = 360)
@Composable
private fun CelebrationPreview() = StoicTheme {
    CelebrationContent(
        listOf(
            MilestoneCard("hours_10", MilestoneCard.Kind.MILESTONE, "10h", "10 hours of focus", "Every minute on camera"),
            MilestoneCard("record_longest_session", MilestoneCard.Kind.RECORD, "", "Longest session yet", "2h 40m, up from 2h 05m"),
        ),
        onMakeSticker = {},
        onDismiss = {},
    )
}
