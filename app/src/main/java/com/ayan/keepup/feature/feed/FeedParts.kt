package com.ayan.keepup.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.HeadingNote
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.raisedFill
import com.ayan.keepup.core.designsystem.icon.KitFill
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.feature.ranks.Initial

/** What the Friends part's buttons do. */
class FriendsActions(
    /** People page: the follow link, followers and following. */
    val onOpenPeople: () -> Unit = {},
    /** A friend's page (S1). */
    val onOpenPerson: (uid: String, name: String) -> Unit = { _, _ -> },
    /** S3: give kudos, or take them back when the user already gave them. */
    val onKudos: (FeedCardUi) -> Unit = {},
)

/**
 * Ranks → Friends (S2, not drawn: the Momentum cards). The heading, the offline line, a card per
 * shared session newest first, and the note that the user's own sessions aren't shared.
 */
@Composable
fun FriendsPart(ui: FriendsUi, actions: FriendsActions) {
    SectionHeading(FEED_HEADING, Modifier.padding(top = 26.dp)) { HeadingNote(FEED_HEADING_NOTE) }
    ui.offlineLine?.let { OfflineCard(it) }
    when {
        ui.loading && ui.cards.isEmpty() -> FeedLine(FEED_LOADING)
        ui.followingCount == 0 -> FollowCard(actions.onOpenPeople)
        ui.cards.isEmpty() && ui.offlineLine == null -> NothingCard()
        else -> ui.cards.forEach { card ->
            FeedCard(card, Modifier.padding(top = 12.dp), onKudos = { actions.onKudos(card) }) { actions.onOpenPerson(card.uid, card.name) }
        }
    }
    if (ui.sharingOff) FeedLine(FEED_SHARING_OFF)
}

/**
 * One shared session: who and when ("Ana · Today · Evening"), the category, the title, focus /
 * pauses / breaks, and the focus chart. Read by TalkBack as one line.
 */
@Composable
internal fun FeedCard(card: FeedCardUi, modifier: Modifier = Modifier, onKudos: (() -> Unit)? = null, onOpenPerson: (() -> Unit)? = null) {
    // A tap opens the person's page (S1); TalkBack reads the card as one line with that action.
    val tap = if (onOpenPerson == null) Modifier else Modifier.clickable(onClickLabel = "Open ${card.name}'s page", role = Role.Button, onClick = onOpenPerson)
    StoicCard(
        modifier.clip(StoicShapes.Card).then(tap).clearAndSetSemantics {
            contentDescription = feedCardDescription(card)
            if (onOpenPerson != null) {
                role = Role.Button
                onClick(label = "Open ${card.name}'s page") { onOpenPerson(); true }
            }
            // S3: the Kudos button inside the card, as one of TalkBack's actions on the card.
            if (onKudos != null) {
                customActions = listOf(CustomAccessibilityAction(kudosActionLabel(card.name, card.kudosGiven)) { onKudos(); true })
            }
        },
        spacing = 0.dp,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Initial(card.name, 40.dp, uid = card.uid)
            Column(Modifier.weight(1f)) {
                Text(card.name, style = StoicType.RowTitleStrong, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(card.whenLine, style = StoicType.Label, color = StoicColors.Soft, maxLines = 1)
            }
            PillBadge(card.category, compact = true)
        }
        Text(
            card.title,
            style = StoicType.SectionTitleSmall,
            color = StoicColors.Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 14.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Stat(card.focus, "Focus", Modifier.weight(1f))
            Box(Modifier.size(1.dp, 30.dp).background(StoicColors.DividerSoft))
            Stat(card.pauses.toString(), if (card.pauses == 1) "Pause" else "Pauses", Modifier.weight(1f).padding(start = 14.dp))
            Box(Modifier.size(1.dp, 30.dp).background(StoicColors.DividerSoft))
            Stat(if (card.breakMinutes > 0) "${card.breakMinutes} min" else "0", "Breaks", Modifier.weight(1f).padding(start = 14.dp))
        }
        StoicDivider(Modifier.padding(top = 14.dp))
        FocusBlocks(card.blocks, Modifier.padding(top = 14.dp))
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text("Start", style = StoicType.Label, color = StoicColors.Muted, modifier = Modifier.weight(1f))
            Text("Focus chart", style = StoicType.Label, color = StoicColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text("End", style = StoicType.Label, color = StoicColors.Muted, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
        if (onKudos != null) {
            StoicDivider(Modifier.padding(top = 14.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    feedKudosLine(card.kudosCount, card.kudosGiven),
                    style = StoicType.Label,
                    color = StoicColors.Soft,
                    maxLines = 2,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                KudosButton(card.kudosGiven, onKudos)
            }
        }
    }
}

/**
 * S3's Kudos pill (not drawn): a raised pill with the thumb's outline, or once given the sound
 * tiles' picked look (tint + Accent ring) with the thumb filled, so it doesn't rely on colour alone.
 */
@Composable
private fun KudosButton(given: Boolean, onClick: () -> Unit) {
    val shape = StoicShapes.Pill
    val tint = if (given) StoicColors.Accent else StoicColors.Ink
    Box(
        Modifier.heightIn(min = StoicSpacing.MinTouchTarget).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(40.dp)
                .then(
                    if (given) Modifier.clip(shape).background(StoicColors.Tint).border(1.5.dp, StoicColors.Accent, shape)
                    else Modifier.raisedFill(shape).border(1.dp, StoicColors.RaisedRing, shape),
                )
                .padding(start = 14.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (given) StoicIcons.kitFilled(KitFill.Kudos, 18f) else StoicIcons.kit(KitIcon.Kudos, 18f, 1.7f),
                contentDescription = null,
                tint = tint,
            )
            Text(KUDOS_BUTTON, style = StoicType.LabelStrong, color = tint, maxLines = 1)
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = StoicType.ListValue, color = StoicColors.Ink, maxLines = 1)
        Text(label, style = StoicType.Label, color = StoicColors.Muted, maxLines = 1)
    }
}

/**
 * The focus chart (T5's sticker, small): 12 equal blocks of the session, each filled from the
 * bottom with its share of focus. Start and End only: no clock times (the owner).
 */
@Composable
private fun FocusBlocks(blocks: List<Float>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(38.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        blocks.forEach { share ->
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(StoicColors.SegmentOff),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (share > 0f) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(share.coerceIn(0.08f, 1f)).clip(RoundedCornerShape(5.dp)).background(StoicColors.Accent))
                }
            }
        }
    }
}

