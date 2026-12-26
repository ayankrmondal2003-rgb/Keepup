package com.ayan.keepup.feature.ranks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.InboxNote
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.GroupGoalProgress
import com.ayan.keepup.domain.usecase.GroupGoals
import com.ayan.keepup.domain.usecase.GroupLeaderboard
import com.ayan.keepup.domain.usecase.GroupNames
import com.ayan.keepup.domain.usecase.GroupPresence
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.InviteCodes
import com.ayan.keepup.domain.usecase.LeaderRow
import com.ayan.keepup.domain.usecase.Nudges
import com.ayan.keepup.domain.usecase.PendingInvite
import com.ayan.keepup.domain.usecase.PendingGroupOpen
import com.ayan.keepup.domain.repository.AlertNotifier
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.GroupAlert
import com.ayan.keepup.domain.usecase.StudyGroups
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ranks' chips, in their order on screen: Friends (S2's feed), My groups, Global. */
enum class RanksTab { FRIENDS, GROUPS, GLOBAL }

/**
 * The chip Ranks shows (S2, the owner): the one picked on this visit; else, once the user follows
 * someone, the last one they picked ([stored] is saved only while following someone), or Friends;
 * else My groups.
 */
internal fun ranksTabShown(picked: String?, stored: String?, followsSomeone: Boolean): RanksTab {
    fun of(name: String?) = RanksTab.entries.firstOrNull { it.name == name }
    return of(picked) ?: of(stored) ?: if (followsSomeone) RanksTab.FRIENDS else RanksTab.GROUPS
}

/** What happens on the page right now, apart from the lists: one action at a time. */
data class RanksActivity(
    val busy: Boolean = false,
    /** A problem (or a note) to show above the group card until the next action. */
    val message: String? = null,
    /** A group found by its code, waiting for "Join". */
    val joinPreview: JoinPreview? = null,
)

/** What the selected group's member lines say (step 15b), besides the ranking. */
data class GroupLive(
    val board: Live<List<LeaderRow>> = Live.Loading,
    /** Members recording right now, longest first. */
    val focusing: List<FocusingFace> = emptyList(),
    /** Null when the group has no goal. */
    val goal: GroupGoalProgress? = null,
    /** The member the nudge card offers, if any. */
    val nudge: GroupMember? = null,
    val members: Map<String, GroupMember> = emptyMap(),
    /** IDs of the cheers and nudges the user sent in this group today. */
    val sentToday: Set<String> = emptySet(),
    /** Today as yyyymmdd and the days left in the week (today included). */
    val today: Int = 0,
    val daysLeft: Int = 7,
    /** The clock these were worked out at (every 30 s). */
    val nowMillis: Long = 0L,
)

data class RanksUiState(
    val account: Account? = null,
    val tab: RanksTab = RanksTab.GROUPS,
    /** The Friends chip's feed (S2); null until it is wired (the debug stills fill it). */
    val friends: com.ayan.keepup.feature.feed.FriendsUi? = null,
    /** Null while signed out. */
    val groups: Live<List<Group>>? = null,
    val selected: Group? = null,
    /** The selected group's ranking and live parts; null without a group. */
    val live: GroupLive? = null,
    /** "Dec 21–27". */
    val week: String = "",
    /** The name members see ("Ayan"), for the texts that say so. */
    val myName: String = "",
    /** Settings → Privacy → Private profile (step 18): the texts then say members see less. */
    val myPrivate: Boolean = false,
    /** Cheers and nudges the user got and hasn't closed. */
    val inbox: List<InboxNote> = emptyList(),
    /** An invite link opened Stoic while signed out: it waits for the sign-in. */
    val invitePending: Boolean = false,
    /** Step 16: in a group, and Android's notification permission was never asked: the sheet first. */
    val askNotifications: Boolean = false,
    val activity: RanksActivity = RanksActivity(),
    /** Who the user follows and has asked to (Tier 2 S1); null while it can't be read (the button hides). */
    val people: com.ayan.keepup.domain.model.People? = null,
) {
    val board: Live<List<LeaderRow>>? get() = live?.board

    /** Whether the user already sent [type] to [uid] today (one of each kind a day). */
    fun sent(type: NoteType, uid: String): Boolean {
        val me = account?.uid ?: return false
        return GroupNote.id(type, me, uid, live?.today ?: 0) in live?.sentToday.orEmpty()
    }
}

