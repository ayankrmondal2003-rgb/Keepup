package com.ayan.keepup.feature.ranks

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.CloseButton
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.HeroCard
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.PillBadgeColor
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeader
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextInputDialog
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.usecase.LeaderRow

private enum class RanksDialog { NONE, GROUPS, CREATE, JOIN, LEAVE }

/** What the page's buttons do. */
private class RanksActions(
    val onSignIn: () -> Unit,
    val onTab: (RanksTab) -> Unit,
    val onOpenGroups: () -> Unit,
    val onCreate: () -> Unit,
    val onJoin: () -> Unit,
    val onInvite: (Group) -> Unit,
    val onDismissMessage: () -> Unit,
)

/**
 * Ranks (Figma "04 · Leaderboard", 15:14), on real study groups since Part C step 15a. Signed out:
 * the sign-in card (step 13). Signed in: "My groups" / "Global" chips; the selected group's card
 * (name ▾ opens the group list, the week, its invite code + Invite) and this week's ranking. The
 * "focusing now" line in Figma's card comes in step 15b; Global waits for App Check (owner's answer 7).
 */
@Composable
fun RanksScreen(onSignIn: () -> Unit, modifier: Modifier = Modifier, viewModel: RanksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf(RanksDialog.NONE) }
    val close = { dialog = RanksDialog.NONE }

    RanksContent(
        state,
        RanksActions(
            onSignIn = onSignIn,
            onTab = viewModel::selectTab,
            onOpenGroups = { dialog = RanksDialog.GROUPS },
            onCreate = { dialog = RanksDialog.CREATE },
            onJoin = { dialog = RanksDialog.JOIN },
            onInvite = { group ->
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, inviteMessage(group))
                try {
                    context.startActivity(Intent.createChooser(send, "Invite friends to ${group.name}"))
                } catch (_: ActivityNotFoundException) {
                    // Every phone has the share sheet; nothing to do without one.
                }
            },
            onDismissMessage = viewModel::dismissMessage,
        ),
        modifier,
    )

    val groups = (state.groups as? Live.Ready)?.value.orEmpty()
    when (dialog) {
        RanksDialog.NONE -> Unit
        RanksDialog.GROUPS -> GroupsDialog(
            groups = groups,
            selected = state.selected,
            onPick = { viewModel.selectGroup(it.id); close() },
            onCreate = { dialog = RanksDialog.CREATE },
            onJoin = { dialog = RanksDialog.JOIN },
            onLeave = { dialog = RanksDialog.LEAVE },
            onDismiss = close,
        )
        RanksDialog.CREATE -> StoicTextInputDialog(
            title = "New group",
            label = "Group name",
            placeholder = "Night Owls",
            confirmText = "Create",
            maxLength = Group.MAX_NAME_LENGTH,
            helper = whoSeesWhat(state.myName),
            onConfirm = { viewModel.create(it); close() },
            onDismiss = close,
        )
        RanksDialog.JOIN -> StoicTextInputDialog(
            title = "Join a group",
            label = "Invite code",
            placeholder = "K7P2QM",
            confirmText = "Find group",
            // Room for a pasted invite message: the code is found inside it.
            maxLength = 300,
            capitalization = KeyboardCapitalization.Characters,
            onConfirm = { viewModel.findCode(it); close() },
            onDismiss = close,
        )
        RanksDialog.LEAVE -> state.selected?.let { group ->
            StoicConfirmDialog(
                title = "Leave ${group.name}?",
                message = leaveMessage(group),
                confirmText = "Leave",
                dismissText = "Stay",
                onConfirm = { viewModel.leave(group); close() },
                onDismiss = close,
            )
        }
    }
    state.activity.joinPreview?.let { preview ->
        StoicConfirmDialog(
            title = "Join ${preview.name}?",
            message = whoSeesWhat(state.myName),
            confirmText = "Join",
            dismissText = "Cancel",
            onConfirm = viewModel::confirmJoin,
            onDismiss = viewModel::cancelJoin,
        )
    }
}

