package com.ayan.keepup.feature.ranks

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.ayan.keepup.feature.alerts.NotificationsSheet
import com.ayan.keepup.feature.alerts.SheetDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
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
import com.ayan.keepup.core.designsystem.component.stoic.StoicStepper
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextInputDialog
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.InboxNote
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.usecase.GroupGoalProgress
import com.ayan.keepup.domain.usecase.GoalShare
import com.ayan.keepup.domain.usecase.GroupGoals
import com.ayan.keepup.domain.usecase.GroupPresence
import com.ayan.keepup.domain.usecase.LeaderRow
import com.ayan.keepup.domain.usecase.Nudges

private enum class RanksDialog { NONE, GROUPS, CREATE, JOIN, LEAVE, GOAL }

/** What the page's buttons do (internal for the debug stills screen). */
internal class RanksActions(
    val onSignIn: () -> Unit,
    val onTab: (RanksTab) -> Unit,
    val onOpenGroups: () -> Unit,
    val onCreate: () -> Unit,
    val onJoin: () -> Unit,
    val onInvite: (Group) -> Unit,
    val onDismissMessage: () -> Unit,
    val onOpenMember: (String) -> Unit = {},
    val onNudge: (GroupMember) -> Unit = {},
    val onEditGoal: () -> Unit = {},
    val onCloseInbox: () -> Unit = {},
)

/**
 * Ranks (Figma "04 · Leaderboard", 15:14), on real study groups since Part C step 15. Signed out:
 * the sign-in card (step 13). Signed in: "My groups" / "Global" chips; cheers and nudges the user
 * got; the selected group's card (name ▾ opens the group list, the week, Figma's "3 focusing now"
 * line, the invite code + Invite); who's focusing (faces); this week's ranking (tap a friend to
 * cheer or nudge them); the group goal; a nudge suggestion. Global waits for App Check.
 */
@Composable
fun RanksScreen(onSignIn: () -> Unit, modifier: Modifier = Modifier, viewModel: RanksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf(RanksDialog.NONE) }
    var memberUid by rememberSaveable { mutableStateOf<String?>(null) }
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
            onOpenMember = { memberUid = it },
            onNudge = { member -> state.selected?.let { viewModel.nudge(it.id, member) } },
            onEditGoal = { dialog = RanksDialog.GOAL },
            onCloseInbox = viewModel::closeInbox,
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
            helper = whoSeesWhat(state.myName, state.myPrivate),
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
        RanksDialog.GOAL -> state.selected?.let { group ->
            GoalDialog(
                group = group,
                onSave = { hours -> viewModel.setGoal(group, hours); close() },
                onDismiss = close,
            )
        }
    }
    val member = memberUid?.let { state.live?.members?.get(it) }
    val group = state.selected
    if (member != null && group != null) {
        MemberDialog(
            member = member,
            state = state,
            onCheer = { viewModel.cheer(group.id, member); memberUid = null },
            onNudge = { viewModel.nudge(group.id, member); memberUid = null },
            onDismiss = { memberUid = null },
        )
    }
    state.activity.joinPreview?.let { preview ->
        StoicConfirmDialog(
            title = "Join ${preview.name}?",
            message = whoSeesWhat(state.myName, state.myPrivate),
            confirmText = "Join",
            dismissText = "Cancel",
            onConfirm = viewModel::confirmJoin,
            onDismiss = viewModel::cancelJoin,
        )
    }

    // Step 16: once in a group, the notifications sheet, then Android's dialog (Android 13+).
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.notificationPermissionAnswered()
    }
    val nothingElseOpen = dialog == RanksDialog.NONE && memberUid == null && state.activity.joinPreview == null && !state.activity.busy
    if (state.askNotifications && nothingElseOpen) {
        SheetDialog(onDismiss = { viewModel.answerNotifications(allow = false) }) {
            NotificationsSheet(
                onAllow = {
                    viewModel.answerNotifications(allow = true)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                onNotNow = { viewModel.answerNotifications(allow = false) },
            )
        }
    }
}

