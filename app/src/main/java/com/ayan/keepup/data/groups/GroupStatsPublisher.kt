package com.ayan.keepup.data.groups

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import com.ayan.keepup.domain.repository.GroupRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.SyncRecordRepository
import com.ayan.keepup.domain.recording.RecordingPhase
import com.ayan.keepup.domain.recording.RecordingState
import com.ayan.keepup.domain.recording.SessionManager
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.GroupPresence
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.MarkReachedGoals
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
 * name, this week's and today's focus time as synced to the account, and "focusing now" (step 15b).
 * Writes when a sync records a change, the Profile name, the "show focusing" or the private profile
 * setting (step 18: then only the name and week, never "focusing now") changes, a
 * new day starts, or recording starts or stops; while recording, again every 5 minutes (the
 * heartbeat other phones check). Skips groups that already have these numbers from this run of the
 * app, and (step 16) the whole run when an earlier run already wrote them to every group: the
 * background check starts Stoic's process every 15 minutes, which shouldn't cost reads or writes.
 * After a new week total it marks goals the groups have now reached (step 16). A failed write
 * (offline) waits for the next change or heartbeat.
 */
@Singleton
class GroupStatsPublisher @Inject constructor(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val records: SyncRecordRepository,
    private val groups: GroupRepository,
    private val studyGroups: StudyGroups,
    private val sessionManager: SessionManager,
    private val sessions: SessionRepository,
    private val time: TimeSource,
    private val log: AppLogger,
    private val memory: GroupMemoryRepository,
    private val markReachedGoals: MarkReachedGoals,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    /** "uid/groupId" → what was last written there, with the heartbeat it belonged to. */
    private val published = mutableMapOf<String, Pair<MemberStats, Int>>()

    /** Session id → when it started (epoch ms), looked up once. */
    private val sessionStarts = mutableMapOf<Long, Long>()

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
                            settings.settings.map { Triple(it.displayName, it.showFocusing, it.privateProfile) }.distinctUntilChanged(),
                            days(),
                            heartbeats(),
                        ) { _, shown, _, beat ->
                            // "Focusing now" only with the switch on and an open profile.
                            Triggered(account, if (shown.second && !shown.third) beat else null)
                        }
                    }
                }
                .collectLatest { trigger ->
                    if (trigger == null) return@collectLatest
                    delay(SETTLE_MS) // one write for a burst of changes (and no flicker between segments)
                    publishAll(trigger.account, trigger.beat)
                }
        }
    }

    private suspend fun publishAll(account: Account, beat: Beat?) {
        val since = beat?.let { sessionStart(it.sessionId) }
        val zone = ZoneId.systemDefault()
        val me = studyGroups.myStats(account, zone, focusingSince = since)
        // Written to every group by an earlier run of the app (or this one) already: nothing to do.
        val saved = lineStamp(account.uid, me)
        if (beat == null && memory.lastPublished() == saved) return
        val ids = when (val result = groups.myGroupIds(account.uid)) {
            is GroupResult.Ok -> result.value
            is GroupResult.Problem -> return
        }
        val stamp = me to (beat?.count ?: -1)
        var written = 0
        for (id in ids) {
            val key = "${account.uid}/$id"
            if (published[key] == stamp) continue
            when (groups.publish(account.uid, id, me)) {
                is GroupResult.Ok -> {
                    published[key] = stamp
                    written++
                }
                is GroupResult.Problem -> return
            }
        }
        // Every group has it now. While focusing a heartbeat follows anyway, so nothing is saved.
        memory.setLastPublished(if (beat == null) saved else null)
        if (written > 0) {
            val what = when {
                beat == null -> "not focusing"
                beat.count == 0 -> "focusing"
                else -> "heartbeat ${beat.count}"
            }
            log.info(TAG, "week total sent to $written of ${ids.size} groups ($what)")
            if (beat == null) {
                markReachedGoals(account.uid, ids, Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate())
            }
        }
    }

    /** The account and every number of the line (a heartbeat-free line). */
    private fun lineStamp(uid: String, me: MemberStats) =
        "$uid|${me.name}|${me.weekStart}|${me.weekSeconds}|${me.todayDate}|${me.todaySeconds}|${me.focusingSince}|${me.isPrivate}"

    private suspend fun sessionStart(id: Long): Long =
        sessionStarts.getOrPut(id) { sessions.getSession(id)?.startTimeMillis ?: time.currentTimeMillis() }

    /** Today's date, checked every minute: a new day (and week) resets the totals. */
    private fun days(): Flow<Int> = flow {
        while (true) {
            val today = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(ZoneId.systemDefault()).toLocalDate()
            emit(GroupWeeks.number(today))
            delay(60_000)
        }
    }.distinctUntilChanged()

    /**
     * While the camera records (a new segment starting counts too), the session's id with a count
     * that rises every [GroupPresence.BEAT_MS]; null otherwise (paused, on a break, no session).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun heartbeats(): Flow<Beat?> = sessionManager.state
        .map { state ->
            (state as? RecordingState.Active)
                ?.takeIf { it.phase == RecordingPhase.RECORDING || it.phase == RecordingPhase.STARTING }
                ?.sessionId
        }
        .distinctUntilChanged()
        .flatMapLatest { id ->
            if (id == null) {
                flowOf(null)
            } else {
                flow {
                    var count = 0
                    while (true) {
                        emit(Beat(id, count++))
                        delay(GroupPresence.BEAT_MS)
                    }
                }
            }
        }

    private data class Beat(val sessionId: Long, val count: Int)

    private data class Triggered(val account: Account, val beat: Beat?)

    private companion object {
        const val TAG = "KeepupGroups"
        const val SETTLE_MS = 2_000L
    }
}
