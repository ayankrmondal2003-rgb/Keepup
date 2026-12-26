package com.ayan.keepup.feature.ranks

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.CloseButton
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.HeadingLink
import com.ayan.keepup.core.designsystem.component.stoic.HeadingNote
import com.ayan.keepup.core.designsystem.component.stoic.Podium
import com.ayan.keepup.core.designsystem.component.stoic.PodiumPlace
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicAvatar
import com.ayan.keepup.core.designsystem.component.stoic.LiveDot
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicDialogFrame
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicStepper
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextInputDialog
import com.ayan.keepup.core.designsystem.component.stoic.avatarColors
import com.ayan.keepup.core.designsystem.component.stoic.drawHatch
import com.ayan.keepup.core.designsystem.component.stoic.rememberBreath
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.InboxNote
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.usecase.GoalShare
import com.ayan.keepup.domain.usecase.GroupGoalProgress
import com.ayan.keepup.domain.usecase.GroupGoals
import com.ayan.keepup.domain.usecase.GroupPresence
import com.ayan.keepup.domain.usecase.LeaderRow
import com.ayan.keepup.domain.usecase.Nudges
import com.ayan.keepup.feature.alerts.NotificationsSheet
import com.ayan.keepup.feature.alerts.SheetDialog
import com.ayan.keepup.feature.feed.FEED_SUBTITLE
import com.ayan.keepup.feature.feed.FriendsActions
import com.ayan.keepup.feature.feed.FriendsPart
import com.ayan.keepup.feature.feed.FriendsUi
import com.ayan.keepup.feature.people.FollowState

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
    val friends: FriendsActions = FriendsActions(),
    /** S2: a pull down on the Friends chip. */
    val onRefreshFriends: () -> Unit = {},
)

/**
 * Ranks (Figma "04 · Leaderboard", 15:14), on real study groups since Part C step 15. Signed out:
 * the sign-in card (step 13). Signed in: "My groups" / "Global" chips; cheers and nudges the user
 * got; the selected group's card (name ▾ opens the group list, the week, Figma's "3 focusing now"
 * line, the invite code + Invite); who's focusing (faces); this week's ranking (tap a friend to
 * cheer or nudge them); the group goal; a nudge suggestion. Global waits for App Check.
 */
@Composable
fun RanksScreen(
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPeople: () -> Unit = {},
    onOpenPerson: (uid: String, name: String) -> Unit = { _, _ -> },
    viewModel: RanksViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // S2: friends' cards are read when the Friends chip is shown (at most every 5 minutes; the view
    // model's feed decides), and on a pull down.
    val onFriends = state.account != null && state.tab == RanksTab.FRIENDS
    val followsKnown = state.people != null
    androidx.lifecycle.compose.LifecycleStartEffect(onFriends, followsKnown) {
        if (onFriends) viewModel.refreshFriends()
        onStopOrDispose { }
    }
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
            friends = FriendsActions(onOpenPeople = onOpenPeople, onOpenPerson = onOpenPerson, onKudos = viewModel::kudos),
            onRefreshFriends = viewModel::refreshFriends,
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
            // A made-up example ("Night Owls" is a sample name in the Momentum drawings).
            placeholder = "e.g. Exam buddies",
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
            follow = state.people?.takeIf { member.uid != state.account?.uid }?.let { com.ayan.keepup.feature.people.followStateOf(it, member.uid) },
            onFollow = { viewModel.follow(member); memberUid = null },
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
    // S2: on the Friends chip a pull down reads what's new (Material's pull-to-refresh, in Stoic's colours).
    val friendsShown = state.account != null && state.tab == RanksTab.FRIENDS
    val pull = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    val refreshing = friendsShown && state.friends?.loading == true
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = actions.onRefreshFriends,
        modifier = modifier,
        state = pull,
        enabled = friendsShown,
        indicator = {
            androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                state = pull,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding(),
                containerColor = StoicColors.Raised,
                color = StoicColors.Accent,
            )
        },
    ) {
        RanksPage(state, actions)
    }
}

