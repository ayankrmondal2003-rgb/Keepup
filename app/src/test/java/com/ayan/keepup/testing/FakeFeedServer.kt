package com.ayan.keepup.testing

import com.ayan.keepup.domain.model.FeedCard
import com.ayan.keepup.domain.model.FeedHeader
import com.ayan.keepup.domain.model.FeedUpload
import com.ayan.keepup.domain.model.FriendCard
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.KudosPerson
import com.ayan.keepup.domain.model.KudosRef
import com.ayan.keepup.domain.repository.FeedLocalRepository
import com.ayan.keepup.domain.repository.FeedRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * The feed's Firestore part in memory (Tier 2 S2), with the same transaction as the app's
 * repository. [readers]: who may read whose feed (owner → readers), as the rules' follower check;
 * [reads] counts document reads, [offline] makes every call fail as with no connection.
 */
class FakeFeedServer(override val available: Boolean = true) : FeedRepository {
    val headers = mutableMapOf<String, FeedHeader>()
    val cards = mutableMapOf<String, MutableMap<String, FeedCard>>()
    val readers = mutableMapOf<String, MutableSet<String>>()
    var me: String = "me"
    var offline = false
    var reads = 0
    var writes = 0

    private fun mayRead(owner: String) = owner == me || me in readers[owner].orEmpty()

    override suspend fun header(uid: String): GroupResult<FeedHeader?> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        if (!mayRead(uid)) return GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        reads++
        return GroupResult.Ok(headers[uid])
    }

    override suspend fun cards(uid: String, ids: Collection<String>): GroupResult<List<FeedCard>> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        if (!mayRead(uid)) return GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        val found = ids.mapNotNull { cards[uid]?.get(it) }
        reads += maxOf(1, found.size)
        return GroupResult.Ok(found)
    }

    override suspend fun publish(uid: String, name: String, cards: List<FeedCard>, changed: Set<String>): GroupResult<FeedHeader> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        reads++
        val old = headers[uid]
        val listed = old?.cards.orEmpty()
        val wanted = cards.map { it.id }.toSet()
        val toWrite = cards.filter { it.id in changed || it.id !in listed }
        val deletes = listed.keys - wanted
        if (old != null && toWrite.isEmpty() && deletes.isEmpty() && old.name == name) return GroupResult.Ok(old)
        val rev = (old?.rev ?: 0L) + 1L
        val header = FeedHeader(name, rev, listed.filterKeys { it in wanted } + toWrite.associate { it.id to rev })
        headers[uid] = header
        val mine = this.cards.getOrPut(uid) { mutableMapOf() }
        toWrite.forEach { mine[it.id] = it.copy(rev = rev) }
        deletes.forEach { mine.remove(it) }
        writes += 1 + toWrite.size + deletes.size
        return GroupResult.Ok(header)
    }

    override suspend fun deleteFeed(uid: String): GroupResult<Unit> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        reads++
        kudos.remove(uid)
        tally.remove(uid)
        headers.remove(uid)
        cards.remove(uid)
        return GroupResult.Ok(Unit)
    }

    /** What 0.7.0 does when sharing goes off: the cards and the header only (kudos and counts stay). */
    fun deleteFeedLikeVersion070(uid: String) {
        headers.remove(uid)
        cards.remove(uid)
    }

    // ---- Kudos (S3), checked as firestore.rules checks them ----

    /** author → card → giver → kudos. */
    val kudos = mutableMapOf<String, MutableMap<String, MutableMap<String, KudosPerson>>>()

    /** author → card → count (feeds/{author}/tally/kudos). */
    val tally = mutableMapOf<String, MutableMap<String, Int>>()

    /** The server clock for kudos times (each kudos gets a later time than the one before). */
    var clock: () -> Long = { 1_000_000L }
    private var lastAt = 0L

    override suspend fun kudosCounts(author: String): GroupResult<Map<String, Int>> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        if (!mayRead(author)) return GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        reads++
        return GroupResult.Ok(tally[author].orEmpty().toMap())
    }

    override suspend fun giveKudos(author: String, cardId: String, me: String, name: String): GroupResult<Unit> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        val onFeed = cards[author]?.containsKey(cardId) == true
        val already = kudos[author]?.get(cardId)?.containsKey(me) == true
        if (me != this.me || me == author || me !in readers[author].orEmpty() || !onFeed || already) return GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        lastAt = maxOf(clock(), lastAt + 1)
        kudos.getOrPut(author) { mutableMapOf() }.getOrPut(cardId) { mutableMapOf() }[me] = KudosPerson(me, name, lastAt)
        val counts = tally.getOrPut(author) { mutableMapOf() }
        counts[cardId] = (counts[cardId] ?: 0) + 1
        writes += 2
        return GroupResult.Ok(Unit)
    }

    override suspend fun takeBackKudos(author: String, cardId: String, me: String): GroupResult<Unit> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        val given = kudos[author]?.get(cardId)
        if (me != this.me || given?.containsKey(me) != true) return GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        given.remove(me)
        val counts = tally.getOrPut(author) { mutableMapOf() }
        counts[cardId] = (counts[cardId] ?: 0) - 1
        writes += 2
        return GroupResult.Ok(Unit)
    }

    override suspend fun kudosGiven(me: String): GroupResult<List<KudosRef>> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        if (me != this.me) return GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        val found = kudos.flatMap { (author, byCard) -> byCard.filterValues { me in it }.keys.map { KudosRef(author, it) } }
        reads += maxOf(1, found.size)
        return GroupResult.Ok(found)
    }

    override suspend fun kudosOn(me: String, cardId: String, afterMillis: Long?): GroupResult<List<KudosPerson>> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        if (me != this.me) return GroupResult.Problem(GroupProblem.NOT_ALLOWED)
        val found = kudos[me]?.get(cardId).orEmpty().values.filter { afterMillis == null || it.atMillis > afterMillis }
        reads += maxOf(1, found.size)
        return GroupResult.Ok(found.sortedByDescending { it.atMillis })
    }

    override suspend fun clearKudos(me: String, keep: Set<String>): GroupResult<Int> {
        if (offline) return GroupResult.Problem(GroupProblem.OFFLINE)
        reads++
        val counts = tally[me] ?: return GroupResult.Ok(0)
        val gone = counts.keys - keep
        gone.forEach { card ->
            reads += maxOf(1, kudos[me]?.get(card)?.size ?: 0)
            kudos[me]?.remove(card)
            counts.remove(card)
        }
        return GroupResult.Ok(gone.size)
    }

    fun countOf(author: String, cardId: String): Int = tally[author]?.get(cardId) ?: 0
}