@Composable
private fun RanksContent(state: RanksUiState, actions: RanksActions, modifier: Modifier = Modifier) {
    StoicTabPage(modifier, spacing = 17.dp) {
        ScreenHeader("Leaderboard", subtitle = "Compare focus time with your group.")
        if (state.account == null) {
            SignInCard(actions.onSignIn)
            Footer()
            return@StoicTabPage
        }
        SegmentedChips(listOf("My groups", "Global"), state.tab.ordinal, { actions.onTab(RanksTab.entries[it]) })
        val note = if (state.activity.busy) "One moment…" else state.activity.message
        if (note != null) MessageCard(note, onDismiss = actions.onDismissMessage.takeUnless { state.activity.busy })
        when (state.tab) {
            RanksTab.GLOBAL -> GlobalCard()
            RanksTab.GROUPS -> GroupsPart(state, actions)
        }
    }
}

@Composable
private fun GroupsPart(state: RanksUiState, actions: RanksActions) {
    when (val live = state.groups) {
        null, Live.Loading -> Text("Loading your groups…", style = StoicType.Label, color = StoicColors.Muted)
        is Live.Failed -> Text(groupsLoadProblemText(live.problem), style = StoicType.BodySmall, color = StoicColors.Muted)
        is Live.Ready -> {
            val group = state.selected
            if (live.value.isEmpty() || group == null) {
                NoGroupsCard(enabled = !state.activity.busy, actions)
                Footer()
            } else {
                GroupCard(group, state.week, actions)
                Board(group, state.board)
                Footer()
            }
        }
    }
}

/** Figma "Night Owls group" (32:218); the second line holds the invite code until 15b's "focusing now". */
@Composable
private fun GroupCard(group: Group, week: String, actions: RanksActions) {
    HeroCard(shape = StoicShapes.GroupCard, spacing = 12.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f, fill = false)
                    .clip(StoicShapes.LeaderRow)
                    .clickable(role = Role.Button, onClickLabel = "Your groups", onClick = actions.onOpenGroups)
                    .heightIn(min = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(StoicIcons.Group, contentDescription = null, tint = StoicColors.Primary)
                Text("${group.name} ▾", style = StoicType.RowTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Text(week, style = StoicType.LabelMedium, color = StoicColors.Muted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Invite code ${spacedCode(group.code)}", style = StoicType.LabelStrong, color = StoicColors.Primary)
            PillBadge("Invite", color = PillBadgeColor.OnTint, onClick = { actions.onInvite(group) })
        }
    }
}

/** Figma "Weekly group rankings" (32:230). */
@Composable
private fun Board(group: Group, board: Live<List<LeaderRow>>?) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionHeader("This week", action = memberCountText(group.memberCount))
        when (board) {
            null, Live.Loading -> Text("Loading…", style = StoicType.Label, color = StoicColors.Muted, modifier = Modifier.padding(9.dp))
            is Live.Failed -> Text(
                groupsLoadProblemText(board.problem),
                style = StoicType.BodySmall,
                color = StoicColors.Muted,
                modifier = Modifier.padding(9.dp),
            )
            is Live.Ready -> board.value.forEachIndexed { index, row ->
                // Figma: a divider between rows, none next to the highlighted "You" row.
                val previous = board.value.getOrNull(index - 1)
                if (previous != null && !previous.isMe && !row.isMe) StoicDivider()
                LeaderRowItem(row)
            }
        }
    }
}

@Composable
private fun LeaderRowItem(row: LeaderRow) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.LeaderRow)
            .then(if (row.isMe) Modifier.background(StoicColors.Tint) else Modifier)
            .padding(horizontal = 9.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(rankLabel(row.rank), style = StoicType.LabelMedium, color = StoicColors.Muted, modifier = Modifier.width(20.dp))
            Text(
                row.name,
                style = if (row.isMe) StoicType.RowTitleSmall else StoicType.RowName,
                color = StoicColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (row.isMe) Text("You", style = StoicType.CaptionStrong, color = StoicColors.Primary)
        }
        Spacer(Modifier.width(10.dp))
        Text(leaderTime(row.seconds), style = StoicType.RowTitleSmall, color = StoicColors.Primary)
    }
}

@Composable
private fun NoGroupsCard(enabled: Boolean, actions: RanksActions) {
    HeroCard(shape = StoicShapes.GroupCard, spacing = 12.dp) {
        CardTitle("Study groups")
        Text(NO_GROUPS_TEXT, style = StoicType.BodySmall, color = StoicColors.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StoicButton("Create a group", actions.onCreate, Modifier.weight(1f), enabled = enabled)
            // Outline, not Soft: a Soft button is the card's own green and would vanish on it.
            StoicButton("Join with a code", actions.onJoin, Modifier.weight(1f), color = StoicButtonColor.Outline, enabled = enabled)
        }
    }
}

