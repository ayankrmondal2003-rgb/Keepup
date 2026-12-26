package com.ayan.keepup.feature.people

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.HeadingNote
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicAvatar
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicDialogFrame
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.component.stoic.avatarColors
import com.ayan.keepup.core.designsystem.component.stoic.stoicCard
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.feature.ranks.initialOf

/*
 * Tier 2 S1 (following), the screens. Nothing here is drawn in `ui design/momentum/`: they follow
 * Settings' pushed-page pattern (README 6) and wait for the owner's OK on stills.
 * People are found only through a study group's member card or a personal follow link (no search).
 */

/** People, from Profile's row or a follow link. */
@Composable
fun PeopleScreen(
    onBack: () -> Unit,
    onOpenPerson: (uid: String, name: String) -> Unit,
    onSignIn: () -> Unit,
    onOpenFriends: () -> Unit = {},
    viewModel: PeopleViewModel = hiltViewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val link by viewModel.followLink.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.shareRequests.collect { message ->
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
            try {
                context.startActivity(Intent.createChooser(send, "Share your follow link"))
            } catch (_: ActivityNotFoundException) {
                // No app can share text: nothing to do.
            }
        }
    }
    val shown = ui ?: PeopleUi(emptyList(), emptyList(), emptyList(), approveFollowers = true)
    PeopleContent(
        shown,
        PeopleActions(
            onBack = onBack,
            onTab = viewModel::selectTab,
            onOpenPerson = { uid ->
                val name = (shown.followers + shown.following + shown.requests).firstOrNull { it.uid == uid }?.name.orEmpty()
                onOpenPerson(uid, name)
            },
            onAccept = viewModel::accept,
            onDecline = viewModel::decline,
            onShareLink = viewModel::shareLink,
            onSignIn = onSignIn,
            onOpenFriends = onOpenFriends,
        ),
    )
    link?.let { FollowLinkDialog(it.card.uid, it.card.name, it.card.approvesFollowers, viewModel::followFromLink, viewModel::dismissLink) }
}

/** Someone's page, from a People list. */
@Composable
fun PersonScreen(onBack: () -> Unit, viewModel: PersonViewModel = hiltViewModel()) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    // Empty for the moment the follows load (they're usually cached already).
    val shown = ui ?: return
    PersonContent(
        shown,
        PersonActions(
            onBack = onBack,
            onFollow = viewModel::follow,
            onCancelRequest = viewModel::unfollow,
            onUnfollow = viewModel::unfollow,
            onRemoveFollower = viewModel::removeFollower,
        ),
    )
}

/** How this phone's user stands with someone. */
enum class FollowState { NOT_FOLLOWING, REQUESTED, FOLLOWING }

/** One person in a list: their name and, when they let you see it, "6h 20m this week · 5-day streak". */
data class PersonUi(val uid: String, val name: String, val line: String?)

data class PeopleUi(
    val followers: List<PersonUi>,
    val following: List<PersonUi>,
    val requests: List<PersonUi>,
    /** On (the default): each new follower waits for approval. */
    val approveFollowers: Boolean,
    val showFollowing: Boolean = false,
    /** A problem or what just happened ("Request sent…"), above the lists. */
    val message: String? = null,
    /** An action is on its way: Accept and Decline wait. */
    val busy: Boolean = false,
    /** Opened by a follow link while signed out: only the sign-in card. */
    val signedOut: Boolean = false,
)

internal class PeopleActions(
    val onBack: () -> Unit = {},
    val onTab: (following: Boolean) -> Unit = {},
    val onOpenPerson: (String) -> Unit = {},
    val onAccept: (String) -> Unit = {},
    val onDecline: (String) -> Unit = {},
    val onShareLink: () -> Unit = {},
    val onSignIn: () -> Unit = {},
    /** S2: Ranks on the Friends chip (the sessions people the user follows share). */
    val onOpenFriends: () -> Unit = {},
)

/**
 * People (opened from Profile's "12 followers · 8 following"): requests first when there are any,
 * Followers / Following, then your follow link.
 */
