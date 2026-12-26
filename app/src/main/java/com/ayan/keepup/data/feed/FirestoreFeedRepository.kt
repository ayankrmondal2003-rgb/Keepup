package com.ayan.keepup.data.feed

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.data.account.awaitResult
import com.ayan.keepup.data.sync.FirestoreProvider
import com.ayan.keepup.domain.model.DayPart
import com.ayan.keepup.domain.model.FeedCard
import com.ayan.keepup.domain.model.FeedHeader
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.repository.FeedRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * The feed in Cloud Firestore (Tier 2 S2); `firestore.rules` ("Feed") has the layout and checks.
 * `feeds/{uid}` = { name, rev, cards: { cardId: rev } }, `feeds/{uid}/cards/{cardId}` = one shared
 * session. Every read goes to the server (a cached header would hide what changed); no index needed
 * (the card read is a query on document IDs).
 */
@Singleton
class FirestoreFeedRepository @Inject constructor(
    private val provider: FirestoreProvider,
    private val log: AppLogger,
) : FeedRepository {

    override val available: Boolean = provider.available

    override suspend fun header(uid: String): GroupResult<FeedHeader?> = call("header") { db ->
        GroupResult.Ok(db.collection(FEEDS).document(uid).get(Source.SERVER).awaitResult().toHeader())
    }

    override suspend fun cards(uid: String, ids: Collection<String>): GroupResult<List<FeedCard>> = call("cards") { db ->
        val cards = db.collection(FEEDS).document(uid).collection(CARDS)
        val found = ids.toList().chunked(IN_LIMIT).flatMap { chunk ->
            cards.whereIn(FieldPath.documentId(), chunk).get(Source.SERVER).awaitResult().documents.mapNotNull { it.toCard() }
        }
        GroupResult.Ok(found)
    }

    override suspend fun publish(uid: String, name: String, cards: List<FeedCard>, changed: Set<String>): GroupResult<FeedHeader> =
        call("publish") { db ->
            val headerRef = db.collection(FEEDS).document(uid)
            val cardsRef = headerRef.collection(CARDS)
            val header = db.runTransaction { tx ->
                val old = tx.get(headerRef).toHeader()
                val listed = old?.cards.orEmpty()
                val wanted = cards.map { it.id }.toSet()
                val writes = cards.filter { it.id in changed || it.id !in listed }
                val deletes = listed.keys - wanted
                if (old != null && writes.isEmpty() && deletes.isEmpty() && old.name == name) return@runTransaction old
                val rev = (old?.rev ?: 0L) + 1L
                val entries = listed.filterKeys { it in wanted } + writes.associate { it.id to rev }
                tx.set(headerRef, mapOf("name" to name, "rev" to rev, "cards" to entries))
                writes.forEach { tx.set(cardsRef.document(it.id), cardFields(it, rev)) }
                deletes.forEach { tx.delete(cardsRef.document(it)) }
                FeedHeader(name, rev, entries)
            }.awaitResult()
            GroupResult.Ok(header)
        }

    override suspend fun deleteFeed(uid: String): GroupResult<Unit> = call("delete") { db ->
        val headerRef = db.collection(FEEDS).document(uid)
        // Every card document, also any the header no longer lists.
        val cards = headerRef.collection(CARDS).get(Source.SERVER).awaitResult().documents
        cards.chunked(BATCH_LIMIT).forEach { chunk ->
            db.batch().apply { chunk.forEach { delete(it.reference) } }.commit().awaitResult()
        }
        headerRef.delete().awaitResult()
        if (cards.isNotEmpty()) log.info(TAG, "feed deleted: ${cards.size} cards")
        GroupResult.Ok(Unit)
    }

    private fun cardFields(card: FeedCard, rev: Long) = mapOf(
        "rev" to rev,
        "day" to card.day.toLong(),
        "part" to card.part.key,
        "title" to card.title,
        "category" to card.category,
        "focusSeconds" to card.focusSeconds,
        "pauses" to card.pauses.toLong(),
        "breakMinutes" to card.breakMinutes.toLong(),
        "blocks" to card.blocks.map { FeedCard.percentOf(it).toLong() },
    )

    private suspend fun <T> call(what: String, block: suspend (FirebaseFirestore) -> GroupResult<T>): GroupResult<T> {
        val db = provider.firestore ?: return GroupResult.Problem(GroupProblem.FAILED)
        return try {
            block(db)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val problem = when {
                FirestoreProvider.isOffline(e) -> GroupProblem.OFFLINE
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> GroupProblem.NOT_ALLOWED
                else -> GroupProblem.FAILED
            }
            // A refused read is normal (removed as a follower): no stack trace for it either.
            log.warn(TAG, "$what failed: ${e.code}", if (problem == GroupProblem.FAILED) e else null)
            GroupResult.Problem(problem)
        } catch (e: Exception) {
            log.warn(TAG, "$what failed: ${e.javaClass.simpleName}", e)
            GroupResult.Problem(GroupProblem.FAILED)
        }
    }

    // Field reads that never throw on a wrong type (as in the other Firestore repositories).
    private fun DocumentSnapshot.long(field: String): Long? = (get(field) as? Number)?.toLong()

    private fun DocumentSnapshot.text(field: String): String? = get(field) as? String

    private fun DocumentSnapshot.toHeader(): FeedHeader? {
        if (!exists()) return null
        val cards = (get("cards") as? Map<*, *>).orEmpty().mapNotNull { (key, value) ->
            val id = key as? String ?: return@mapNotNull null
            val rev = (value as? Number)?.toLong() ?: return@mapNotNull null
            id to rev
        }.toMap()
        return FeedHeader(name = text("name") ?: "Stoic friend", rev = long("rev") ?: 0L, cards = cards)
    }

    private fun DocumentSnapshot.toCard(): FeedCard? {
        if (!exists()) return null
        val blocks = (get("blocks") as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toFloat()?.div(100f)?.coerceIn(0f, 1f) }
        return FeedCard(
            id = id,
            rev = long("rev") ?: return null,
            day = long("day")?.toInt() ?: return null,
            part = DayPart.ofKey(text("part")) ?: return null,
            title = text("title") ?: return null,
            category = text("category") ?: return null,
            focusSeconds = long("focusSeconds") ?: return null,
            pauses = long("pauses")?.toInt() ?: 0,
            breakMinutes = long("breakMinutes")?.toInt() ?: 0,
            blocks = blocks.takeIf { it.size == FeedCard.BLOCK_COUNT } ?: List(FeedCard.BLOCK_COUNT) { 1f },
        )
    }

    private companion object {
        const val TAG = "KeepupFeed"
        const val FEEDS = "feeds"
        const val CARDS = "cards"
        const val IN_LIMIT = 30
        const val BATCH_LIMIT = 400
    }
}