/** The feed's Room tables in memory. */
class FakeFeedLocal : FeedLocalRepository {
    val choices = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val uploads = mutableMapOf<String, MutableMap<Long, FeedUpload>>()
    private val feeds = MutableStateFlow<Map<Pair<String, String>, Pair<String, Long>>>(emptyMap())
    private val friendCards = MutableStateFlow<Map<Pair<String, String>, Map<String, FeedCard>>>(emptyMap())

    /** (viewer, owner, card) → (count, given). */
    val friendKudos = MutableStateFlow<Map<Triple<String, String, String>, Pair<Int, Boolean>>>(emptyMap())

    override fun observeChoices(): Flow<Map<Long, Boolean>> = choices

    override suspend fun setChoice(sessionId: Long, shared: Boolean) {
        choices.value = choices.value + (sessionId to shared)
    }

    override suspend fun uploads(uid: String): List<FeedUpload> = uploads[uid].orEmpty().values.toList()

    override suspend fun saveUploads(uid: String, saved: List<FeedUpload>, removed: Collection<Long>) {
        val mine = uploads.getOrPut(uid) { mutableMapOf() }
        saved.forEach { mine[it.sessionId] = it }
        removed.forEach { mine.remove(it) }
    }

    override suspend fun clearUploads(uid: String) {
        uploads.remove(uid)
    }

    override fun observeFriendCards(viewer: String): Flow<List<FriendCard>> = combine(friendCards, feeds, friendKudos) { all, names, kudos ->
        all.filterKeys { it.first == viewer }.flatMap { (key, cards) ->
            cards.values.map {
                val k = kudos[Triple(viewer, key.second, it.id)]
                FriendCard(key.second, names[key]?.first ?: "Stoic friend", it, k?.first ?: 0, k?.second == true)
            }
        }
    }

    override suspend fun friendRevisions(viewer: String): Map<String, Pair<String, Long>> =
        feeds.value.filterKeys { it.first == viewer }.mapKeys { it.key.second }

    override suspend fun friendCardRevisions(viewer: String, owner: String): Map<String, Long> =
        friendCards.value[viewer to owner].orEmpty().mapValues { it.value.rev }

    override suspend fun applyFriend(viewer: String, owner: String, name: String, rev: Long, upserts: List<FeedCard>, deleted: Collection<String>) {
        val key = viewer to owner
        val now = friendCards.value[key].orEmpty() - deleted.toSet() + upserts.associateBy { it.id }
        friendCards.value = friendCards.value + (key to now)
        feeds.value = feeds.value + (key to (name to rev))
    }

    override suspend fun dropFriend(viewer: String, owner: String) {
        friendCards.value = friendCards.value - (viewer to owner)
        feeds.value = feeds.value - (viewer to owner)
        friendKudos.value = friendKudos.value.filterKeys { !(it.first == viewer && it.second == owner) }
    }

    override suspend fun clearFriendsExcept(viewer: String?) {
        friendCards.value = friendCards.value.filterKeys { it.first == viewer }
        feeds.value = feeds.value.filterKeys { it.first == viewer }
        friendKudos.value = friendKudos.value.filterKeys { it.first == viewer }
    }

    override suspend fun applyKudosCounts(viewer: String, owner: String, counts: Map<String, Int>) {
        val kept = friendCards.value[viewer to owner].orEmpty().keys
        val others = friendKudos.value.filterKeys { !(it.first == viewer && it.second == owner) }
        val mine = kept.associate { id ->
            val key = Triple(viewer, owner, id)
            key to ((counts[id] ?: 0) to (friendKudos.value[key]?.second == true))
        }
        friendKudos.value = others + mine
    }

    override suspend fun setKudos(viewer: String, owner: String, cardId: String, given: Boolean, count: Int) {
        friendKudos.value = friendKudos.value + (Triple(viewer, owner, cardId) to (count.coerceAtLeast(0) to given))
    }

    override suspend fun markGiven(viewer: String, given: Set<KudosRef>) {
        val rows = friendCards.value.filterKeys { it.first == viewer }.flatMap { (key, cards) ->
            cards.keys.map { id ->
                val k = Triple(viewer, key.second, id)
                k to ((friendKudos.value[k]?.first ?: 0) to (KudosRef(key.second, id) in given))
            }
        }
        friendKudos.value = friendKudos.value + rows
    }

    fun cardsOf(viewer: String, owner: String): Map<String, FeedCard> = friendCards.value[viewer to owner].orEmpty()
}