@Composable
private fun RanksPage(state: RanksUiState, actions: RanksActions) {
    // The drawing's gaps differ from part to part, so each part sets its own top space.
    StoicTabPage(Modifier, spacing = 0.dp) {
        // S2: the Friends chip is about people, not the ranking: its own line under the title.
        val subtitle = if (state.account != null && state.tab == RanksTab.FRIENDS) FEED_SUBTITLE else "Compare focus time with your group."
        ScreenHeader("Leaderboard", subtitle = subtitle)
        if (state.account == null) {
            SignInCard(state.invitePending, actions.onSignIn, Modifier.padding(top = 18.dp))
            Footer(RANKED_NOTE)
            return@StoicTabPage
        }
        SegmentedChips(
            listOf("Friends", "My groups", "Global"),
            state.tab.ordinal,
            { actions.onTab(RanksTab.entries[it]) },
            modifier = Modifier.padding(top = 18.dp),
        )
        val note = if (state.activity.busy) "One moment…" else state.activity.message
        if (note != null) MessageCard(note, onDismiss = actions.onDismissMessage.takeUnless { state.activity.busy })
        when (state.tab) {
            RanksTab.FRIENDS -> FriendsPart(state.friends ?: FriendsUi(loading = true), actions.friends)
            RanksTab.GLOBAL -> GlobalCard()
            RanksTab.GROUPS -> GroupsPart(state, actions)
        }
    }
}

/** The drawing's order: news → group → board → nudge → group goal. */
@Composable
private fun GroupsPart(state: RanksUiState, actions: RanksActions) {
    if (state.inbox.isNotEmpty()) InboxCard(state.inbox, actions.onCloseInbox)
    when (val live = state.groups) {
        null, Live.Loading -> EmptyLine("Loading your groups…")
        is Live.Failed -> EmptyLine(groupsLoadProblemText(live.problem))
        is Live.Ready -> {
            val group = state.selected
            if (live.value.isEmpty() || group == null) {
                NoGroupsCard(enabled = !state.activity.busy, actions)
                Footer(RANKED_NOTE)
            } else {
                val groupLive = state.live
                val enabled = !state.activity.busy
                GroupCard(group, state.week, groupLive?.focusing.orEmpty(), actions)
                Board(state.board, actions.onOpenMember)
                if (groupLive != null && groupLive.board is Live.Ready) {
                    groupLive.nudge?.let { NudgeCard(it, enabled, actions.onNudge) }
                    GoalPart(group, groupLive.goal, groupLive.daysLeft, state.account?.uid, enabled, actions.onEditGoal)
                }
                if (group.memberCount > 1) Footer(CHEER_HINT)
            }
        }
    }
}

/**
 * The group (drawing 02): its tile, "Night Owls ▾" (opens the group list) over "6 members · Dec
 * 14–20", Invite (shares the code); then who's focusing now, with up to four faces.
 */
