package com.ayan.keepup.data.feed

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.AppVisibility
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.FeedLocalRepository
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.FeedRules
import com.ayan.keepup.domain.usecase.GroupNames
import com.ayan.keepup.domain.usecase.ShareSessions
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the user's feed (Tier 2 S2) in line with this phone while Stoic is on screen: after a
 * change (sharing on or off, a session saved, edited, switched in the studio or discarded, the
 * name) and when a shared session's part of the day ends (it goes up then), or a card passes 30
 * days (at midnight). A failed write is tried again later (30 s, doubling to 15 min). Also clears
 * the friends' cards kept for anyone but the signed-in account.
 */
@Singleton
class FeedPublisher @Inject constructor(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val sharing: ShareSessions,
    private val local: FeedLocalRepository,
    private val sessions: SessionRepository,
    private val visibility: AppVisibility,
    private val time: TimeSource,
    private val log: AppLogger,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    private data class Input(val account: Account, val since: Long, val name: String, val history: List<ProductivitySession>, val choices: Map<Long, Boolean>)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        if (!sharing.available) return
        // Signed out or another account: friends' cards kept for anyone else go.
        scope.launch(io) {
            accounts.account.map { it?.uid }.distinctUntilChanged().collect { local.clearFriendsExcept(it) }
        }
        scope.launch(io) {
            combine(
                visibility.visible,
                accounts.account,
                settings.settings.map { it.shareSessionsSince to it.displayName }.distinctUntilChanged(),
                sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, setOf(SessionStatus.SAVED, SessionStatus.INTERRUPTED)),
                local.observeChoices(),
            ) { shown, account, (since, displayName), history, choices ->
                if (!shown || account == null) null else Input(account, since, GroupNames.shown(displayName, account), history, choices)
            }.collectLatest { input -> if (input != null) keepCurrent(input) }
        }
    }

    /** Publishes, then waits for the next moment something becomes due; retries after a problem. */
    private suspend fun keepCurrent(input: Input) {
        var retry = RETRY_MS
        delay(SETTLE_MS)
        while (true) {
            val zone = ZoneId.systemDefault()
            val now = time.currentTimeMillis()
            val result = sharing.publish(
                uid = input.account.uid,
                name = input.name,
                since = input.since,
                history = input.history,
                choices = input.choices,
                nowMillis = now,
                zone = zone,
                events = { id -> sessions.getEvents(id) },
            )
            if (result is GroupResult.Problem) {
                log.info(TAG, "feed not current (${result.problem}); again in ${retry / 1000} s")
                delay(retry)
                retry = (retry * 2).coerceAtMost(MAX_RETRY_MS)
                continue
            }
            retry = RETRY_MS
            if (input.since <= 0L) return
            val midnight = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val next = minOf(FeedRules.nextRelease(input.history, input.choices, input.since, now, zone) ?: Long.MAX_VALUE, midnight)
            // A little after the boundary, so the session is surely past it.
            delay((next - now).coerceAtLeast(0L) + AFTER_BOUNDARY_MS)
        }
    }

    private companion object {
        const val TAG = "KeepupFeed"
        const val SETTLE_MS = 2_000L
        const val AFTER_BOUNDARY_MS = 5_000L
        const val RETRY_MS = 30_000L
        const val MAX_RETRY_MS = 15 * 60_000L
    }
}
