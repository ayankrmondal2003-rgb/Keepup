package com.ayan.keepup.feature.people

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.FollowCard
import com.ayan.keepup.domain.model.FollowNumbers
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.People
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.FollowLinks
import com.ayan.keepup.domain.usecase.Following
import com.ayan.keepup.domain.usecase.PendingFollow
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the page shows apart from the lists: one action at a time and its outcome. */
data class PeopleActivity(val busy: Boolean = false, val message: String? = null)

/** A follow link waiting for "Follow" / "Not now". */
data class FollowLinkUi(val card: FollowCard)

/**
 * Names and numbers read once per person while the page is open (each is one document read): the
 * lists themselves only hold user IDs.
 */
internal class PeopleDetails(private val following: Following) {
    val cards = MutableStateFlow<Map<String, FollowCard?>>(emptyMap())
    val numbers = MutableStateFlow<Map<String, FollowNumbers?>>(emptyMap())
    private val asked = mutableSetOf<String>()
    private val askedNumbers = mutableSetOf<String>()

    /** Reads the cards of [uids] not read yet, and the numbers of the people followed ([followed]). */
    suspend fun load(uids: Collection<String>, followed: Collection<String>) {
        for (uid in uids) {
            if (!asked.add(uid)) continue
            when (val card = following.card(uid)) {
                is GroupResult.Ok -> cards.update { it + (uid to card.value) }
                is GroupResult.Problem -> asked.remove(uid) // offline: tried again with the next change
            }
        }
        for (uid in followed) {
            if (!askedNumbers.add(uid)) continue
            when (val read = following.numbers(uid)) {
                is GroupResult.Ok -> numbers.update { it + (uid to read.value) }
                is GroupResult.Problem -> askedNumbers.remove(uid)
            }
        }
    }

    /** After an unfollow the numbers can't be read any more; after a follow they may be. */
    fun forgetNumbers(uid: String) {
        askedNumbers.remove(uid)
        numbers.update { it - uid }
    }
}

/**
 * People (Tier 2 S1), from Profile's row or a follow link: requests, followers, following and the
 * user's follow link. Lists are live while the page is shown.
 */