/**
 * S3, the studio's row under "Shared with followers": "Kudos from 3 people" over "Ana, Ben and
 * Cleo", the thumb in a tile; a tap opens [KudosListDialog].
 */
@Composable
fun KudosRow(kudos: StudioKudosUi, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(onClickLabel = "See who gave kudos", role = Role.Button, onClick = onOpen)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(14.dp)).background(StoicColors.TintTile), contentAlignment = Alignment.Center) {
            Icon(StoicIcons.kitFilled(KitFill.Kudos, 18f), contentDescription = null, tint = StoicColors.Accent)
        }
        Column(Modifier.weight(1f)) {
            Text(kudos.title, style = StoicType.ListValue, color = StoicColors.Ink)
            Text(kudos.names, style = StoicType.Label, color = StoicColors.Soft, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(StoicIcons.RowNext, contentDescription = null, tint = StoicColors.Muted)
    }
}

/** S3: everyone who gave kudos on the user's session [title], newest first, with the day. */
@Composable
fun KudosListDialog(kudos: StudioKudosUi, title: String, onClose: () -> Unit) {
    com.ayan.keepup.core.designsystem.component.stoic.StoicDialogFrame(onDismiss = onClose) {
        Text(KUDOS_LIST_TITLE, style = StoicType.PageTitle, color = StoicColors.Ink, modifier = Modifier.semantics { heading() })
        Text("On $title", style = StoicType.Body, color = StoicColors.Soft, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        Column(Modifier.padding(top = 14.dp)) {
            kudos.people.forEachIndexed { i, person ->
                if (i > 0) StoicDivider()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 60.dp).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Initial(person.name, 38.dp, uid = person.uid)
                    Text(person.name, style = StoicType.RowTitleStrong, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(person.dayLabel, style = StoicType.Label, color = StoicColors.Soft, maxLines = 1)
                }
            }
        }
        Text(KUDOS_LIST_NOTE, style = StoicType.Label, color = StoicColors.Muted, modifier = Modifier.padding(top = 12.dp))
        StoicButton("Close", onClose, color = StoicButtonColor.Dark, modifier = Modifier.padding(top = 18.dp))
    }
}

/** Following nobody: what the feed is, and the People page (the follow link). */
@Composable
private fun FollowCard(onOpenPeople: () -> Unit) {
    StoicCard(Modifier.padding(top = 12.dp), tinted = true, rim = true, spacing = 14.dp) {
        TileTitle(FEED_FOLLOW_TITLE)
        Text(FEED_FOLLOW_TEXT, style = StoicType.Body, color = StoicColors.Soft)
        StoicButton("Your follow link", onOpenPeople, color = StoicButtonColor.Dark, contentColor = StoicColors.Accent)
    }
}

/** Following people who haven't shared anything in 30 days. */
@Composable
private fun NothingCard() {
    StoicCard(Modifier.padding(top = 12.dp), tinted = true, rim = true, spacing = 14.dp) {
        TileTitle(FEED_NOTHING_TITLE)
        Text(FEED_NOTHING_TEXT, style = StoicType.Body, color = StoicColors.Soft)
    }
}

@Composable
private fun TileTitle(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(StoicColors.TintTile), contentAlignment = Alignment.Center) {
            Icon(StoicIcons.kit(KitIcon.People, 22f, 1.7f), contentDescription = null, tint = StoicColors.Accent)
        }
        Text(text, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f))
    }
}

/** "You're offline…" above the cards it kept. */
@Composable
private fun OfflineCard(text: String) {
    StoicCard(Modifier.padding(top = 12.dp), contentPadding = 16.dp) {
        Text(text, style = StoicType.BodySmallMedium, color = StoicColors.Ink)
    }
}

@Composable
private fun FeedLine(text: String) {
    Text(text, style = StoicType.Label, color = StoicColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
}
