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
import com.ayan.keepup.domain.model.KudosPerson
import com.ayan.keepup.domain.model.KudosRef
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import java.util.Date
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
        // S3: every card's kudos and the counts first (they would stay behind the deleted cards).
        when (val cleared = clearKudos(uid, emptySet())) {
            is GroupResult.Problem -> return@call GroupResult.Problem(cleared.problem)
            is GroupResult.Ok -> Unit
        }
        tallyRef(db, uid).delete().awaitResult()
        // Every card document, also any the header no longer lists.
        val cards = headerRef.collection(CARDS).get(Source.SERVER).awaitResult().documents
        cards.chunked(BATCH_LIMIT).forEach { chunk ->
            db.batch().apply { chunk.forEach { delete(it.reference) } }.commit().awaitResult()
        }
        headerRef.delete().awaitResult()
        if (cards.isNotEmpty()) log.info(TAG, "feed deleted: ${cards.size} cards")
        GroupResult.Ok(Unit)
    }

    // ---- Kudos (S3) ----

    override suspend fun kudosCounts(author: String): GroupResult<Map<String, Int>> = call("kudos counts") { db ->
        GroupResult.Ok(tallyRef(db, author).get(Source.SERVER).awaitResult().counts())
    }

    override suspend fun giveKudos(author: String, cardId: String, me: String, name: String): GroupResult<Unit> = call("kudos") { db ->
        // The kudos and the count together: the rules accept neither alone.
        db.batch().apply {
            set(kudosRef(db, author, cardId, me), mapOf("giver" to me, "author" to author, "name" to name, "at" to FieldValue.serverTimestamp()))
            set(tallyRef(db, author), mapOf("cards" to mapOf(cardId to FieldValue.increment(1)), "last" to cardId), SetOptions.merge())
        }.commit().awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun takeBackKudos(author: String, cardId: String, me: String): GroupResult<Unit> = call("kudos back") { db ->
        db.batch().apply {
            delete(kudosRef(db, author, cardId, me))
            set(tallyRef(db, author), mapOf("cards" to mapOf(cardId to FieldValue.increment(-1)), "last" to cardId), SetOptions.merge())
        }.commit().awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun kudosGiven(me: String): GroupResult<List<KudosRef>> = call("kudos given") { db ->
        val found = db.collectionGroup(KUDOS).whereEqualTo("giver", me).get(Source.SERVER).awaitResult().documents
        GroupResult.Ok(found.mapNotNull { doc ->
            // feeds/{author}/cards/{cardId}/kudos/{me}
            val card = doc.reference.parent.parent ?: return@mapNotNull null
            val author = card.parent.parent?.id ?: return@mapNotNull null
            KudosRef(author, card.id)
        })
    }

    override suspend fun kudosOn(me: String, cardId: String, afterMillis: Long?): GroupResult<List<KudosPerson>> = call("kudos list") { db ->
        val all = db.collection(FEEDS).document(me).collection(CARDS).document(cardId).collection(KUDOS)
        val query = if (afterMillis != null) all.whereGreaterThan("at", Timestamp(Date(afterMillis))) else all
        val people = query.get(Source.SERVER).awaitResult().documents.mapNotNull { doc ->
            KudosPerson(doc.id, doc.text("name") ?: "Stoic friend", (doc.get("at") as? Timestamp)?.toDate()?.time ?: 0L)
        }
        GroupResult.Ok(people.sortedByDescending { it.atMillis })
    }

    override suspend fun clearKudos(me: String, keep: Set<String>): GroupResult<Int> = call("kudos clean-up") { db ->
        val counts = tallyRef(db, me).get(Source.SERVER).awaitResult().counts()
        val gone = counts.keys - keep
        if (gone.isEmpty()) return@call GroupResult.Ok(0)
        for (cardId in gone) {
            if ((counts[cardId] ?: 0) > 0) {
                val given = db.collection(FEEDS).document(me).collection(CARDS).document(cardId).collection(KUDOS)
                    .get(Source.SERVER).awaitResult().documents
                given.chunked(BATCH_LIMIT).forEach { chunk ->
                    db.batch().apply { chunk.forEach { delete(it.reference) } }.commit().awaitResult()
                }
            }
        }
        // Only these entries go (FieldValue.delete), so a kudos given meanwhile on a kept card stays counted.
        val removals = gone.associate { FieldPath.of("cards", it) to FieldValue.delete() }
        tallyRef(db, me).update(removals.entries.first().key, removals.entries.first().value,
            *removals.entries.drop(1).flatMap { listOf(it.key, it.value) }.toTypedArray()).awaitResult()
        log.info(TAG, "kudos cleared from ${gone.size} cards that left the feed")
        GroupResult.Ok(gone.size)
    }

    private fun tallyRef(db: FirebaseFirestore, uid: String) = db.collection(FEEDS).document(uid).collection(TALLY).document(KUDOS)

    private fun kudosRef(db: FirebaseFirestore, author: String, cardId: String, giver: String) =
        db.collection(FEEDS).document(author).collection(CARDS).document(cardId).collection(KUDOS).document(giver)

    /** The counts in a tally document; a count read wrongly is left out, never thrown. */
    private fun DocumentSnapshot.counts(): Map<String, Int> {
        if (!exists()) return emptyMap()
        return (get("cards") as? Map<*, *>).orEmpty().mapNotNull { (key, value) ->
            val id = key as? String ?: return@mapNotNull null
            val count = (value as? Number)?.toInt() ?: return@mapNotNull null
            id to count.coerceAtLeast(0)
        }.toMap()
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
        const val KUDOS = "kudos"
        const val TALLY = "tally"
        const val IN_LIMIT = 30
        const val BATCH_LIMIT = 400
    }
}