@Composable
private fun GroupCard(group: Group, week: String, focusing: List<FocusingFace>, actions: RanksActions) {
    StoicCard(Modifier.padding(top = 14.dp), tinted = true, rim = true, spacing = 0.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(StoicColors.TintTile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(StoicIcons.GroupTile, contentDescription = null, tint = StoicColors.Accent)
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = "Your groups", onClick = actions.onOpenGroups)
                    .heightIn(min = StoicSpacing.MinTouchTarget),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        group.name,
                        style = StoicType.SectionTitleSmall,
                        color = StoicColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(StoicIcons.Down, contentDescription = null, tint = StoicColors.Soft)
                }
                Text(groupLine(group.memberCount, week), style = StoicType.Label, color = StoicColors.Soft, maxLines = 2)
            }
            StoicButton(
                "Invite",
                { actions.onInvite(group) },
                height = 44.dp,
                color = StoicButtonColor.Dark,
                contentColor = StoicColors.Accent,
                textStyle = StoicType.LinkSmall,
                hug = true,
                sidePadding = 17.dp,
            )
        }
        Spacer(Modifier.height(16.dp))
        StoicDivider()
        Row(
            Modifier
                .padding(top = 15.dp)
                // TalkBack hears the names too: "2 focusing now: Maya, Leo".
                .then(
                    if (focusing.isEmpty()) Modifier else Modifier.clearAndSetSemantics {
                        contentDescription = "${focusingCountText(focusing.size)}: ${focusingNames(focusing)}"
                    },
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (focusing.isEmpty()) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(StoicColors.LiveDotIdle))
                Text(NOBODY_FOCUSING, style = StoicType.BodySmall, color = StoicColors.Muted)
            } else {
                LiveDot()
                Text(focusingCountText(focusing.size), style = StoicType.ChipSelected, color = StoicColors.Accent)
            }
        }
        // Two faces a row, as in the drawing; the line above counts everyone.
        focusing.take(MAX_FACES).chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { face -> Face(face, actions.onOpenMember, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private const val MAX_FACES = 4

/** A face under "2 focusing now": picture with a sage ring, name, "3h 40m today"; others open the member card. */
@Composable
private fun Face(face: FocusingFace, onOpenMember: (String) -> Unit, modifier: Modifier) {
    val name = if (face.isMe) "You" else face.name
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .then(if (face.isMe) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = "Cheer or nudge") { onOpenMember(face.uid) })
            .heightIn(min = StoicSpacing.MinTouchTarget)
            .clearAndSetSemantics { contentDescription = "$name, ${faceTimeText(face.todaySeconds)}" },
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Initial(face.name, 38.dp, uid = face.uid, isMe = face.isMe, ring = StoicColors.Accent, modifier = Modifier.padding(start = 5.dp))
        Column {
            Text(name, style = StoicType.ListValue, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(faceTimeText(face.todaySeconds), style = StoicType.Label, color = StoicColors.Muted, maxLines = 1)
        }
    }
}

/**
 * A member's picture (README 3.3): their first letter on two colours picked by their ID, yours pale
 * to sage; [ring] for someone focusing.
 */
@Composable
internal fun Initial(
    name: String,
    size: Dp,
    uid: String = name,
    isMe: Boolean = false,
    ring: Color? = null,
    modifier: Modifier = Modifier,
) {
    StoicAvatar(initialOf(name), modifier, size = size, colors = avatarColors(uid, isMe), ring = ring)
}

/**
 * This week (drawings 02, 02b): the podium for the top three once three members have focus time
 * this week, then the other places as rows; before that only rows. Others open the member card.
 */
@Composable
private fun Board(board: Live<List<LeaderRow>>?, onOpenMember: (String) -> Unit) {
    SectionHeading("This week", Modifier.padding(top = 26.dp)) { HeadingNote(RESETS_NOTE) }
    when (board) {
        null, Live.Loading -> EmptyLine("Loading…")
        is Live.Failed -> EmptyLine(groupsLoadProblemText(board.problem))
        is Live.Ready -> {
            val rows = board.value
            val podium = showsPodium(rows)
            if (podium) {
                Podium(
                    rows.take(3).map { row ->
                        PodiumPlace(row.uid, boardName(row), initialOf(row.name), leaderTime(row.seconds), row.rank, row.seconds, row.isMe, podiumDescription(row))
                    },
                    Modifier.padding(top = 4.dp),
                    onOpen = { onOpenMember(it.uid) },
                )
            }
            val listed = if (podium) rows.drop(3) else rows
            if (listed.isNotEmpty()) {
                StoicCard(Modifier.padding(top = if (podium) 14.dp else 8.dp), contentPadding = 0.dp, spacing = 0.dp) {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        listed.forEachIndexed { index, row ->
                            if (index > 0) StoicDivider()
                            BoardRow(row, onClick = if (row.isMe) null else ({ onOpenMember(row.uid) }))
                        }
                    }
                }
            }
        }
    }
}

