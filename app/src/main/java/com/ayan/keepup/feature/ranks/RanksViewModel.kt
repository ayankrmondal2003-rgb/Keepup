package com.ayan.keepup.feature.ranks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.GroupLeaderboard
import com.ayan.keepup.domain.usecase.GroupNames
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.InviteCodes
import com.ayan.keepup.domain.usecase.LeaderRow
import com.ayan.keepup.domain.usecase.StudyGroups
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

enum class RanksTab { GROUPS, GLOBAL }

/** What happens on the page right now, apart from the lists: one action at a time. */
data class RanksActivity(
    val busy: Boolean = false,
    /** A problem (or a note) to show above the group card until the next action. */
    val message: String? = null,
    /** A group found by its code, waiting for "Join". */
    val joinPreview: JoinPreview? = null,
)

data class RanksUiState(
    val account: Account? = null,
    val tab: RanksTab = RanksTab.GROUPS,
    /** Null while signed out. */
    val groups: Live<List<Group>>? = null,
    val selected: Group? = null,
    /** The selected group's ranking this week; null without a group. */
    val board: Live<List<LeaderRow>>? = null,
    /** "Dec 21–27". */
    val week: String = "",
    /** The name members see ("Ayan"), for the texts that say so. */
    val myName: String = "",
    val activity: RanksActivity = RanksActivity(),
)

/**
 * Ranks (Part C step 15a): the user's study groups and the selected group's weekly ranking, plus
 * making, joining and leaving groups. Lists are live while the screen is shown.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RanksViewModel @Inject constructor(
    accounts: AccountRepository,
    settings: SettingsRepository,
    private val groups: StudyGroups,
    private val time: TimeSource,
    private val saved: SavedStateHandle,
) : ViewModel() {

    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val tab = saved.getStateFlow(KEY_TAB, RanksTab.GROUPS.name)
    private val selectedId = saved.getStateFlow<String?>(KEY_GROUP, null)
    private val activity = MutableStateFlow(RanksActivity())

    private val today: Flow<LocalDate> = flow {
        while (true) {
            emit(Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate())
            delay(60_000)
        }
    }.distinctUntilChanged()

    private val myGroups: Flow<Live<List<Group>>?> = groups.mine.onStart { emit(null) }

    /** The picked group, or the first one (oldest joined) when none is picked or it was left. */
    private val selected: Flow<Group?> = combine(myGroups, selectedId) { live, id ->
        val list = (live as? Live.Ready)?.value.orEmpty()
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }

    private val board: Flow<Live<List<LeaderRow>>?> = combine(
        selected.map { it?.id }.distinctUntilChanged(),
        accounts.account.map { it?.uid }.distinctUntilChanged(),
    ) { id, uid -> id to uid }
        .flatMapLatest { (id, uid) ->
            if (id == null || uid == null) {
                flowOf(null)
            } else {
                combine(groups.members(id), today) { members, day ->
                    when (members) {
                        is Live.Ready -> Live.Ready(GroupLeaderboard.rows(members.value, uid, GroupWeeks.monday(day)))
                        is Live.Failed -> members
                        Live.Loading -> Live.Loading
                    }
                }
            }
        }
        .onStart { emit(null) }

    private val names: Flow<Pair<Account?, String>> = combine(accounts.account, settings.settings) { account, s ->
        account to GroupNames.shown(s.displayName, account)
    }

    val state: StateFlow<RanksUiState> = combine(
        combine(names, tab, myGroups, selected) { (account, name), t, list, group -> Quad(account, name, t, list to group) },
        board,
        today,
        activity,
    ) { head, ranking, day, now ->
        RanksUiState(
            account = head.account,
            tab = RanksTab.valueOf(head.tab),
            groups = if (head.account == null) null else head.lists.first,
            selected = head.lists.second,
            board = ranking,
            week = GroupWeeks.rangeLabel(GroupWeeks.monday(day)),
            myName = head.name,
            activity = now,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RanksUiState(account = accounts.account.value))

    fun selectTab(tab: RanksTab) {
        saved[KEY_TAB] = tab.name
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
                RanksActivity(message = "You left ${group.name}.")
            }
            is GroupResult.Problem -> RanksActivity(message = groupProblemText(result.problem))
        }
    }

    /** One action at a time: shows the busy state, then whatever [action] says. */
    private fun perform(action: suspend () -> RanksActivity) {
        if (activity.value.busy) return
        activity.value = RanksActivity(busy = true)
        viewModelScope.launch { activity.value = action() }
    }

    private data class Quad(val account: Account?, val name: String, val tab: String, val lists: Pair<Live<List<Group>>?, Group?>)

    private companion object {
        const val KEY_TAB = "ranks_tab"
        const val KEY_GROUP = "ranks_group"
    }
}
