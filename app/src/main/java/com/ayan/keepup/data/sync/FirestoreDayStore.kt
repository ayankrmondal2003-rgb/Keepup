package com.ayan.keepup.data.sync

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.data.account.awaitResult
import com.ayan.keepup.domain.model.DayDocument
import com.ayan.keepup.domain.model.StoreOutcome
import com.ayan.keepup.domain.model.SyncProblem
import com.ayan.keepup.domain.model.SyncedEntry
import com.ayan.keepup.domain.repository.DayStore
import com.ayan.keepup.domain.usecase.DayChange
import com.ayan.keepup.domain.usecase.DayRules
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.Transaction
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * The account's day documents in Cloud Firestore: `stats/{uid}/days/{yyyymmdd}` (Part C step 14).
 *
 * Every change is a transaction: read the day, decide with [DayRules] (the same checks as the
 * security rules), write the whole day back. Firestore runs it again if the day changed in
 * between, and a retry after a write that did arrive finds the session already there. Transactions
 * need a connection; offline the call fails and the runner tries again later.
 */
@Singleton
class FirestoreDayStore @Inject constructor(
    private val provider: FirestoreProvider,
    private val log: AppLogger,
) : DayStore {

    override val available: Boolean = provider.available

    override suspend fun add(uid: String, entry: SyncedEntry, nowMillis: Long) =
        change(uid, entry.day) { DayRules.add(it, entry, nowMillis) }

    override suspend fun recategorize(uid: String, entry: SyncedEntry) =
        change(uid, entry.day) { DayRules.recategorize(it, entry.key, entry.category) }

    override suspend fun remove(uid: String, day: Int, key: String) =
        change(uid, day) { DayRules.remove(it, key) }

    override suspend fun deleteAll(uid: String): SyncProblem? {
        val db = provider.firestore ?: return SyncProblem.NO_DATABASE
        return try {
            // From the server, so no day is missed; deleted in batches (at most 500 writes each).
            val days = db.collection("stats").document(uid).collection("days").get(Source.SERVER).awaitResult().documents
            days.chunked(BATCH_LIMIT).forEach { chunk ->
                db.batch().apply { chunk.forEach { delete(it.reference) } }.commit().awaitResult()
            }
            log.info(TAG, "deleted ${days.size} day documents")
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val problem = problemOf(e)
            log.warn(TAG, "deleting the days failed: ${e.code}", if (problem == SyncProblem.OFFLINE) null else e)
            problem
        } catch (e: Exception) {
            log.warn(TAG, "deleting the days failed: ${e.javaClass.simpleName}", e)
            SyncProblem.FAILED
        }
    }

    private suspend fun change(uid: String, day: Int, decide: (DayDocument) -> DayChange): StoreOutcome {
        val db = provider.firestore ?: return StoreOutcome.Unavailable(SyncProblem.NO_DATABASE)
        val ref = db.collection("stats").document(uid).collection("days").document(day.toString())
        return try {
            // The function runs on Firestore's background thread (tx.get waits there), maybe more
            // than once: it only reads and decides.
            db.runTransaction(
                Transaction.Function { tx ->
                    val snapshot = tx.get(ref)
                    val current = snapshot.data?.let(DayDocumentMapper::read) ?: DayDocument()
                    when (val decision = decide(current)) {
                        is DayChange.Write -> {
                            tx.set(ref, DayDocumentMapper.write(decision.document))
                            StoreOutcome.Applied
                        }
                        DayChange.NothingToDo -> StoreOutcome.Applied
                        DayChange.Missing -> StoreOutcome.Missing
                        is DayChange.Refused -> StoreOutcome.Refused(decision.why)
                    }
                },
            ).awaitResult()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val problem = problemOf(e)
            log.warn(TAG, "day write failed: ${e.code}", if (problem == SyncProblem.OFFLINE) null else e)
            StoreOutcome.Unavailable(problem)
        } catch (e: Exception) {
            log.warn(TAG, "day write failed: ${e.javaClass.simpleName}", e)
            StoreOutcome.Unavailable(SyncProblem.FAILED)
        }
    }

    private fun problemOf(e: FirebaseFirestoreException) = when (e.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> SyncProblem.OFFLINE
        FirebaseFirestoreException.Code.PERMISSION_DENIED, FirebaseFirestoreException.Code.UNAUTHENTICATED -> SyncProblem.NOT_ALLOWED
        FirebaseFirestoreException.Code.NOT_FOUND, FirebaseFirestoreException.Code.FAILED_PRECONDITION -> SyncProblem.NO_DATABASE
        else -> SyncProblem.FAILED
    }

    private companion object {
        const val TAG = "KeepupSync"
        const val BATCH_LIMIT = 400
    }
}