/** A place on the board: "4", picture, name, time, and a chevron on the others' rows (62 tall). */
@Composable
private fun BoardRow(row: LeaderRow, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(62.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Cheer or nudge", onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = boardRowDescription(row)
                if (onClick != null) {
                    role = Role.Button
                    onClick(label = "Cheer or nudge") { onClick(); true }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(rankLabel(row.rank), style = StoicType.BodySmallMedium, color = StoicColors.Muted, modifier = Modifier.width(22.dp))
        Initial(row.name, 38.dp, uid = row.uid, isMe = row.isMe)
        Text(
            boardName(row),
            style = if (row.isMe) StoicType.RowTitleStrong else StoicType.RowTitle,
            color = StoicColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(leaderTime(row.seconds), style = StoicType.ListValue, color = if (row.isMe) StoicColors.Accent else StoicColors.Soft)
        if (onClick != null) {
            Icon(StoicIcons.RowNext, contentDescription = null, tint = StoicColors.Muted)
        } else {
            // Your row has no action: the same room, so the times line up.
            Spacer(Modifier.width(18.dp))
        }
    }
}

/** "Sam hasn't focused yet today" + a sage Nudge (drawing 02b). */
@Composable
private fun NudgeCard(member: GroupMember, enabled: Boolean, onNudge: (GroupMember) -> Unit) {
    StoicCard(Modifier.padding(top = 12.dp), contentPadding = 14.dp, spacing = 0.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Initial(member.name, 42.dp, uid = member.uid)
            Text(nudgeLine(member.name), style = StoicType.ListValue, color = StoicColors.Ink, modifier = Modifier.weight(1f))
            StoicButton("Nudge", { onNudge(member) }, height = 44.dp, enabled = enabled, hug = true, sidePadding = 20.dp)
        }
    }
}

/**
 * The group goal (drawing 02b): the total against the goal, a bar of everyone's shares and the
 * hatched rest, a legend, what's left and who set it. No goal yet: a card that sets one.
 */
@Composable
private fun GoalPart(group: Group, goal: GroupGoalProgress?, daysLeft: Int, myUid: String?, enabled: Boolean, onEdit: () -> Unit) {
    SectionHeading("Group goal", Modifier.padding(top = 26.dp)) {
        if (goal != null) HeadingLink("Change", onClick = onEdit, enabled = enabled)
    }
    if (goal == null) {
        StoicCard(Modifier.padding(top = 8.dp), tinted = true, spacing = 14.dp) {
            Text(NO_GOAL_TEXT, style = StoicType.Body, color = StoicColors.Soft)
            StoicButton("Set a goal", onEdit, color = StoicButtonColor.Dark, height = 44.dp, enabled = enabled)
        }
        return
    }
    StoicCard(Modifier.padding(top = 8.dp), tinted = true, spacing = 0.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(leaderTime(goal.totalSeconds), style = StoicType.HeroNumber, color = StoicColors.Ink, modifier = Modifier.alignByBaseline())
            Text(goalOfText(group.weeklyGoalHours), style = StoicType.Body, color = StoicColors.Soft, modifier = Modifier.alignByBaseline())
        }
        GoalBar(goal, Modifier.padding(top = 16.dp))
        if (goal.shares.isNotEmpty()) GoalLegend(goal.shares, Modifier.padding(top = 14.dp))
        Spacer(Modifier.height(15.dp))
        StoicDivider()
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                goalLeftText(goal.leftSeconds, daysLeft),
                style = StoicType.BodySmallMedium,
                color = if (goal.reached) StoicColors.Accent else StoicColors.Ink,
                modifier = Modifier.weight(1f),
            )
            goalSetByText(goal.setByUid, goal.setByName, myUid)?.let {
                Text(it, style = StoicType.BodySmall, color = StoicColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Each member's share of the goal, biggest first, 3 dp apart, then the hatched rest; past the goal
 * the shares fill the whole bar. The ends are round (16), the inner corners 5.
 */
@Composable
private fun GoalBar(goal: GroupGoalProgress, modifier: Modifier = Modifier) {
    val hatchLine = StoicSurfaces.HatchLine
    val whole = maxOf(goal.goalSeconds, goal.totalSeconds).coerceAtLeast(1).toFloat()
    val parts = goal.shares.filter { it.seconds > 0 }
    val rest = 1f - goal.totalSeconds / whole
    val colors = shareColors(goal.shares)
    Row(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .clearAndSetSemantics { contentDescription = goalPercentText(goal.totalSeconds, goal.goalSeconds) },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        parts.forEachIndexed { index, share ->
            val first = index == 0
            val last = index == parts.lastIndex && rest <= 0f
            Box(
                Modifier
                    .weight(share.seconds / whole)
                    .fillMaxHeight()
                    .background(colors.getValue(share), barShape(first, last)),
            )
        }
        if (rest > 0f) {
            val shape = barShape(first = parts.isEmpty(), last = true)
            Box(
                Modifier
                    .weight(rest)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(StoicSurfaces.HatchBase)
                    .drawBehind { drawHatch(hatchLine) },
            )
        }
    }
}

private fun barShape(first: Boolean, last: Boolean): RoundedCornerShape {
    val start = if (first) 16.dp else 5.dp
    val end = if (last) 16.dp else 5.dp
    return RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
}

/** "● Maya 31h 20m" for each share (13/17 Soft, dots 9), wrapping. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalLegend(shares: List<GoalShare>, modifier: Modifier = Modifier) {
    val colors = shareColors(shares)
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shares.forEach { share ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(colors.getValue(share)))
                Text(goalShareText(share.name, share.isMe, share.seconds), style = StoicType.Label, color = StoicColors.Soft)
            }
        }
    }
}

/** README 3.3's goal shares: you first colour, the others the next ones in turn, "N others" grey. */
@Composable
@ReadOnlyComposable
private fun shareColors(shares: List<GoalShare>): Map<GoalShare, Color> {
    var other = 0
    return shares.associateWith { share ->
        when {
            share.isMe -> StoicColors.GoalShares[0]
            share.uid == null -> StoicColors.GoalShareOthers
            else -> StoicColors.GoalShares[1 + other++ % (StoicColors.GoalShares.size - 1)]
        }
    }
}

/** Cheers and nudges the user got (step 15b), until closed: not drawn, a card like the nudge card. */
@Composable
private fun InboxCard(notes: List<InboxNote>, onClose: () -> Unit) {
    StoicCard(Modifier.padding(top = 14.dp), rim = true, contentPadding = 14.dp, spacing = 0.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val first = notes.first().note
            Initial(first.fromName, 42.dp, uid = first.from, ring = StoicColors.Accent, modifier = Modifier.padding(start = 5.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                inboxLines(notes).forEach { Text(it, style = StoicType.ListValue, color = StoicColors.Ink) }
                Text(inboxDetail(notes), style = StoicType.Label, color = StoicColors.Muted)
            }
            CloseButton(onClick = onClose, small = true)
        }
    }
}

/** A quiet line in place of a part that isn't there yet ("Loading…", a problem). */
@Composable
private fun EmptyLine(text: String) {
    Text(text, style = StoicType.Body, color = StoicColors.Soft, modifier = Modifier.padding(top = 14.dp))
}

/** A friend's line (step 15b): their week and today, and Cheer / Send a nudge (one of each a day). */
@Composable
internal fun MemberDialog(
    member: GroupMember,
    state: RanksUiState,
    onCheer: () -> Unit,
    onNudge: () -> Unit,
    onDismiss: () -> Unit,
    /** Tier 2 S1: how you stand with this member; null hides the follow button (until it is wired). */
    follow: FollowState? = null,
    onFollow: () -> Unit = {},
) {
    val live = state.live ?: return
    val now = live.nowMillis
    val todaySeconds = GroupPresence.todaySecondsNow(member, live.today, now)
    val weekSeconds = (live.board as? Live.Ready)?.value?.firstOrNull { it.uid == member.uid }?.seconds ?: 0L
    val focusing = GroupPresence.isFocusing(member, now)
    val cheered = state.sent(NoteType.CHEER, member.uid)
    val nudged = state.sent(NoteType.NUDGE, member.uid)
    val canNudge = state.account?.uid?.let { Nudges.canNudge(member, it, live.today, now) } == true
    StoicDialogFrame(onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Initial(member.name, 56.dp, uid = member.uid, ring = if (focusing) StoicColors.Accent else null)
            Spacer(Modifier.height(12.dp))
            Text(member.name, style = StoicType.PageTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(memberStatsText(weekSeconds, todaySeconds, member.isPrivate), style = StoicType.Body, color = StoicColors.Muted, textAlign = TextAlign.Center)
            if (focusing) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LiveDot()
                    Text("Focusing now", style = StoicType.ChipSelected, color = StoicColors.Accent)
                }
            }
            Spacer(Modifier.height(20.dp))
            StoicButton(if (cheered) "Cheered today" else "Cheer ${member.name} on", onCheer, enabled = !cheered && !state.activity.busy)
            if (canNudge || nudged) {
                Spacer(Modifier.height(10.dp))
                StoicButton(if (nudged) "Nudged today" else "Send a nudge", onNudge, color = StoicButtonColor.Dark, enabled = !nudged && !state.activity.busy)
            }
            if (follow != null) {
                Spacer(Modifier.height(10.dp))
                StoicButton(
                    when (follow) {
                        FollowState.NOT_FOLLOWING -> "Follow ${member.name}"
                        FollowState.REQUESTED -> "Follow request sent"
                        FollowState.FOLLOWING -> "Following"
                    },
                    onFollow,
                    color = StoicButtonColor.Dark,
                    enabled = follow == FollowState.NOT_FOLLOWING && !state.activity.busy,
                )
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
                    .heightIn(min = StoicSpacing.MinTouchTarget)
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
    StoicDialogFrame(onDismiss) {
        Column(Modifier.fillMaxWidth()) {
            Text("Group goal", style = StoicType.PageTitle, color = StoicColors.Ink)
            Spacer(Modifier.height(8.dp))
            Text("Hours for the whole group this week. Every member sees it and can change it.", style = StoicType.Body, color = StoicColors.Muted)
            Spacer(Modifier.height(14.dp))
            StoicCard(tinted = true, rim = true, spacing = 8.dp) {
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
                StoicButton("Cancel", onDismiss, Modifier.weight(1f), color = StoicButtonColor.Dark)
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
                        .heightIn(min = StoicSpacing.MinTouchTarget)
                        .padding(vertical = 16.dp),
                )
            }
        }
    }
}

/** Not drawn: the group card's look with Create (sage) and Join (dark). */
@Composable
private fun NoGroupsCard(enabled: Boolean, actions: RanksActions) {
    StoicCard(Modifier.padding(top = 14.dp), tinted = true, rim = true, spacing = 14.dp) {
        CardTitle("Study groups")
        Text(NO_GROUPS_TEXT, style = StoicType.Body, color = StoicColors.Soft)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StoicButton("Create a group", actions.onCreate, Modifier.weight(1f), enabled = enabled)
            StoicButton("Join with a code", actions.onJoin, Modifier.weight(1f), color = StoicButtonColor.Dark, enabled = enabled)
        }
    }
}

@Composable
private fun GlobalCard() {
    StoicCard(Modifier.padding(top = 14.dp), tinted = true, rim = true, spacing = 14.dp) {
        CardTitle(GLOBAL_COMING_TITLE)
        Text(GLOBAL_COMING_TEXT, style = StoicType.Body, color = StoicColors.Soft)
    }
}

@Composable
private fun SignInCard(invitePending: Boolean, onSignIn: () -> Unit, modifier: Modifier = Modifier) {
    StoicCard(modifier, tinted = true, rim = true, spacing = 14.dp) {
        CardTitle(if (invitePending) "Sign in to join your friend's group" else "Sign in to compare with friends")
        Text(
            if (invitePending) {
                "Your invite is waiting. Groups need an account; recording, time-lapses and your own stats work without one."
            } else {
                "Friends' sessions, groups and the weekly leaderboard need an account. Recording, time-lapses and your own stats work without one."
            },
            style = StoicType.Body,
            color = StoicColors.Soft,
        )
        StoicButton("Sign in", onClick = onSignIn)
    }
}

/** The group card's tile and a title beside it (the cards that aren't a group yet). */
@Composable
private fun CardTitle(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(StoicColors.TintTile), contentAlignment = Alignment.Center) {
            Icon(StoicIcons.GroupTile, contentDescription = null, tint = StoicColors.Accent)
        }
        Text(text, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f))
    }
}