@Composable
internal fun PeopleContent(ui: PeopleUi, actions: PeopleActions) {
    StoicPushedPage("People", actions.onBack) {
        if (ui.signedOut) {
            // Not drawn (a follow link opened while signed out): the sign-in card, as Ranks has one.
            StoicCard(tinted = true, rim = true) {
                Text("Sign in to follow your friend", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.semantics { heading() })
                Text(
                    "Following needs an account, so your friend can see who follows them. Everything else in Stoic works without one.",
                    style = StoicType.BodySmall,
                    color = StoicColors.Soft,
                )
                StoicButton("Sign in", actions.onSignIn, color = StoicButtonColor.Dark)
            }
            return@StoicPushedPage
        }
        Text(
            "People who follow you see your name, this week's focus time, your streak and your total hours, and your sessions if you share them (Settings → Privacy). Never your videos or photos.",
            style = StoicType.BodySmall,
            color = StoicColors.Soft,
        )
        ui.message?.let { Text(it, style = StoicType.BodySmallMedium, color = StoicColors.Ink, modifier = Modifier.padding(top = 4.dp)) }
        if (ui.requests.isNotEmpty()) {
            SectionHeading("Follow requests", Modifier.padding(top = 10.dp)) { HeadingNote("${ui.requests.size}") }
            Column(Modifier.fillMaxWidth().stoicCard(StoicShapes.Card).padding(horizontal = 16.dp)) {
                ui.requests.forEachIndexed { i, person ->
                    if (i > 0) StoicDivider()
                    RequestRow(person, actions, enabled = !ui.busy)
                }
            }
        }
        SegmentedChips(
            listOf("Followers · ${ui.followers.size}", "Following · ${ui.following.size}"),
            selectedIndex = if (ui.showFollowing) 1 else 0,
            onSelect = { actions.onTab(it == 1) },
            modifier = Modifier.padding(top = 10.dp),
            height = 44.dp,
        )
        val list = if (ui.showFollowing) ui.following else ui.followers
        if (list.isEmpty()) {
            Text(
                if (ui.showFollowing) {
                    "You don't follow anyone yet. Open a friend from your study group, or ask them for their follow link."
                } else {
                    "Nobody follows you yet. Share your follow link with a friend."
                },
                style = StoicType.BodySmall,
                color = StoicColors.Soft,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            Column(Modifier.fillMaxWidth().stoicCard(StoicShapes.Card).padding(horizontal = 16.dp)) {
                list.forEachIndexed { i, person ->
                    if (i > 0) StoicDivider()
                    PersonRow(person) { actions.onOpenPerson(person.uid) }
                }
            }
        }
        if (ui.following.isNotEmpty()) {
            LinkCard(
                "See their sessions",
                "What the people you follow shared in the last 30 days",
                onClick = actions.onOpenFriends,
                modifier = Modifier.padding(top = 10.dp),
                icon = StoicIcons.kit(KitIcon.People, 22f, 1.7f),
            )
        }
        StoicCard(Modifier.padding(top = 10.dp), tinted = true, rim = true) {
            Text("Your follow link", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.semantics { heading() })
            Text(
                if (ui.approveFollowers) {
                    "Send it to a friend so they can follow you. You approve each new follower."
                } else {
                    "Send it to a friend so they can follow you. Anyone with it can follow you at once."
                },
                style = StoicType.BodySmall,
                color = StoicColors.Soft,
            )
            StoicButton("Share your link", actions.onShareLink, color = StoicButtonColor.Dark, icon = StoicIcons.kit(KitIcon.Share, 18f, 1.6f))
        }
    }
}

@Composable
private fun PersonRow(person: PersonUi, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StoicAvatar(initialOf(person.name), size = 42.dp, colors = avatarColors(person.uid, isMe = false))
        Column(Modifier.weight(1f)) {
            Text(person.name, style = StoicType.RowTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            person.line?.let { Text(it, style = StoicType.Label, color = StoicColors.Soft, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        Icon(StoicIcons.RowNext, contentDescription = null, tint = StoicColors.Muted)
    }
}

@Composable
private fun RequestRow(person: PersonUi, actions: PeopleActions, enabled: Boolean = true) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            StoicAvatar(initialOf(person.name), size = 42.dp, colors = avatarColors(person.uid, isMe = false))
            Column(Modifier.weight(1f)) {
                Text(person.name, style = StoicType.RowTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Wants to follow you", style = StoicType.Label, color = StoicColors.Soft)
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Dark with Accent text, not sage: the page keeps at most one sage button (README).
            StoicButton("Accept", { actions.onAccept(person.uid) }, Modifier.weight(1f), color = StoicButtonColor.Dark, height = 44.dp, contentColor = StoicColors.Accent, enabled = enabled)
            StoicButton("Decline", { actions.onDecline(person.uid) }, Modifier.weight(1f), color = StoicButtonColor.Dark, height = 44.dp, enabled = enabled)
        }
    }
}

/** Someone else's page: what they let you see, and the follow button. */
data class PersonPageUi(
    val uid: String,
    val name: String,
    val follow: FollowState,
    val followsYou: Boolean,
    /** Null until you may see them (a private account you don't follow yet). */
    val stats: List<Pair<String, String>>?,
    val approvesFollowers: Boolean,
    val message: String? = null,
    val busy: Boolean = false,
)

internal class PersonActions(
    val onBack: () -> Unit = {},
    val onFollow: () -> Unit = {},
    val onCancelRequest: () -> Unit = {},
    val onUnfollow: () -> Unit = {},
    val onRemoveFollower: () -> Unit = {},
)

@Composable
internal fun PersonContent(ui: PersonPageUi, actions: PersonActions) {
    StoicPushedPage(ui.name, actions.onBack) {
        StoicCard(tinted = true, rim = true, spacing = 0.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                StoicAvatar(initialOf(ui.name), size = 62.dp, colors = avatarColors(ui.uid, isMe = false))
                Column(Modifier.weight(1f)) {
                    Text(ui.name, style = StoicType.Name, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (ui.approvesFollowers) "Approves each follower" else "Anyone with their link can follow",
                        style = StoicType.BodySmall,
                        color = StoicColors.Soft,
                    )
                }
                if (ui.followsYou) PillBadge("Follows you")
            }
            Box(Modifier.padding(top = 18.dp)) { StoicDivider() }
            val stats = ui.stats
            if (stats == null) {
                Text(
                    if (ui.follow == FollowState.NOT_FOLLOWING && !ui.approvesFollowers) {
                        "Follow ${ui.name} to see their focus time this week, their streak and their total hours here."
                    } else {
                        "Once ${ui.name} accepts, you'll see their focus time this week, their streak and their total hours here."
                    },
                    style = StoicType.BodySmall,
                    color = StoicColors.Soft,
                    modifier = Modifier.padding(top = 16.dp),
                )
            } else {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 16.dp)) {
                    stats.forEachIndexed { i, (value, label) ->
                        if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(StoicColors.DividerSoft))
                        Column(Modifier.weight(1f).padding(start = if (i > 0) 16.dp else 0.dp)) {
                            Text(value, style = StoicType.MetricValue, color = StoicColors.Ink, softWrap = false, maxLines = 1)
                            Text(label, style = StoicType.Label, color = StoicColors.Soft, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        ui.message?.let { Text(it, style = StoicType.BodySmallMedium, color = StoicColors.Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        when (ui.follow) {
            FollowState.NOT_FOLLOWING -> StoicButton(
                if (ui.approvesFollowers) "Ask to follow" else if (ui.followsYou) "Follow back" else "Follow",
                actions.onFollow,
                height = 56.dp,
                enabled = !ui.busy,
            )
            FollowState.REQUESTED -> {
                StoicButton("Cancel request", actions.onCancelRequest, color = StoicButtonColor.Dark, height = 56.dp, enabled = !ui.busy)
                Text("Request sent. ${ui.name} sees it on their Profile.", style = StoicType.BodySmall, color = StoicColors.Soft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            FollowState.FOLLOWING -> StoicButton("Unfollow", actions.onUnfollow, color = StoicButtonColor.Dark, height = 56.dp, enabled = !ui.busy)
        }
        if (ui.followsYou) QuietLink("Remove ${ui.name} from your followers", if (ui.busy) ({}) else actions.onRemoveFollower)
    }
}

@Composable
private fun QuietLink(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = StoicType.LinkSmall,
        color = StoicColors.Muted,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = StoicSpacing.MinTouchTarget)
            .padding(vertical = 14.dp),
    )
}

/** Opened by a follow link: who it belongs to and one button. */
@Composable
internal fun FollowLinkDialog(uid: String, name: String, approves: Boolean, onFollow: () -> Unit, onDismiss: () -> Unit) {
    StoicDialogFrame(onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            StoicAvatar(initialOf(name), size = 56.dp, colors = avatarColors(uid, isMe = false))
            Spacer(Modifier.height(12.dp))
            Text("Follow $name?", style = StoicType.PageTitle, color = StoicColors.Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                if (approves) {
                    "$name approves each follower. Once they accept, you'll see their weekly focus time, streak and total hours, and the sessions they share."
                } else {
                    "You'll see $name's weekly focus time, streak and total hours, and the sessions they share."
                },
                style = StoicType.Body,
                color = StoicColors.Soft,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            StoicButton(if (approves) "Ask to follow" else "Follow", onFollow)
            QuietLink("Not now", onDismiss)
        }
    }
}
