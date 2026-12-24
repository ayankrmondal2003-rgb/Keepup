package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.StoreOutcome
import com.ayan.keepup.domain.model.SyncProblem
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.SyncedEntry
import kotlinx.coroutines.flow.Flow

/** This phone's notes of what each account's day documents hold (Room table `synced_sessions`). */
interface SyncRecordRepository {
    suspend fun records(uid: String): List<SyncRecord>

    /** The same, live: changes whenever a sync run records something. */
    fun observe(uid: String): Flow<List<SyncRecord>>
    suspend fun put(uid: String, record: SyncRecord)
    suspend fun remove(uid: String, key: String)

    /** Forgets everything synced to [uid] (its account was deleted, step 18). */
    suspend fun removeAll(uid: String)
}

/**
 * The account's day documents in Cloud Firestore (Part C step 14). Each call reads the day and
 * writes it back in one transaction, checked with [com.ayan.keepup.domain.usecase.DayRules].
 */
interface DayStore {
    /** False when this build has no Firebase project. */
    val available: Boolean

    suspend fun add(uid: String, entry: SyncedEntry, nowMillis: Long): StoreOutcome
    suspend fun recategorize(uid: String, entry: SyncedEntry): StoreOutcome
    suspend fun remove(uid: String, day: Int, key: String): StoreOutcome

    /** Deletes every day document of [uid] ("Delete account", step 18). Null when it worked. */
    suspend fun deleteAll(uid: String): SyncProblem?
}