@HiltViewModel
class PeopleViewModel @Inject constructor(
    private val following: Following,
    accounts: AccountRepository,
    settings: SettingsRepository,
    private val pendingFollow: PendingFollow,
    private val time: TimeSource,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val details = PeopleDetails(following)
    private val activity = MutableStateFlow(PeopleActivity())
    private val showFollowing = saved.getStateFlow(KEY_TAB, false)
    private val link = MutableStateFlow<FollowLinkUi?>(null)

    /** The follow link's message to share, once per tap. */
    private val shares = Channel<String>(Channel.CONFLATED)
    val shareRequests: Flow<String> = shares.receiveAsFlow()

    val followLink: StateFlow<FollowLinkUi?> = link

    private fun today(): LocalDate = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(ZoneId.systemDefault()).toLocalDate()

    val state: StateFlow<PeopleUi?> = combine(
        accounts.account,
        following.people.onStart { emit(null) },
        settings.settings.map { it.approveFollowers },
        combine(details.cards, details.numbers, showFollowing, activity) { c, n, tab, a -> Quad(c, n, tab, a) },
    ) { account, live, approve, (cards, numbers, tab, now) ->
        if (account == null) return@combine PeopleUi(emptyList(), emptyList(), emptyList(), approve, signedOut = true)
        val people = (live as? Live.Ready)?.value
        val problem = (live as? Live.Failed)?.problem?.let(::peopleListProblem)
        val today = today()
        // A person without a card (an older Stoic or a deleted account) is left out until it shows.
        fun row(uid: String): PersonUi? {
            val card = cards[uid] ?: return null
            return PersonUi(uid, card.name, numbers[uid]?.let { personLine(it, today) })
        }
        PeopleUi(
            followers = people?.followers.orEmpty().mapNotNull { row(it.from) },
            following = people?.following.orEmpty().mapNotNull { row(it.to) },
            requests = people?.requests.orEmpty().mapNotNull { row(it.from)?.copy(line = null) },
            approveFollowers = approve,
            showFollowing = tab,
            message = now.message ?: problem,
            busy = now.busy,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Names and numbers of whoever shows up in the lists.
        viewModelScope.launch {
            following.people.collect { live ->
                val people = (live as? Live.Ready)?.value ?: return@collect
                details.load(everyone(people), people.following.map { it.to })
            }
        }
        // A follow link: once signed in, look its code up and ask "Follow …?".
        viewModelScope.launch {
            combine(pendingFollow.code, accounts.account) { code, account -> if (code != null && account != null) account.uid else null }
                .collect { me ->
                    if (me == null) return@collect
                    val code = pendingFollow.take() ?: return@collect
                    openLink(me, code)
                }
        }
    }

    private suspend fun openLink(me: String, code: String) {
        activity.value = PeopleActivity(busy = true)
        when (val found = following.findByCode(code)) {
            is GroupResult.Problem -> activity.value = PeopleActivity(message = followProblemText(found.problem, null))
            is GroupResult.Ok -> {
                val card = found.value
                val people = (following.people.replayCache.firstOrNull() as? Live.Ready)?.value
                activity.value = PeopleActivity(
                    message = when {
                        card.uid == me -> "That's your own follow link. Share it with a friend."
                        people != null && followStateOf(people, card.uid) == FollowState.FOLLOWING -> "You already follow ${card.name}."
                        people != null && followStateOf(people, card.uid) == FollowState.REQUESTED -> "You already asked to follow ${card.name}."
                        else -> null
                    },
                )
                if (activity.value.message == null) link.value = FollowLinkUi(card)
            }
        }
    }

    private fun everyone(people: People) =
        (people.followers.map { it.from } + people.following.map { it.to } + people.requests.map { it.from }).distinct()

    fun selectTab(following: Boolean) {
        saved[KEY_TAB] = following
    }

    fun accept(uid: String) = perform {
        when (val result = following.accept(uid)) {
            is GroupResult.Ok -> PeopleActivity(message = "${nameOf(uid)} follows you now.")
            is GroupResult.Problem -> PeopleActivity(
                // The request is gone: they took it back meanwhile.
                message = if (result.problem == GroupProblem.NO_SUCH_CODE) "${nameOf(uid)} took the request back." else followProblemText(result.problem, nameOf(uid)),
            )
        }
    }

    fun decline(uid: String) = perform {
        when (val result = following.removeFollower(uid)) {
            is GroupResult.Ok -> PeopleActivity()
            is GroupResult.Problem -> PeopleActivity(message = followProblemText(result.problem, nameOf(uid)))
        }
    }

    /** "Follow" in the follow link's dialog. */
    fun followFromLink() {
        val card = link.value?.card ?: return
        link.value = null
        perform {
            when (val result = following.follow(card.uid)) {
                is GroupResult.Ok -> {
                    details.forgetNumbers(card.uid)
                    PeopleActivity(message = followDoneText(card.name, result.value))
                }
                is GroupResult.Problem -> PeopleActivity(message = followProblemText(result.problem, card.name))
            }
        }
    }

    fun dismissLink() {
        link.value = null
    }

    fun shareLink() = perform {
        when (val card = following.myCard()) {
            is GroupResult.Ok -> {
                shares.trySend(FollowLinks.message(card.value.code))
                PeopleActivity()
            }
            is GroupResult.Problem -> PeopleActivity(
                message = if (card.problem == GroupProblem.OFFLINE) followProblemText(card.problem, null) else "Couldn't make your follow link. Try again in a moment.",
            )
        }
    }

    private fun nameOf(uid: String) = details.cards.value[uid]?.name ?: "Your friend"

    private fun perform(action: suspend () -> PeopleActivity) {
        if (activity.value.busy) return
        activity.value = PeopleActivity(busy = true)
        viewModelScope.launch { activity.value = action() }
    }

    private data class Quad(val cards: Map<String, FollowCard?>, val numbers: Map<String, FollowNumbers?>, val tab: Boolean, val activity: PeopleActivity)

    private companion object {
        const val KEY_TAB = "people_following"
    }
}

/**
 * Someone else's page (Tier 2 S1), from a People list: what they let the user see, and Follow,
 * Cancel request, Unfollow, Remove from followers. [name] comes with the route, so the page has a
 * title before (or without) a connection.
 */
@HiltViewModel
class PersonViewModel @Inject constructor(
    private val following: Following,
    private val time: TimeSource,
    saved: SavedStateHandle,
) : ViewModel() {
    private val uid: String = saved.get<String>("uid").orEmpty()
    private val routeName: String = saved.get<String>("name").orEmpty().ifEmpty { "Stoic friend" }
    private val details = PeopleDetails(following)
    private val activity = MutableStateFlow(PeopleActivity())

    val state: StateFlow<PersonPageUi?> = combine(
        following.people.onStart { emit(null) },
        details.cards,
        details.numbers,
        activity,
    ) { live, cards, numbers, now ->
        val people = (live as? Live.Ready)?.value ?: return@combine null
        val card = cards[uid]
        val follow = followStateOf(people, uid)
        val today = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(ZoneId.systemDefault()).toLocalDate()
        PersonPageUi(
            uid = uid,
            name = card?.name ?: routeName,
            follow = follow,
            followsYou = people.followsMe(uid),
            stats = if (follow == FollowState.FOLLOWING) personStats(numbers[uid] ?: EMPTY, today) else null,
            approvesFollowers = card?.approvesFollowers ?: true,
            message = now.message,
            busy = now.busy,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            following.people.collect { live ->
                val people = (live as? Live.Ready)?.value ?: return@collect
                val followed = followStateOf(people, uid) == FollowState.FOLLOWING
                if (!followed) details.forgetNumbers(uid)
                details.load(listOf(uid), if (followed) listOf(uid) else emptyList())
            }
        }
    }

    private val name: String get() = state.value?.name ?: routeName

    fun follow() = perform {
        when (val result = following.follow(uid)) {
            is GroupResult.Ok -> PeopleActivity(message = if (result.value == FollowStatus.FOLLOWING) "You follow $name now." else null)
            is GroupResult.Problem -> PeopleActivity(message = followProblemText(result.problem, name))
        }
    }

    fun unfollow() = perform {
        when (val result = following.unfollow(uid)) {
            is GroupResult.Ok -> PeopleActivity()
            is GroupResult.Problem -> PeopleActivity(message = followProblemText(result.problem, name))
        }
    }

    fun removeFollower() = perform {
        when (val result = following.removeFollower(uid)) {
            is GroupResult.Ok -> PeopleActivity(message = "$name no longer follows you.")
            is GroupResult.Problem -> PeopleActivity(message = followProblemText(result.problem, name))
        }
    }

    private fun perform(action: suspend () -> PeopleActivity) {
        if (activity.value.busy) return
        activity.value = PeopleActivity(busy = true)
        viewModelScope.launch { activity.value = action() }
    }

    private companion object {
        /** A person followed who hasn't sent numbers yet (they haven't opened Stoic since). */
        val EMPTY = FollowNumbers(0, 0, 0, 0, 0)
    }
}