@Composable
private fun GlobalCard() {
    HeroCard(shape = StoicShapes.GroupCard, spacing = 12.dp) {
        CardTitle(GLOBAL_COMING_TITLE)
        Text(GLOBAL_COMING_TEXT, style = StoicType.BodySmall, color = StoicColors.Muted)
    }
}

@Composable
private fun SignInCard(onSignIn: () -> Unit) {
    HeroCard(shape = StoicShapes.GroupCard, spacing = 12.dp) {
        CardTitle("Sign in to compare with friends")
        Text(
            "Groups and the weekly leaderboard need an account. Recording, time-lapses and your own stats work without one.",
            style = StoicType.BodySmall,
            color = StoicColors.Muted,
        )
        StoicButton("Sign in", onClick = onSignIn)
    }
}

@Composable
private fun CardTitle(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(StoicIcons.Group, contentDescription = null, tint = StoicColors.Primary)
        Text(text, style = StoicType.RowTitle, color = StoicColors.Ink)
    }
}

@Composable
private fun MessageCard(text: String, onDismiss: (() -> Unit)?) {
    ContentCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
        Text(
            text,
            style = StoicType.BodySmallMedium,
            color = StoicColors.Ink,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
        )
        if (onDismiss != null) CloseButton(onClick = onDismiss, small = true)
    }
}

@Composable
private fun Footer() {
    Text("Ranked by focus time. Resets every Monday.", style = StoicType.Label, color = StoicColors.Muted)
}

/**
 * The user's groups (not in Figma; same look as the Stoic dialogs): each with its member count,
 * the picked one ticked; then making or joining another, and leaving the picked one.
 */
@Composable
private fun GroupsDialog(
    groups: List<Group>,
    selected: Group?,
    onPick: (Group) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(StoicShapes.HeroCard).background(StoicColors.Background).padding(20.dp)) {
            Text("Your groups", style = StoicType.SectionTitle, color = StoicColors.Ink)
            Spacer(Modifier.height(8.dp))
            // Up to 10 groups: scrolls when the screen is short.
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                groups.forEachIndexed { index, group ->
                    if (index > 0) StoicDivider()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onPick(group) }
                            .heightIn(min = 52.dp)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(group.name, style = StoicType.RowTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(memberCountText(group.memberCount), style = StoicType.Label, color = StoicColors.Muted)
                        }
                        if (group.id == selected?.id) {
                            Icon(StoicIcons.Check, contentDescription = "Shown now", tint = StoicColors.Primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Create a group", onCreate, Modifier.weight(1f), color = StoicButtonColor.Soft)
                StoicButton("Join with a code", onJoin, Modifier.weight(1f), color = StoicButtonColor.Soft)
            }
            if (selected != null) {
                Text(
                    "Leave ${selected.name}",
                    style = StoicType.LinkSmall,
                    color = StoicColors.Muted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clickable(role = Role.Button, onClick = onLeave)
                        .heightIn(min = 48.dp)
                        .padding(vertical = 16.dp),
                )
            }
        }
    }
}

private val previewActions = RanksActions({}, {}, {}, {}, {}, {}, {})
private val previewGroup = Group("g1", "Night Owls", "K7P2QM", memberCount = 6)

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksSignedOutPreview() = StoicTheme { RanksContent(RanksUiState(), previewActions) }

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksNoGroupsPreview() = StoicTheme {
    RanksContent(RanksUiState(account = Account("me", "Jamie Chen", null), groups = Live.Ready(emptyList())), previewActions)
}

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksBoardPreview() = StoicTheme {
    val names = listOf("Leo" to 116_100L, "Maya" to 108_600L, "Priya" to 99_900L, "Noah Kim" to 90_300L, "Jamie Chen" to 88_800L, "Sam Rivera" to 83_400L)
    val rows = names.mapIndexed { i, (name, seconds) -> LeaderRow(i + 1, "u$i", name, seconds, isMe = i == 4) }
    RanksContent(
        RanksUiState(
            account = Account("u4", "Jamie Chen", null),
            groups = Live.Ready(listOf(previewGroup)),
            selected = previewGroup,
            board = Live.Ready(rows),
            week = "Dec 21–27",
        ),
        previewActions,
    )
}
