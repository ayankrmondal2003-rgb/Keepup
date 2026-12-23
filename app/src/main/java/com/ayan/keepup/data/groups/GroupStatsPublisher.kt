package com.ayan.keepup.data.groups

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.GroupRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.SyncRecordRepository
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.StudyGroups
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the user's line in each of their groups current (Part C step 15a), while Stoic runs: their
 * name and this week's focus time as synced to the account. Writes when a sync records a change,
 * the Profile name changes, or a new week starts; skips groups that already have these numbers
 * from this run of the app. A failed write (offline) waits for the next change.
 */
@Singleton
class GroupStatsPublisher @Inject constructor(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val records: SyncRecordRepository,
    private val groups: GroupRepository,
    private val studyGroups: StudyGroups,
    private val time: TimeSource,
    private val log: AppLogger,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    /** "uid/groupId" → what was last written there. */
    private val published = mutableMapOf<String, MemberStats>()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        if (!groups.available) return
        scope.launch(io) {
            accounts.account
                .distinctUntilChanged { old, new -> old?.uid == new?.uid }
                .flatMapLatest { account ->
                    if (account == null) {
                        flowOf(null)
                    } else {
                        combine(
                            records.observe(account.uid)
                                .map { list -> list.filter { it.refused == null }.map { it.day to it.credited } }
                                .distinctUntilChanged(),
                            settings.settings.map { it.displayName }.distinctUntilChanged(),
                            mondays(),
                        ) { _, _, _ -> account }
                    }
                }
                .collectLatest { account ->
                    if (account == null) return@collectLatest
                    delay(SETTLE_MS) // one write for a burst of changes
                    publishAll(account)
                }
        }
    }

    private suspend fun publishAll(account: Account) {
        val me = studyGroups.myStats(account, ZoneId.systemDefault())
        val ids = when (val result = groups.myGroupIds(account.uid)) {
            is GroupResult.Ok -> result.value
            is GroupResult.Problem -> return
        }
        var written = 0
        for (id in ids) {
            val key = "${account.uid}/$id"
            if (published[key] == me) continue
            when (groups.publish(account.uid, id, me)) {
                is GroupResult.Ok -> {
                    published[key] = me
                    written++
                }
                is GroupResult.Problem -> return
            }
        }
        if (written > 0) log.info(TAG, "week total sent to $written of ${ids.size} groups")
    }

    /** This week's Monday, checked every minute: a new week resets the lines to the new week. */
    private fun mondays(): Flow<Int> = flow {
        while (true) {
            val today = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(ZoneId.systemDefault()).toLocalDate()
            emit(GroupWeeks.number(GroupWeeks.monday(today)))
            delay(60_000)
        }
    }.distinctUntilChanged()

    private companion object {
        const val TAG = "KeepupGroups"
        const val SETTLE_MS = 2_000L
    }
}