@Composable
internal fun RanksContent(state: RanksUiState, actions: RanksActions, modifier: Modifier = Modifier) {
    StoicTabPage(modifier, spacing = 17.dp) {
        ScreenHeader("Leaderboard", subtitle = "Compare focus time with your group.")
        if (state.account == null) {
            SignInCard(state.invitePending, actions.onSignIn)
            Footer(hint = false)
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
    if (state.inbox.isNotEmpty()) InboxCard(state.inbox, actions.onCloseInbox)
    when (val live = state.groups) {
        null, Live.Loading -> Text("Loading your groups…", style = StoicType.Label, color = StoicColors.Muted)
        is Live.Failed -> Text(groupsLoadProblemText(live.problem), style = StoicType.BodySmall, color = StoicColors.Muted)
        is Live.Ready -> {
            val group = state.selected
            if (live.value.isEmpty() || group == null) {
                NoGroupsCard(enabled = !state.activity.busy, actions)
                Footer(hint = false)
            } else {
                val groupLive = state.live
                val focusing = groupLive?.focusing.orEmpty()
                GroupCard(group, state.week, focusing, actions)
                if (focusing.isNotEmpty()) FocusingCard(focusing, actions.onOpenMember)
                Board(group, state.board, actions.onOpenMember)
                if (groupLive != null && groupLive.board is Live.Ready) {
                    GoalCard(group, groupLive.goal, groupLive.daysLeft, state.account?.uid, enabled = !state.activity.busy, actions.onEditGoal)
                    groupLive.nudge?.let { NudgeCard(it, enabled = !state.activity.busy, actions.onNudge) }
                }
                Footer(hint = group.memberCount > 1)
            }
        }
    }
}

/** Figma "Night Owls group" (32:218): name ▾ + week, "3 focusing now" + names; then the invite code + Invite. */
@Composable
private fun GroupCard(group: Group, week: String, focusing: List<FocusingFace>, actions: RanksActions) {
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
        // Figma's "Active group members" (32:225).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (focusing.isEmpty()) StoicColors.LiveDotIdle else StoicColors.LiveDot))
                if (focusing.isEmpty()) {
                    Text(NOBODY_FOCUSING, style = StoicType.Label, color = StoicColors.Muted)
                } else {
                    Text(focusingCountText(focusing.size), style = StoicType.LabelStrong, color = StoicColors.Primary)
                }
            }
            if (focusing.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
                Text(focusingNames(focusing), style = StoicType.Label, color = StoicColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Invite code ${spacedCode(group.code)}", style = StoicType.Label, color = StoicColors.Muted)
            PillBadge("Invite", color = PillBadgeColor.OnTint, onClick = { actions.onInvite(group) })
        }
    }
}

/** Who's focusing now (step 15b, the Study circle's "in the library now" in the Stoic look). */
@Composable
private fun FocusingCard(faces: List<FocusingFace>, onOpenMember: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader("Focusing now")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            faces.forEach { face ->
                Column(
                    Modifier
                        .width(68.dp)
                        .clip(StoicShapes.LeaderRow)
                        .then(if (face.isMe) Modifier else Modifier.clickable(role = Role.Button) { onOpenMember(face.uid) })
                        .padding(vertical = 4.dp)
                        .clearAndSetSemantics { contentDescription = "${if (face.isMe) "You" else face.name}, ${faceTimeText(face.todaySeconds)}" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Initial(face.name, 48.dp, ring = StoicColors.LiveDot)
                    Text(
                        if (face.isMe) "You" else face.name,
                        style = StoicType.BodySmallMedium,
                        color = StoicColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(faceTimeText(face.todaySeconds), style = StoicType.Caption, color = StoicColors.Muted, maxLines = 1)
                }
            }
        }
    }
}

/** A member's letter in a light green circle, with an optional ring. */
@Composable
internal fun Initial(name: String, size: Dp, ring: Color? = null) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(StoicColors.Tint)
            .then(if (ring != null) Modifier.border(2.dp, ring, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(initialOf(name), style = if (size >= 48.dp) StoicType.MetricValue else StoicType.RowTitle, color = StoicColors.Primary)
    }
}

/** Figma "Weekly group rankings" (32:230); other members' rows open the member dialog. */
@Composable
private fun Board(group: Group, board: Live<List<LeaderRow>>?, onOpenMember: (String) -> Unit) {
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
                LeaderRowItem(row, onClick = if (row.isMe) null else ({ onOpenMember(row.uid) }))
            }
        }
    }
}