/**
 * Ranks (Part C step 15): the user's study groups and the selected group's weekly ranking, plus
 * making, joining (by code or invite link) and leaving groups (15a); who's focusing now, the
 * group's weekly goal, cheers and nudges (15b). Lists are live while the screen is shown.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RanksViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val groups: StudyGroups,
    private val pendingInvite: PendingInvite,
    private val pendingGroup: PendingGroupOpen,
    private val notifier: AlertNotifier,
    private val time: TimeSource,
    private val saved: SavedStateHandle,
    private val following: com.ayan.keepup.domain.usecase.Following,
    private val pendingFriends: com.ayan.keepup.domain.usecase.PendingFriendsOpen,
    private val friendsFeed: com.ayan.keepup.domain.usecase.FriendsFeed,
) : ViewModel() {

    private val zone: ZoneId get() = ZoneId.systemDefault()
    /** The chip picked on this visit (or by a link or notification); null = Ranks decides (ranksTabShown). */
    private val tab = saved.getStateFlow<String?>(KEY_TAB, null)
    private val selectedId = saved.getStateFlow<String?>(KEY_GROUP, null)
    private val activity = MutableStateFlow(RanksActivity())

    /** The time, every 30 s: "focusing now" expires 10 min after a member's last heartbeat. */
    private val clock: Flow<Long> = flow {
        while (true) {
            emit(time.currentTimeMillis())
            delay(CLOCK_MS)
        }
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val today: Flow<LocalDate> = clock.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.distinctUntilChanged()

    private val myGroups: Flow<Live<List<Group>>?> = groups.mine.onStart { emit(null) }

    /** The picked group, or the first one (oldest joined) when none is picked or it was left. */
    private val selected: Flow<Group?> = combine(myGroups, selectedId) { live, id ->
        val list = (live as? Live.Ready)?.value.orEmpty()
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.distinctUntilChanged()

    private val live: Flow<GroupLive?> = combine(
        selected.map { it?.id }.distinctUntilChanged(),
        accounts.account.map { it?.uid }.distinctUntilChanged(),
        today,
    ) { id, uid, day -> Triple(id, uid, day) }
        .flatMapLatest { (id, uid, day) ->
            if (id == null || uid == null) {
                flowOf(null)
            } else {
                val dayNumber = GroupWeeks.number(day)
                combine(groups.members(id), groups.sent(id, dayNumber), clock, selected) { members, sent, now, group ->
                    groupLive(members, sent, uid, day, now, group)
                }
            }
        }
        .onStart { emit(null) }

    private val names: Flow<Triple<Account?, String, Boolean>> = combine(accounts.account, settings.settings) { account, s ->
        Triple(account, GroupNames.shown(s.displayName, account), s.privateProfile)
    }

    /**
     * Step 16: the notifications sheet shows once the user is in a group (just made or joined one,
     * or already was), on Android 13+ while the permission was never asked and the sheet never answered.
     */
    private val askNotifications: Flow<Boolean> = combine(settings.settings, notifier.permitted, myGroups) { s, permission, live ->
        val inGroup = (live as? Live.Ready)?.value.orEmpty().isNotEmpty()
        inGroup && !s.notificationsPromptDone && !s.notificationsAsked && permission.needsPermission && !permission.granted
    }.distinctUntilChanged()

    private val people: Flow<com.ayan.keepup.domain.model.People?> =
        following.people.map { (it as? Live.Ready)?.value }.onStart { emit(null) }

    /** Whether the user follows someone (S2's chip rule); false while unknown. */
    private val followsSomeone: StateFlow<Boolean> = people.map { it?.following?.isNotEmpty() == true }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** The Friends chip (S2): the cards kept on this phone of people the user follows, newest first. */
    private val friends: Flow<com.ayan.keepup.feature.feed.FriendsUi?> = combine(
        people,
        friendsFeed.cards,
        friendsFeed.status,
        settings.settings.map { it.shareSessions }.distinctUntilChanged(),
        clock,
    ) { mine, cards, status, sharing, now ->
        if (mine == null) return@combine null
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        com.ayan.keepup.feature.feed.friendsUi(mine, cards, status, sharing, today, now)
    }

    /** S3: kudos on a friend's card, or taken back; the card changes at once and goes back if refused. */
    fun kudos(card: com.ayan.keepup.feature.feed.FeedCardUi) {
        viewModelScope.launch {
            val result = friendsFeed.toggleKudos(card.uid, card.id, card.kudosCount, card.kudosGiven) {
                val account = accounts.account.value ?: return@toggleKudos null
                (following.publishCard(account) as? GroupResult.Ok)?.value?.name
            }
            if (result is GroupResult.Problem) {
                activity.update { it.copy(message = com.ayan.keepup.feature.feed.kudosProblemText(result.problem, card.kudosGiven)) }
            }
        }
    }

    fun refreshFriends() {
        val mine = (following.people.replayCache.firstOrNull() as? Live.Ready)?.value ?: return
        viewModelScope.launch { friendsFeed.refresh(mine) }
    }

    private val shownTab: Flow<RanksTab> = combine(tab, settings.settings.map { it.ranksChip }.distinctUntilChanged(), followsSomeone) { picked, stored, follows ->
        ranksTabShown(picked, stored, follows)
    }.distinctUntilChanged()

    val state: StateFlow<RanksUiState> = combine(
        combine(names, shownTab, myGroups, selected) { (account, name, isPrivate), t, list, group -> Head(account, name, isPrivate, t, list, group) },
        live,
        today,
        combine(groups.inbox.onStart { emit(emptyList()) }, pendingInvite.code, askNotifications.onStart { emit(false) }) { inbox, invite, ask ->
            Triple(inbox, invite != null, ask)
        },
        combine(activity, people, friends.onStart { emit(null) }) { a, p, f -> Triple(a, p, f) },
    ) { head, groupLive, day, (inbox, invite, ask), (now, followPeople, friendsUi) ->
        RanksUiState(
            account = head.account,
            tab = head.tab,
            groups = if (head.account == null) null else head.list,
            selected = head.group,
            live = groupLive,
            week = GroupWeeks.rangeLabel(GroupWeeks.monday(day)),
            myName = head.name,
            myPrivate = head.isPrivate,
            inbox = inbox,
            invitePending = invite && head.account == null,
            askNotifications = ask,
            activity = now,
            people = followPeople,
            friends = friendsUi,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RanksUiState(account = accounts.account.value))

    init {
        // An invite link: once signed in, look its code up and ask "Join …?" (on the My groups tab).
        viewModelScope.launch {
            combine(pendingInvite.code, accounts.account) { code, account -> code != null && account != null }
                .collect { ready ->
                    if (ready) {
                        val code = pendingInvite.take() ?: return@collect
                        saved[KEY_TAB] = RanksTab.GROUPS.name
                        activity.value = RanksActivity()
                        findCode(code)
                    }
                }
        }
        // People's "See their sessions" (S2): the Friends chip.
        viewModelScope.launch {
            pendingFriends.requests.collect { open ->
                if (open) {
                    pendingFriends.take()
                    saved[KEY_TAB] = RanksTab.FRIENDS.name
                }
            }
        }
        // A tapped notification or banner (step 16): its group on the My groups tab.
        viewModelScope.launch {
            pendingGroup.groupId.collect { id ->
                if (id != null) {
                    pendingGroup.take()
                    saved[KEY_TAB] = RanksTab.GROUPS.name
                    saved[KEY_GROUP] = id
                }
            }
        }
    }

    private fun groupLive(
        members: Live<List<GroupMember>>,
        sent: Live<List<GroupNote>>,
        myUid: String,
        day: LocalDate,
        now: Long,
        group: Group?,
    ): GroupLive {
        val monday = GroupWeeks.monday(day)
        val todayNumber = GroupWeeks.number(day)
        val daysLeft = ChronoUnit.DAYS.between(day, monday.plusDays(6)).toInt() + 1
        val list = when (members) {
            is Live.Ready -> members.value
            is Live.Failed -> return GroupLive(board = members, today = todayNumber, daysLeft = daysLeft, nowMillis = now)
            Live.Loading -> return GroupLive(today = todayNumber, daysLeft = daysLeft, nowMillis = now)
        }
        val sentList = (sent as? Live.Ready)?.value.orEmpty()
        val nudged = sentList.filter { it.type == NoteType.NUDGE }.map { it.to }.toSet()
        return GroupLive(
            board = Live.Ready(GroupLeaderboard.rows(list, myUid, monday)),
            focusing = GroupPresence.focusing(list, now).map { member ->
                FocusingFace(member.uid, member.name, GroupPresence.todaySecondsNow(member, todayNumber, now), member.uid == myUid)
            },
            goal = group?.let { GroupGoals.progress(it, list, myUid, monday) },
            nudge = Nudges.candidate(list, myUid, todayNumber, now, nudged),
            members = list.associateBy { it.uid },
            sentToday = sentList.map { it.id }.toSet(),
            today = todayNumber,
            daysLeft = daysLeft,
            nowMillis = now,
        )
    }

    fun selectTab(tab: RanksTab) {
        saved[KEY_TAB] = tab.name
        // Remembered for the next time Ranks opens, once the user follows someone (the owner's rule).
        if (followsSomeone.value) viewModelScope.launch { settings.setRanksChip(tab.name) }
    }

    fun selectGroup(id: String) {
        saved[KEY_GROUP] = id
    }

    fun dismissMessage() = activity.update { it.copy(message = null) }

    fun create(name: String) = perform {
        when (val result = groups.create(name, zone)) {
            is GroupResult.Ok -> {
                saved[KEY_GROUP] = result.value.id
                RanksActivity()
            }
            is GroupResult.Problem -> RanksActivity(message = groupProblemText(result.problem))
        }
    }

    /** Looks the code up; a found group waits in [RanksActivity.joinPreview] for [confirmJoin]. */
    fun findCode(input: String) = perform {
        when (val result = groups.lookUp(input)) {
            is GroupResult.Ok -> RanksActivity(joinPreview = result.value)
            is GroupResult.Problem -> RanksActivity(message = groupProblemText(result.problem, InviteCodes.read(input)))
        }
    }

    fun confirmJoin() {
        val preview = activity.value.joinPreview ?: return
        perform {
            when (val result = groups.join(preview, zone)) {
                is GroupResult.Ok -> {
                    saved[KEY_GROUP] = preview.groupId
                    RanksActivity()
                }
                is GroupResult.Problem -> RanksActivity(message = groupProblemText(result.problem))
            }
        }
    }

    fun cancelJoin() = activity.update { it.copy(joinPreview = null) }

    fun leave(group: Group) = perform {
        when (val result = groups.leave(group.id)) {
            is GroupResult.Ok -> {
                saved[KEY_GROUP] = null
                notifier.cancelGroup(group.id)
                RanksActivity(message = "You left ${group.name}.")
            }
            is GroupResult.Problem -> RanksActivity(message = groupProblemText(result.problem))
        }
    }

    /** Sets the selected group's weekly goal (0 removes it). */
    fun setGoal(group: Group, hours: Int) = perform {
        when (val result = groups.setGoal(group, hours)) {
            is GroupResult.Ok -> RanksActivity()
            is GroupResult.Problem -> RanksActivity(message = goalProblemText(result.problem))
        }
    }

    fun cheer(groupId: String, member: GroupMember) = send(NoteType.CHEER, groupId, member)

    fun nudge(groupId: String, member: GroupMember) = send(NoteType.NUDGE, groupId, member)

    private fun send(type: NoteType, groupId: String, member: GroupMember) = perform {
        when (val result = groups.send(type, groupId, member, zone)) {
            is GroupResult.Ok -> RanksActivity(message = if (type == NoteType.CHEER) cheerSentText(member.name) else nudgeSentText(member.name))
            is GroupResult.Problem -> RanksActivity(message = noteProblemText(result.problem, type))
        }
    }

    /** The member card's Follow (Tier 2 S1): following at once, or a request when they approve followers. */
    fun follow(member: GroupMember) = perform {
        when (val result = following.follow(member.uid)) {
            is GroupResult.Ok -> RanksActivity(message = com.ayan.keepup.feature.people.followDoneText(member.name, result.value))
            is GroupResult.Problem -> RanksActivity(message = com.ayan.keepup.feature.people.followProblemText(result.problem, member.name))
        }
    }

    /** Closes the cheers and nudges card, and their notifications with it (step 16). */
    fun closeInbox() {
        val notes = state.value.inbox
        notifier.cancel(
            notes.map { GroupAlert.key(if (it.note.type == NoteType.CHEER) AlertKind.CHEER else AlertKind.NUDGE, it.note.groupId) }.distinct(),
        )
        viewModelScope.launch { groups.markSeen(notes, zone) }
    }

    /** The notifications sheet (step 16): Allow (Android's dialog follows) or Not now; shown once either way. */
    fun answerNotifications(allow: Boolean) {
        viewModelScope.launch {
            if (allow) settings.setNotificationsAsked()
            settings.setNotificationsPromptDone()
        }
    }

    /** Android's dialog was answered: read the permission again. */
    fun notificationPermissionAnswered() = notifier.refresh()

    /** One action at a time: shows the busy state, then whatever [action] says. */
    private fun perform(action: suspend () -> RanksActivity) {
        if (activity.value.busy) return
        activity.value = RanksActivity(busy = true)
        viewModelScope.launch { activity.value = action() }
    }

    private data class Head(
        val account: Account?,
        val name: String,
        val isPrivate: Boolean,
        val tab: RanksTab,
        val list: Live<List<Group>>?,
        val group: Group?,
    )

    private companion object {
        const val KEY_TAB = "ranks_tab"
        const val KEY_GROUP = "ranks_group"
        const val CLOCK_MS = 30_000L
    }
}