/** "One moment…" or what happened, in a card with a close button. */
@Composable
private fun MessageCard(text: String, onDismiss: (() -> Unit)?) {
    ContentCard(
        Modifier.padding(top = 14.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Text(
            text,
            style = StoicType.BodySmallMedium,
            color = StoicColors.Ink,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
        )
        if (onDismiss != null) CloseButton(onClick = onDismiss, small = true)
    }
}

private const val RANKED_NOTE = "Ranked by focus time. Resets every Monday."

/** The line at the end of the page: 13/17 Muted, centred. */
@Composable
private fun Footer(text: String) {
    Text(
        text,
        style = StoicType.Label,
        color = StoicColors.Muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    )
}

/**
 * The user's groups (not drawn; the Stoic dialog look): each with its member count and invite code
 * (README: the code is shown here, Invite sends it), the picked one ticked; then making or joining
 * another, and leaving the picked one.
 */
@Composable
internal fun GroupsDialog(
    groups: List<Group>,
    selected: Group?,
    onPick: (Group) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    StoicDialogFrame(onDismiss) {
        Column(Modifier.fillMaxWidth().weight(1f, fill = false)) {
            Text("Your groups", style = StoicType.PageTitle, color = StoicColors.Ink)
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
                            Text(
                                "${memberCountText(group.memberCount)} · Invite code ${spacedCode(group.code)}",
                                style = StoicType.Label,
                                color = StoicColors.Soft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (group.id == selected?.id) {
                            Icon(StoicIcons.Check, contentDescription = "Shown now", tint = StoicColors.Accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Create a group", onCreate, Modifier.weight(1f), color = StoicButtonColor.Dark)
                StoicButton("Join with a code", onJoin, Modifier.weight(1f), color = StoicButtonColor.Dark)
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
                        .heightIn(min = StoicSpacing.MinTouchTarget)
                        .padding(vertical = 16.dp),
                )
            }
        }
    }
}

private val previewActions = RanksActions({}, {}, {}, {}, {}, {}, {})
private val previewGroup = Group("g1", "Sample Group", "K7P2QM", memberCount = 6, weeklyGoalHours = 120, goalSetBy = "u1")

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksSignedOutPreview() = StoicTheme { RanksContent(RanksUiState(), previewActions) }

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksNoGroupsPreview() = StoicTheme {
    RanksContent(RanksUiState(account = Account("me", "Kim", null), groups = Live.Ready(emptyList())), previewActions)
}

@Preview(widthDp = 390, heightDp = 1400)
@Composable
private fun RanksBoardPreview() = StoicTheme {
    // Made-up people (none from the drawings), as in the debug stills.
    val names = listOf("Ana" to 116_100L, "Ben" to 108_600L, "Cleo" to 99_900L, "Dev" to 90_300L, "Kim" to 88_800L, "Eli" to 83_400L)
    val rows = names.mapIndexed { i, (name, seconds) -> LeaderRow(i + 1, "u$i", name, seconds, isMe = i == 4) }
    val shares = rows.take(4).mapIndexed { i, r -> GoalShare(r.uid, r.name, r.seconds, r.isMe) } +
        GoalShare(null, "2 others", 172_000L, false)
    val inbox = listOf(InboxNote(GroupNote("n1", "g1", NoteType.CHEER, "u1", "Ben", "u4", 20261224, 1L), "Sample Group"))
    RanksContent(
        RanksUiState(
            account = Account("u4", "Kim", null),
            groups = Live.Ready(listOf(previewGroup)),
            selected = previewGroup,
            live = GroupLive(
                board = Live.Ready(rows),
                focusing = listOf(FocusingFace("u1", "Ben", 7_500L, false), FocusingFace("u0", "Ana", 5_520L, false)),
                goal = GroupGoalProgress(120 * 3600L, shares.sumOf { it.seconds }, shares, "u1", "Ben"),
                nudge = GroupMember("u5", "Eli", 0, 0),
                daysLeft = 4,
            ),
            week = "Dec 21–27",
            myName = "Kim",
            inbox = inbox,
        ),
        previewActions,
    )
}