@Composable
private fun LeaderRowItem(row: LeaderRow, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.LeaderRow)
            .then(if (row.isMe) Modifier.background(StoicColors.Tint) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Cheer or nudge", onClick = onClick) else Modifier)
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

/**
 * The group's weekly goal (step 15b; the Study circle's "96h of 120h together" in the Stoic look):
 * the total against the goal, a bar of everyone's shares with a legend, what's left. No goal yet:
 * a card that sets one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalCard(group: Group, goal: GroupGoalProgress?, daysLeft: Int, myUid: String?, enabled: Boolean, onEdit: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.Border, StoicShapes.Card)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (goal == null) "Group goal" else "GOAL THIS WEEK", style = if (goal == null) StoicType.RowTitle else StoicType.Overline,
                color = if (goal == null) StoicColors.Ink else StoicColors.Muted, modifier = Modifier.weight(1f))
            if (goal != null) {
                goalSetByText(goal.setByUid, goal.setByName, myUid)?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted, maxLines = 1) }
                Text(
                    "Change",
                    style = StoicType.LabelStrong,
                    color = StoicColors.Link,
                    modifier = Modifier
                        .clip(StoicShapes.LeaderRow)
                        .clickable(enabled = enabled, role = Role.Button, onClick = onEdit)
                        .heightIn(min = 32.dp)
                        .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                )
            }
        }
        if (goal == null) {
            Text(NO_GOAL_TEXT, style = StoicType.BodySmall, color = StoicColors.Muted)
            StoicButton("Set a goal", onEdit, color = StoicButtonColor.Soft, height = 44.dp, enabled = enabled)
            return@Column
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(leaderTime(goal.totalSeconds), style = StoicType.HeroNumber, color = StoicColors.Ink)
            Text(goalOfText(group.weeklyGoalHours), style = StoicType.Body, color = StoicColors.Muted, modifier = Modifier.padding(bottom = 7.dp))
        }
        GoalBar(goal)
        if (goal.shares.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                goal.shares.forEachIndexed { index, share ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(shareColor(share, index)))
                        Text(goalShareText(share.name, share.isMe, share.seconds), style = StoicType.Label, color = StoicColors.Muted)
                    }
                }
            }
        }
        Text(
            goalLeftText(goal.leftSeconds, daysLeft),
            style = if (goal.reached) StoicType.LabelStrong else StoicType.LabelMedium,
            color = if (goal.reached) StoicColors.Primary else StoicColors.Ink,
        )
    }
}

/** Each member's share of the goal, biggest first; past the goal it fills the whole bar. */
@Composable
private fun GoalBar(goal: GroupGoalProgress) {
    val whole = maxOf(goal.goalSeconds, goal.totalSeconds).coerceAtLeast(1).toFloat()
    val shape = RoundedCornerShape(5.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(shape)
            .background(StoicColors.Tint),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        goal.shares.forEachIndexed { index, share ->
            val fraction = share.seconds / whole
            if (fraction > 0f) Box(Modifier.weight(fraction).fillMaxHeight().background(shareColor(share, index)))
        }
        val rest = 1f - goal.totalSeconds / whole
        if (rest > 0f) Spacer(Modifier.weight(rest))
    }
}

private fun shareColor(share: GoalShare, index: Int): Color = when {
    share.isMe -> StoicColors.Primary
    share.uid == null -> StoicColors.ChartGuide
    else -> StoicColors.GoalShares[index % StoicColors.GoalShares.size]
}

/** "Meera hasn't focused yet today · Nudge" (step 15b; the Study circle's nudge card in the Stoic look). */
@Composable
private fun NudgeCard(member: GroupMember, enabled: Boolean, onNudge: (GroupMember) -> Unit) {
    ContentCard(spacing = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)) {
        Initial(member.name, 36.dp)
        Text(
            nudgeLine(member.name),
            style = StoicType.Body,
            color = StoicColors.Ink,
            modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
        )
        StoicButton(
            "Nudge",
            { onNudge(member) },
            Modifier.width(84.dp).align(Alignment.CenterVertically),
            height = 40.dp,
            enabled = enabled,
        )
    }
}

