package com.ayan.keepup.feature.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.celebrationSurface
import com.ayan.keepup.core.designsystem.component.stoic.roundSage
import com.ayan.keepup.core.designsystem.icon.KitFill
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.KeepUiScale
import com.ayan.keepup.core.designsystem.theme.LightBarIconsWhileShown
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.MilestoneCard

/**
 * What a session that was just recorded reached (Phase 4 T6), drawing 04f: a 104 dp round sage
 * disc with a star (a record) or the badge ("10h", a milestone), "New record" / "Milestone", the
 * title and the detail; any further cards as small rows; then "Make a sticker" (sage, opens the
 * Milestone sticker) over "Nice" (dark). 20 dp from the screen's sides.
 */
@Composable
fun CelebrationDialog(cards: List<MilestoneCard>, onMakeSticker: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LightBarIconsWhileShown()
        KeepUiScale { CelebrationContent(cards, onMakeSticker, onDismiss, Modifier.padding(horizontal = 20.dp)) }
    }
}

@Composable
private fun CelebrationContent(cards: List<MilestoneCard>, onMakeSticker: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val first = cards.first()
    val shape = StoicShapes.Dialog
    Column(
        modifier
            .fillMaxWidth()
            .dropShadow(shape, Shadow(radius = 80.dp, color = StoicSurfaces.CelebrationShadow, offset = DpOffset(0.dp, 30.dp)))
            .celebrationSurface(shape)
            .padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StarDisc(first)
        Spacer(Modifier.height(26.dp))
        Text(caption(first), style = StoicType.StatusStrong, color = StoicColors.Accent)
        Spacer(Modifier.height(4.dp))
        Text(first.title, style = StoicType.PageTitle, color = StoicColors.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(7.dp))
        Text(first.detail, style = StoicType.BodyLarge, color = StoicColors.Soft, textAlign = TextAlign.Center)
        if (cards.size > 1) {
            Spacer(Modifier.height(18.dp))
            StoicDivider()
            cards.drop(1).forEach { card ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SmallBadge(card)
                    Column(Modifier.weight(1f)) {
                        Text(card.title, style = StoicType.RowTitle, color = StoicColors.Ink)
                        Text(card.detail, style = StoicType.Label, color = StoicColors.Soft)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StoicButton("Make a sticker", onMakeSticker, Modifier.fillMaxWidth(), color = StoicButtonColor.Sage, height = 54.dp)
            StoicButton("Nice", onDismiss, Modifier.fillMaxWidth(), color = StoicButtonColor.Dark, height = 54.dp)
        }
    }
}

/** The 104 dp round sage disc: a 9 dp sage ring round it and a wide glow; a star for a record, else the badge. */
@Composable
private fun StarDisc(card: MilestoneCard) {
    Box(
        Modifier
            .size(104.dp)
            .dropShadow(CircleShape, Shadow(radius = 60.dp, color = StoicSurfaces.StarGlow))
            .dropShadow(CircleShape, Shadow(radius = 0.dp, spread = 9.dp, color = StoicSurfaces.StarHalo))
            .clip(CircleShape)
            .roundSage(0.38f),
        contentAlignment = Alignment.Center,
    ) {
        if (card.kind == MilestoneCard.Kind.RECORD) {
            Icon(StoicIcons.kitFilled(KitFill.Star, 50f), contentDescription = null, tint = StoicColors.OnPrimary)
        } else {
            Text(card.badge, style = StoicType.BadgeLarge, color = StoicColors.OnPrimary, maxLines = 1)
        }
    }
}

/** A further card's badge: 36 dp, sage ring, the badge or a small star. */
@Composable
private fun SmallBadge(card: MilestoneCard) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(StoicColors.BadgeFill).border(2.dp, StoicColors.Accent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (card.kind == MilestoneCard.Kind.RECORD) {
            Icon(StoicIcons.kitFilled(KitFill.Star, 16f), contentDescription = null, tint = StoicColors.Accent)
        } else {
            Text(card.badge, style = StoicType.LabelStrong, color = StoicColors.Accent, maxLines = 1)
        }
    }
}

private fun caption(card: MilestoneCard) = when (card.kind) {
    MilestoneCard.Kind.MILESTONE -> "Milestone"
    MilestoneCard.Kind.RECORD -> "New record"
}

@Preview(widthDp = 390)
@Composable
private fun CelebrationPreview() = StoicTheme {
    CelebrationContent(
        listOf(
            MilestoneCard("record_longest_session", MilestoneCard.Kind.RECORD, "", "Longest session yet", "2h 40m, up from 2h 05m"),
            MilestoneCard("hours_10", MilestoneCard.Kind.MILESTONE, "10h", "10 hours of focus", "Every minute on camera"),
        ),
        onMakeSticker = {},
        onDismiss = {},
        modifier = Modifier.padding(20.dp),
    )
}
