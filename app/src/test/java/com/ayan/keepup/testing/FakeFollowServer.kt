package com.ayan.keepup.testing

import com.ayan.keepup.domain.model.Follow
import com.ayan.keepup.domain.model.FollowCard
import com.ayan.keepup.domain.model.FollowNumbers
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.repository.FollowRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Following on a pretend server (Tier 2 S1), with firestore.rules' checks: both people need a card,
 * a request when the other approves followers, only the person asked accepts, either ends a follow.
 * [offline] makes every call fail as offline.
 */
class FakeFollowServer(override val available: Boolean = true) : FollowRepository {
    val cards = mutableMapOf<String, FollowCard>()
    val codes = mutableMapOf<String, String>()
    val follows = MutableStateFlow<Map<String, Follow>>(emptyMap())
    val numbers = mutableMapOf<String, FollowNumbers>()
    var offline = false
    var cardWrites = 0
    private var nextCode = 0

    private fun <T> online(block: () -> GroupResult<T>): GroupResult<T> = if (offline) GroupResult.Problem(GroupProblem.OFFLINE) else block()

    override suspend fun card(uid: String) = online { GroupResult.Ok(cards[uid]) }

    override suspend fun findByCode(code: String) = online { GroupResult.Ok(codes[code]?.let { cards[it] }) }

    override suspend fun saveCard(uid: String, name: String, approvesFollowers: Boolean) = online {
        cardWrites++
        val code = cards[uid]?.code ?: "CODE${nextCode++}".also { codes[it] = uid }
        val card = FollowCard(uid, name, approvesFollowers, code)
        cards[uid] = card
        GroupResult.Ok(card)
    }

    override fun follows(uid: String): Flow<Live<List<Follow>>> =
        follows.map { all -> Live.Ready(all.values.filter { it.from == uid || it.to == uid }) }

    override suspend fun follow(from: String, to: String): GroupResult<FollowStatus> = online {
        follows.value[Follow.id(from, to)]?.let { return@online GroupResult.Ok(it.status) }
        if (from !in cards) return@online GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        val target = cards[to] ?: return@online GroupResult.Problem(GroupProblem.NO_SUCH_CODE)
        val status = if (target.approvesFollowers) FollowStatus.REQUESTED else FollowStatus.FOLLOWING
        follows.value = follows.value + (Follow.id(from, to) to Follow(from, to, status, follows.value.size.toLong()))
        GroupResult.Ok(status)
    }

    override suspend fun accept(from: String, to: String): GroupResult<Unit> = online {
        val request = follows.value[Follow.id(from, to)]
            ?: return@online GroupResult.Problem(GroupProblem.NO_SUCH_CODE)
        if (request.status != FollowStatus.REQUESTED) return@online GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        follows.value = follows.value + (request.id to request.copy(status = FollowStatus.FOLLOWING))
        GroupResult.Ok(Unit)
    }

    override suspend fun remove(from: String, to: String): GroupResult<Unit> = online {
        follows.value = follows.value - Follow.id(from, to)
        GroupResult.Ok(Unit)
    }

    override suspend fun publishNumbers(uid: String, numbers: FollowNumbers) = online {
        this.numbers[uid] = numbers
        GroupResult.Ok(Unit)
    }

    override suspend fun numbers(uid: String) = online { GroupResult.Ok(numbers[uid]) }

    override suspend fun deleteAll(uid: String): GroupResult<Unit> = online {
        follows.value = follows.value.filterValues { it.from != uid && it.to != uid }
        numbers.remove(uid)
        cards.remove(uid)?.let { codes.remove(it.code) }
        GroupResult.Ok(Unit)
    }
}
