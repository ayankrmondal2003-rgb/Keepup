package com.ayan.keepup.data.follows

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.data.account.awaitResult
import com.ayan.keepup.data.sync.FirestoreProvider
import com.ayan.keepup.domain.model.Follow
import com.ayan.keepup.domain.model.FollowCard
import com.ayan.keepup.domain.model.FollowNumbers
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.repository.FollowRepository
import com.ayan.keepup.domain.usecase.InviteCodes
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * Following in Cloud Firestore (Tier 2 S1); `firestore.rules` ("Following") has the layout and
 * what each write must do. A follow is one document per pair, `follows/{from}_{to}`, so the user's
 * follows are two queries (from = me, to = me), which Firestore's automatic single-field indexes
 * answer: no index to make in the console.
 */
@Singleton
class FirestoreFollowRepository @Inject constructor(
    private val provider: FirestoreProvider,
    private val log: AppLogger,
) : FollowRepository {

    override val available: Boolean = provider.available

    override suspend fun card(uid: String): GroupResult<FollowCard?> = call("card") { db ->
        GroupResult.Ok(db.collection(USERS).document(uid).get().awaitResult().toCard())
    }

    override suspend fun findByCode(code: String): GroupResult<FollowCard?> = call("find") { db ->
        val uid = db.collection(CODES).document(code).get().awaitResult().text("uid")
            ?: return@call GroupResult.Ok(null)
        GroupResult.Ok(db.collection(USERS).document(uid).get().awaitResult().toCard())
    }

    override suspend fun saveCard(uid: String, name: String, approvesFollowers: Boolean): GroupResult<FollowCard> = call("card save") { db ->
        val ref = db.collection(USERS).document(uid)
        // From the server: a card from the cache could be one deleted meanwhile (then the code is gone too).
        val existing = ref.get(Source.SERVER).awaitResult().toCard()
        if (existing != null) {
            ref.set(cardFields(name, approvesFollowers, existing.code)).awaitResult()
            return@call GroupResult.Ok(existing.copy(name = name, approvesFollowers = approvesFollowers))
        }
        // The first card, with a new code (almost never taken: the rules refuse writing over one).
        var code = InviteCodes.generate()
        var attempts = 1
        while (db.collection(CODES).document(code).get().awaitResult().exists()) {
            if (attempts++ >= CODE_ATTEMPTS) return@call GroupResult.Problem(GroupProblem.FAILED)
            code = InviteCodes.generate()
        }
        db.batch()
            .set(ref, cardFields(name, approvesFollowers, code))
            .set(db.collection(CODES).document(code), mapOf("uid" to uid))
            .commit()
            .awaitResult()
        log.info(TAG, "card made")
        GroupResult.Ok(FollowCard(uid, name, approvesFollowers, code))
    }

    private fun cardFields(name: String, approve: Boolean, code: String) = mapOf(
        "name" to name,
        "approve" to approve,
        "code" to code,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    override fun follows(uid: String): Flow<Live<List<Follow>>> {
        val db = provider.firestore ?: return flowOf(Live.Failed(GroupProblem.FAILED))
        val all = db.collection(FOLLOWS)
        return combine(liveFollows(all.whereEqualTo("from", uid)), liveFollows(all.whereEqualTo("to", uid))) { mine, toMe ->
            when {
                mine is Live.Failed -> mine
                toMe is Live.Failed -> toMe
                mine is Live.Ready && toMe is Live.Ready -> Live.Ready(mine.value + toMe.value)
                else -> Live.Loading
            }
        }
    }

    private fun liveFollows(query: Query): Flow<Live<List<Follow>>> = callbackFlow {
        trySend(Live.Loading)
        val registration = query.addSnapshotListener { snapshot, error ->
            when {
                error != null -> {
                    log.warn(TAG, "follows read failed: ${error.code}")
                    trySend(Live.Failed(problemOf(error)))
                }
                snapshot != null -> trySend(Live.Ready(snapshot.documents.mapNotNull { it.toFollow() }))
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun follow(from: String, to: String): GroupResult<FollowStatus> = call("follow") { db ->
        val ref = db.collection(FOLLOWS).document(Follow.id(from, to))
        // Already following or asked: a second write would be an update, which the rules refuse.
        ref.get(Source.SERVER).awaitResult().toFollow()?.let { return@call GroupResult.Ok(it.status) }
        val card = db.collection(USERS).document(to).get(Source.SERVER).awaitResult().toCard()
            ?: return@call GroupResult.Problem(GroupProblem.NO_SUCH_CODE)
        val status = if (card.approvesFollowers) FollowStatus.REQUESTED else FollowStatus.FOLLOWING
        ref.set(mapOf("from" to from, "to" to to, "state" to status.key, "at" to FieldValue.serverTimestamp())).awaitResult()
        log.info(TAG, "follow: ${status.key}")
        GroupResult.Ok(status)
    }

    override suspend fun accept(from: String, to: String): GroupResult<Unit> = call("accept") { db ->
        db.collection(FOLLOWS).document(Follow.id(from, to))
            .update(mapOf("state" to FollowStatus.FOLLOWING.key, "at" to FieldValue.serverTimestamp()))
            .awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun remove(from: String, to: String): GroupResult<Unit> = call("remove") { db ->
        db.collection(FOLLOWS).document(Follow.id(from, to)).delete().awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun publishNumbers(uid: String, numbers: FollowNumbers): GroupResult<Unit> = call("numbers") { db ->
        db.collection(NUMBERS).document(uid).set(
            mapOf(
                "weekStart" to numbers.weekStart.toLong(),
                "weekSeconds" to numbers.weekSeconds,
                "streakDays" to numbers.streakDays.toLong(),
                "streakDay" to numbers.streakDay.toLong(),
                "totalSeconds" to numbers.totalSeconds,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun numbers(uid: String): GroupResult<FollowNumbers?> = call("numbers read") { db ->
        val snapshot = db.collection(NUMBERS).document(uid).get().awaitResult()
        if (!snapshot.exists()) return@call GroupResult.Ok(null)
        GroupResult.Ok(
            FollowNumbers(
                weekStart = (snapshot.long("weekStart") ?: 0L).toInt(),
                weekSeconds = snapshot.long("weekSeconds") ?: 0L,
                streakDays = (snapshot.long("streakDays") ?: 0L).toInt(),
                streakDay = (snapshot.long("streakDay") ?: 0L).toInt(),
                totalSeconds = snapshot.long("totalSeconds") ?: 0L,
            ),
        )
    }

    override suspend fun deleteAll(uid: String): GroupResult<Unit> = call("delete all") { db ->
        val follows = db.collection(FOLLOWS)
        val mine = follows.whereEqualTo("from", uid).get(Source.SERVER).awaitResult().documents +
            follows.whereEqualTo("to", uid).get(Source.SERVER).awaitResult().documents
        mine.distinctBy { it.id }.chunked(BATCH_LIMIT).forEach { chunk ->
            db.batch().apply { chunk.forEach { delete(it.reference) } }.commit().awaitResult()
        }
        val card = db.collection(USERS).document(uid).get(Source.SERVER).awaitResult().toCard()
        db.batch().apply {
            delete(db.collection(NUMBERS).document(uid))
            card?.let { delete(db.collection(CODES).document(it.code)) }
            delete(db.collection(USERS).document(uid))
        }.commit().awaitResult()
        log.info(TAG, "following deleted: ${mine.size} follows, card ${if (card != null) "and code" else "none"}")
        GroupResult.Ok(Unit)
    }

    private suspend fun <T> call(what: String, block: suspend (FirebaseFirestore) -> GroupResult<T>): GroupResult<T> {
        val db = provider.firestore ?: return GroupResult.Problem(GroupProblem.FAILED)
        return try {
            block(db)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val problem = problemOf(e)
            log.warn(TAG, "$what failed: ${e.code}", if (problem == GroupProblem.OFFLINE) null else e)
            GroupResult.Problem(problem)
        } catch (e: Exception) {
            log.warn(TAG, "$what failed: ${e.javaClass.simpleName}", e)
            GroupResult.Problem(GroupProblem.FAILED)
        }
    }

    private fun problemOf(e: FirebaseFirestoreException) = when {
        FirestoreProvider.isOffline(e) -> GroupProblem.OFFLINE
        e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> GroupProblem.NOT_ALLOWED
        // Accepting a request that was taken back a moment ago.
        e.code == FirebaseFirestoreException.Code.NOT_FOUND -> GroupProblem.NO_SUCH_CODE
        else -> GroupProblem.FAILED
    }

    // Field reads that never throw on a wrong type (as in FirestoreGroupRepository).
    private fun DocumentSnapshot.long(field: String): Long? = (get(field) as? Number)?.toLong()

    private fun DocumentSnapshot.text(field: String): String? = get(field) as? String

    private fun DocumentSnapshot.toCard(): FollowCard? {
        if (!exists()) return null
        return FollowCard(
            uid = id,
            name = text("name") ?: return null,
            approvesFollowers = get("approve") != false,
            code = text("code") ?: return null,
        )
    }

    private fun DocumentSnapshot.toFollow(): Follow? {
        if (!exists()) return null
        return Follow(
            from = text("from") ?: return null,
            to = text("to") ?: return null,
            status = FollowStatus.entries.firstOrNull { it.key == text("state") } ?: return null,
            atMillis = (get("at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) as? Timestamp)?.toDate()?.time,
        )
    }

    private companion object {
        const val TAG = "KeepupFollows"
        const val USERS = "users"
        const val CODES = "followCodes"
        const val FOLLOWS = "follows"
        const val NUMBERS = "followStats"
        const val CODE_ATTEMPTS = 5
        const val BATCH_LIMIT = 400
    }
}
