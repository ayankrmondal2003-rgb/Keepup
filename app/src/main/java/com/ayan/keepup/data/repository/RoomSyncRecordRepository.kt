package com.ayan.keepup.data.repository

import com.ayan.keepup.data.db.SyncDao
import com.ayan.keepup.data.db.SyncedSessionEntity
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.SyncRefusal
import com.ayan.keepup.domain.repository.SyncRecordRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [SyncRecordRepository] on the `synced_sessions` table (Room v5). */
class RoomSyncRecordRepository @Inject constructor(private val dao: SyncDao) : SyncRecordRepository {

    override suspend fun records(uid: String): List<SyncRecord> = dao.forAccount(uid).map(::toRecord)

    override fun observe(uid: String): Flow<List<SyncRecord>> = dao.observeAccount(uid).map { rows -> rows.map(::toRecord) }

    private fun toRecord(row: SyncedSessionEntity) = SyncRecord(
        key = row.sessionKey,
        day = row.day,
        category = row.category,
        credited = row.creditedSeconds,
        // A name from a newer version of the app that this one doesn't know: still refused.
        refused = row.refused?.let { name -> SyncRefusal.entries.firstOrNull { it.name == name } ?: SyncRefusal.NOT_VALID },
    )

    override suspend fun put(uid: String, record: SyncRecord) = dao.upsert(
        SyncedSessionEntity(
            uid = uid,
            sessionKey = record.key,
            day = record.day,
            category = record.category,
            creditedSeconds = record.credited,
            refused = record.refused?.name,
        ),
    )

    override suspend fun remove(uid: String, key: String) = dao.delete(uid, key)

    override suspend fun removeAll(uid: String) = dao.deleteAccount(uid)
}
