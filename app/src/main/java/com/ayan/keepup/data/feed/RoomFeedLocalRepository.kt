package com.ayan.keepup.data.feed

import com.ayan.keepup.data.db.FeedChoiceEntity
import com.ayan.keepup.data.db.FeedDao
import com.ayan.keepup.data.db.FeedUploadEntity
import com.ayan.keepup.data.db.FriendCardEntity
import com.ayan.keepup.data.db.FriendFeedEntity
import com.ayan.keepup.data.db.FriendKudosEntity
import com.ayan.keepup.domain.model.DayPart
import com.ayan.keepup.domain.model.FeedCard
import com.ayan.keepup.domain.model.FeedUpload
import com.ayan.keepup.domain.model.FriendCard
import com.ayan.keepup.domain.model.KudosRef
import com.ayan.keepup.domain.repository.FeedLocalRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** The feed's tables in Room (v6, Tier 2 S2). */
@Singleton
class RoomFeedLocalRepository @Inject constructor(private val dao: FeedDao) : FeedLocalRepository {

    override fun observeChoices(): Flow<Map<Long, Boolean>> =
        dao.observeChoices().map { rows -> rows.associate { it.sessionId to it.shared } }

    override suspend fun setChoice(sessionId: Long, shared: Boolean) = dao.upsertChoice(FeedChoiceEntity(sessionId, shared))

    override suspend fun uploads(uid: String): List<FeedUpload> =
        dao.uploads(uid).map { FeedUpload(it.sessionId, it.cardId, it.contentKey) }

    override suspend fun saveUploads(uid: String, saved: List<FeedUpload>, removed: Collection<Long>) =
        dao.saveUploads(uid, saved.map { FeedUploadEntity(uid, it.sessionId, it.cardId, it.contentKey) }, removed.toList())

    override suspend fun clearUploads(uid: String) = dao.clearUploads(uid)

    override fun observeFriendCards(viewer: String): Flow<List<FriendCard>> =
        combine(dao.observeFriendCards(viewer), dao.observeFriendFeeds(viewer), dao.observeFriendKudos(viewer)) { cards, feeds, kudos ->
            val names = feeds.associate { it.ownerUid to it.name }
            val counts = kudos.associateBy { it.ownerUid to it.cardId }
            cards.mapNotNull { row ->
                val k = counts[row.ownerUid to row.cardId]
                row.toCard()?.let { FriendCard(row.ownerUid, names[row.ownerUid] ?: "Stoic friend", it, k?.count ?: 0, k?.given == true) }
            }
        }

    override suspend fun friendRevisions(viewer: String): Map<String, Pair<String, Long>> =
        dao.friendFeeds(viewer).associate { it.ownerUid to (it.name to it.rev) }

    override suspend fun friendCardRevisions(viewer: String, owner: String): Map<String, Long> =
        dao.friendCards(viewer, owner).associate { it.cardId to it.rev }

    override suspend fun applyFriend(viewer: String, owner: String, name: String, rev: Long, upserts: List<FeedCard>, deleted: Collection<String>) =
        dao.applyFriend(FriendFeedEntity(viewer, owner, name, rev), upserts.map { it.toRow(viewer, owner) }, deleted.toList())

    override suspend fun dropFriend(viewer: String, owner: String) = dao.dropFriend(viewer, owner)

    override suspend fun clearFriendsExcept(viewer: String?) {
        if (viewer == null) {
            dao.deleteAllCards()
            dao.deleteAllFeeds()
            dao.deleteAllKudos()
        } else {
            dao.deleteCardsExcept(viewer)
            dao.deleteFeedsExcept(viewer)
            dao.deleteKudosExcept(viewer)
        }
    }

    override suspend fun applyKudosCounts(viewer: String, owner: String, counts: Map<String, Int>) =
        dao.applyKudosCounts(viewer, owner, counts)

    override suspend fun setKudos(viewer: String, owner: String, cardId: String, given: Boolean, count: Int) =
        dao.upsertFriendKudos(listOf(FriendKudosEntity(viewer, owner, cardId, count.coerceAtLeast(0), given)))

    override suspend fun markGiven(viewer: String, given: Set<KudosRef>) =
        dao.markGiven(viewer, given.map { it.author to it.cardId }.toSet())

    private fun FeedCard.toRow(viewer: String, owner: String) = FriendCardEntity(
        viewerUid = viewer,
        ownerUid = owner,
        cardId = id,
        rev = rev,
        day = day,
        part = part.key,
        title = title,
        category = category,
        focusSeconds = focusSeconds,
        pauses = pauses,
        breakMinutes = breakMinutes,
        blocks = blocks.joinToString(",") { FeedCard.percentOf(it).toString() },
    )

    private fun FriendCardEntity.toCard(): FeedCard? = FeedCard(
        id = cardId,
        rev = rev,
        day = day,
        part = DayPart.ofKey(part) ?: return null,
        title = title,
        category = category,
        focusSeconds = focusSeconds,
        pauses = pauses,
        breakMinutes = breakMinutes,
        blocks = blocks.split(',').mapNotNull { it.toIntOrNull()?.div(100f) },
    )
}
