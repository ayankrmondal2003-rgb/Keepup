package com.ayan.keepup.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.domain.model.SyncProblem
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.SyncPlanner
import com.ayan.keepup.domain.usecase.SyncRun
import com.ayan.keepup.domain.usecase.SyncSessions
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Decides when to sync (Part C step 14), while Stoic runs (no background job, like the
 * time-lapses): at launch and sign-in, whenever a kept session is added, discarded or gets another
 * category, and when the phone gets a connection. After a problem it tries again after 30 s,
 * 1 min, 2 min… up to every 15 min; a connection coming back tries at once.
 */
@Singleton
class SessionSyncRunner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val accounts: AccountRepository,
    private val sessions: SessionRepository,
    private val sync: SyncSessions,
    private val log: AppLogger,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    /** Bumped when a network becomes available: restarts the wait. */
    private val connections = MutableStateFlow(0)

    fun start(scope: CoroutineScope) {
        if (!sync.available) return
        watchConnection()
        scope.launch(io) {
            combine(
                accounts.account.map { it?.uid }.distinctUntilChanged(),
                // Only what syncs: a time-lapse being made changes the sessions often, not this.
                sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, SyncPlanner.SYNCED_STATUSES)
                    .map { list -> list.map { Triple(it.startTimeMillis, it.subject, it.creditedSeconds) } }
                    .distinctUntilChanged(),
                connections,
            ) { uid, _, _ -> uid }
                // A newer change cancels a waiting retry and starts over.
                .collectLatest { uid -> if (uid == null) sync.signedOut() else syncUntilDone(uid) }
        }
    }

    private suspend fun syncUntilDone(uid: String) {
        delay(SETTLE_MS) // one run for a burst of changes (a session saved, then its category picked)
        var wait = FIRST_RETRY_MS
        while (true) {
            val run = try {
                sync.run(uid, ZoneId.systemDefault())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.warn(TAG, "sync run failed", e)
                SyncRun(SyncProblem.FAILED)
            }
            if (run.problem == null) {
                if (run.again) continue else return
            }
            delay(wait)
            wait = (wait * 2).coerceAtMost(MAX_RETRY_MS)
        }
    }

    private fun watchConnection() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return
        try {
            connectivity.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) = connections.update { it + 1 }
                },
            )
        } catch (e: Exception) {
            log.warn(TAG, "can't watch the connection", e) // the retries still run
        }
    }

    private companion object {
        const val TAG = "KeepupSync"
        const val SETTLE_MS = 1_500L
        const val FIRST_RETRY_MS = 30_000L
        const val MAX_RETRY_MS = 15 * 60_000L
    }
}