/** Cheers and nudges the user got (step 15b), until closed. */
@Composable
private fun InboxCard(notes: List<InboxNote>, onClose: () -> Unit) {
    ContentCard(
        spacing = Arrangement.spacedBy(10.dp),
        border = StoicColors.BorderSelected,
        contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Initial(notes.first().note.fromName, 36.dp, ring = StoicColors.LiveDot)
        Column(Modifier.weight(1f).align(Alignment.CenterVertically), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            inboxLines(notes).forEach { Text(it, style = StoicType.BodySmallMedium, color = StoicColors.Ink) }
            Text(inboxDetail(notes), style = StoicType.Label, color = StoicColors.Muted)
        }
        CloseButton(onClick = onClose, small = true)
    }
}

/** A friend's line (step 15b): their week and today, and Cheer / Send a nudge (one of each a day). */
@Composable
internal fun MemberDialog(member: GroupMember, state: RanksUiState, onCheer: () -> Unit, onNudge: () -> Unit, onDismiss: () -> Unit) {
    val live = state.live ?: return
    val now = live.nowMillis
    val todaySeconds = GroupPresence.todaySecondsNow(member, live.today, now)
    val weekSeconds = (live.board as? Live.Ready)?.value?.firstOrNull { it.uid == member.uid }?.seconds ?: 0L
    val focusing = GroupPresence.isFocusing(member, now)
    val cheered = state.sent(NoteType.CHEER, member.uid)
    val nudged = state.sent(NoteType.NUDGE, member.uid)
    val canNudge = state.account?.uid?.let { Nudges.canNudge(member, it, live.today, now) } == true
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(StoicShapes.HeroCard).background(StoicColors.Background).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Initial(member.name, 56.dp, ring = if (focusing) StoicColors.LiveDot else null)
            Spacer(Modifier.height(10.dp))
            Text(member.name, style = StoicType.SectionTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(memberStatsText(weekSeconds, todaySeconds, member.isPrivate), style = StoicType.Body, color = StoicColors.Muted, textAlign = TextAlign.Center)
            if (focusing) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(StoicColors.LiveDot))
                    Text("Focusing now", style = StoicType.LabelStrong, color = StoicColors.Primary)
                }
            }
            Spacer(Modifier.height(20.dp))
            StoicButton(if (cheered) "Cheered today" else "Cheer ${member.name} on", onCheer, enabled = !cheered && !state.activity.busy)
            if (canNudge || nudged) {
                Spacer(Modifier.height(10.dp))
                StoicButton(if (nudged) "Nudged today" else "Send a nudge", onNudge, color = StoicButtonColor.Soft, enabled = !nudged && !state.activity.busy)
            }
            Text(
                "Close",
                style = StoicType.LinkSmall,
                color = StoicColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clickable(role = Role.Button, onClick = onDismiss)
                    .heightIn(min = 48.dp)
                    .padding(vertical = 16.dp),
            )
        }
    }
}

