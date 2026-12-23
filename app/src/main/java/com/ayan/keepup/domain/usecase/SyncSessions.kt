package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.StoreOutcome
import com.ayan.keepup.domain.model.SyncPhase
import com.ayan.keepup.domain.model.SyncProblem
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.SyncStatus
import com.ayan.keepup.domain.model.SyncedEntry
import com.ayan.keepup.domain.repository.DayStore
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SyncRecordRepository
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How one sync run ended: [problem] null = everything sent; [again] = run once more at once. */
data class SyncRun(val problem: SyncProblem?, val again: Boolean = false)

/**
 * Brings a signed-in account's day documents in line with the sessions on this phone (Part C
 * step 14): uploads kept sessions (all past ones on the first sign-in), sends category changes,
 * takes discarded sessions out. Sends one change at a time, oldest first, and stops at the first
 * problem (offline…) so the order holds; `SessionSyncRunner` decides when to run and retry.
 */
@Singleton
class SyncSessions @Inject constructor(
    private val sessions: SessionRepository,
    private val records: SyncRecordRepository,
    private val store: DayStore,
    private val time: TimeSource,
    private val log: AppLogger,
) {
    private val mutex = Mutex()
    private val _status = MutableStateFlow(SyncStatus(if (store.available) SyncPhase.SIGNED_OUT else SyncPhase.NOT_AVAILABLE))
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    val available: Boolean get() = store.available

    fun signedOut() {
        if (store.available) _status.value = SyncStatus(SyncPhase.SIGNED_OUT)
    }

    suspend fun run(uid: String, zone: ZoneId): SyncRun = mutex.withLock {
        try {
            sync(uid, zone)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.warn(TAG, "sync failed: ${e.javaClass.simpleName}", e)
            _status.value = _status.value.copy(phase = SyncPhase.WAITING, problem = SyncProblem.FAILED)
            SyncRun(SyncProblem.FAILED)
        }
    }

    private suspend fun sync(uid: String, zone: ZoneId): SyncRun {
        val before = records.records(uid)
        val ops = SyncPlanner.plan(sessions.getSessionsWithStatus(SyncPlanner.SYNCED_STATUSES), before, zone)
        var pending = ops.count { it !is SyncOp.Forget }
        if (pending > 0) _status.value = counted(before, SyncPhase.SYNCING, pending)
        var sent = 0
        var again = false
        for (op in ops) {
            val outcome = when (op) {
                is SyncOp.Forget -> {
                    records.remove(uid, op.key)
                    continue
                }
                is SyncOp.Add -> store.add(uid, op.entry, time.currentTimeMillis())
                is SyncOp.Recategorize -> store.recategorize(uid, op.entry)
                is SyncOp.Remove -> store.remove(uid, op.record.day, op.record.key)
            }
            when (outcome) {
                StoreOutcome.Applied -> when (op) {
                    is SyncOp.Add -> records.put(uid, op.entry.toRecord())
                    is SyncOp.Recategorize -> records.put(uid, op.entry.toRecord())
                    else -> records.remove(uid, op.key)
                }
                // Gone from the server: forget it here, the next run uploads it again.
                StoreOutcome.Missing -> {
                    records.remove(uid, op.key)
                    again = true
                }
                is StoreOutcome.Refused -> {
                    log.info(TAG, "a session can't be synced: ${outcome.why}")
                    if (op is SyncOp.Add) records.put(uid, op.entry.toRecord().copy(refused = outcome.why)) else records.remove(uid, op.key)
                }
                is StoreOutcome.Unavailable -> {
                    log.info(TAG, "sync stopped: ${outcome.problem}, $pending to go")
                    _status.value = counted(records.records(uid), SyncPhase.WAITING, pending, outcome.problem)
                    return SyncRun(outcome.problem)
                }
            }
            sent++
            pending--
        }
        val after = records.records(uid)
        _status.value = counted(after, SyncPhase.UP_TO_DATE, 0)
        if (sent > 0) log.info(TAG, "synced $sent changes; ${after.count { it.refused == null }} sessions on the account")
        return SyncRun(problem = null, again = again)
    }

    private fun counted(records: List<SyncRecord>, phase: SyncPhase, pending: Int, problem: SyncProblem? = null) = SyncStatus(
        phase = phase,
        pending = pending,
        synced = records.count { it.refused == null },
        refused = records.count { it.refused != null },
        problem = problem,
    )

    private fun SyncedEntry.toRecord() = SyncRecord(key = key, day = day, category = category, credited = credited)

    private companion object {
        const val TAG = "KeepupSync"
    }
}