/** The group's weekly goal in hours, 5–500 in steps of 5; "Remove goal" when one is set. */
@Composable
internal fun GoalDialog(group: Group, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    val start = if (group.weeklyGoalHours > 0) group.weeklyGoalHours else GroupGoals.suggested(group.memberCount)
    var hours by rememberSaveable { mutableIntStateOf(start) }
    val step = GroupGoals.STEP_HOURS
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(StoicShapes.HeroCard).background(StoicColors.Background).padding(20.dp)) {
            Text("Group goal", style = StoicType.SectionTitle, color = StoicColors.Ink)
            Spacer(Modifier.height(8.dp))
            Text("Hours for the whole group this week. Every member sees it and can change it.", style = StoicType.Body, color = StoicColors.Muted)
            Spacer(Modifier.height(14.dp))
            HeroCard(spacing = 8.dp) {
                StoicStepper(
                    value = "${hours}h",
                    onDown = { hours = (hours - step).coerceAtLeast(step) },
                    onUp = { hours = (hours + step).coerceAtMost(Group.MAX_GOAL_HOURS) },
                    canDown = hours > step,
                    canUp = hours < Group.MAX_GOAL_HOURS,
                    downLabel = "$step hours less",
                    upLabel = "$step hours more",
                )
                Text(
                    goalEachText(hours, group.memberCount),
                    style = StoicType.Label,
                    color = StoicColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Cancel", onDismiss, Modifier.weight(1f), color = StoicButtonColor.Soft)
                StoicButton("Save goal", { onSave(hours) }, Modifier.weight(1f), enabled = hours != group.weeklyGoalHours)
            }
            if (group.weeklyGoalHours > 0) {
                Text(
                    "Remove the goal",
                    style = StoicType.LinkSmall,
                    color = StoicColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clickable(role = Role.Button) { onSave(0) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 16.dp),
                )
            }
        }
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
private fun SignInCard(invitePending: Boolean, onSignIn: () -> Unit) {
    HeroCard(shape = StoicShapes.GroupCard, spacing = 12.dp) {
        CardTitle(if (invitePending) "Sign in to join your friend's group" else "Sign in to compare with friends")
        Text(
            if (invitePending) {
                "Your invite is waiting. Groups need an account; recording, time-lapses and your own stats work without one."
            } else {
                "Groups and the weekly leaderboard need an account. Recording, time-lapses and your own stats work without one."
            },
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
    ContentCard(contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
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
private fun Footer(hint: Boolean) {
    Text(
        if (hint) "Ranked by focus time. Resets every Monday. $CHEER_HINT" else "Ranked by focus time. Resets every Monday.",
        style = StoicType.Label,
        color = StoicColors.Muted,
    )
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
private val previewGroup = Group("g1", "Night Owls", "K7P2QM", memberCount = 6, weeklyGoalHours = 120, goalSetBy = "u1")

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksSignedOutPreview() = StoicTheme { RanksContent(RanksUiState(), previewActions) }

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksNoGroupsPreview() = StoicTheme {
    RanksContent(RanksUiState(account = Account("me", "Jamie Chen", null), groups = Live.Ready(emptyList())), previewActions)
}

@Preview(widthDp = 390, heightDp = 1400)
@Composable
private fun RanksBoardPreview() = StoicTheme {
    val names = listOf("Leo" to 116_100L, "Maya" to 108_600L, "Priya" to 99_900L, "Noah Kim" to 90_300L, "Jamie Chen" to 88_800L, "Sam Rivera" to 83_400L)
    val rows = names.mapIndexed { i, (name, seconds) -> LeaderRow(i + 1, "u$i", name, seconds, isMe = i == 4) }
    val shares = rows.take(4).mapIndexed { i, r -> GoalShare(r.uid, r.name, r.seconds, r.isMe) } +
        GoalShare(null, "2 others", 172_000L, false)
    val inbox = listOf(InboxNote(GroupNote("n1", "g1", NoteType.CHEER, "u1", "Maya", "u4", 20261224, 1L), "Night Owls"))
    RanksContent(
        RanksUiState(
            account = Account("u4", "Jamie Chen", null),
            groups = Live.Ready(listOf(previewGroup)),
            selected = previewGroup,
            live = GroupLive(
                board = Live.Ready(rows),
                focusing = listOf(FocusingFace("u1", "Maya", 7_500L, false), FocusingFace("u0", "Leo", 5_520L, false)),
                goal = GroupGoalProgress(120 * 3600L, shares.sumOf { it.seconds }, shares, "u1", "Maya"),
                nudge = GroupMember("u5", "Sam Rivera", 0, 0),
                daysLeft = 4,
            ),
            week = "Dec 21–27",
            myName = "Jamie Chen",
            inbox = inbox,
        ),
        previewActions,
    )
}
