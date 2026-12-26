package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.DayPart
import com.ayan.keepup.domain.model.FeedCard
import com.ayan.keepup.domain.model.FeedHeader
import com.ayan.keepup.domain.model.FeedStatus
import com.ayan.keepup.domain.model.FeedUpload
import com.ayan.keepup.domain.model.FriendCard
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.People
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.FeedLocalRepository
import com.ayan.keepup.domain.repository.FeedRepository
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The feed's rules (Tier 2 S2, the owner, 26 Dec 2026): which sessions are shared and when they go
 * up. A card holds no clock time, but Firestore keeps each document's write time, so a session goes
 * up only once the part of the day it **ended** in is over (an Evening session that ends at 8:40 pm
 * goes up after 9 pm). The follower numbers (S1) are held back the same way ([released]).
 */
object FeedRules {
    /** Cards stay this many days, today included. */
    const val DAYS_KEPT = 30L

    /** Shorter sessions are never shared (sub-minute tests). */
    const val MIN_SECONDS = 60L

    /** Friends' feeds are read at most this often (the owner). */
    const val REFRESH_MS = 5 * 60_000L

    /** When a session that ended at [endMillis] may be seen: the end of that part of the day. */
    fun releaseAt(endMillis: Long, zone: ZoneId): Long {
        val end = Instant.ofEpochMilli(endMillis).atZone(zone)
        val next = DayPart.entries.getOrNull(DayPart.ofHour(end.hour).ordinal + 1)
        val boundary = if (next != null) end.toLocalDate().atTime(next.startHour, 0) else end.toLocalDate().plusDays(1).atStartOfDay()
        // A boundary inside a daylight-saving gap moves forward with it.
        return boundary.atZone(zone).toInstant().toEpochMilli()
    }

    /** Whether others may already know about [session]: it has ended and its part of the day is over. */
    fun released(session: ProductivitySession, nowMillis: Long, zone: ZoneId): Boolean {
        val end = session.endTimeMillis ?: return false
        return releaseAt(end, zone) <= nowMillis
    }

    /** The first day a card may be from. */
    fun firstDay(today: LocalDate): LocalDate = today.minusDays(DAYS_KEPT - 1)

    /**
     * The studio's switch: the user's own choice, else on for sessions that ended after sharing
     * was turned on ([since] = 0: sharing off). Older sessions are never shared by themselves.
     */
    fun sharedByChoice(session: ProductivitySession, choice: Boolean?, since: Long): Boolean =
        choice ?: (since > 0L && (session.endTimeMillis ?: 0L) >= since)

    /** A session the studio offers the switch for: saved (or recovered), a minute or more, in the last 30 days. */
    fun shareable(session: ProductivitySession, today: LocalDate, zone: ZoneId): Boolean =
        (session.status == SessionStatus.SAVED || session.status == SessionStatus.INTERRUPTED) &&
            session.endTimeMillis != null &&
            session.creditedSeconds >= MIN_SECONDS &&
            !startDay(session, zone).isBefore(firstDay(today))

    /** Whether [session]'s card belongs on the feed right now. */
    fun onFeed(session: ProductivitySession, choice: Boolean?, since: Long, nowMillis: Long, zone: ZoneId): Boolean =
        since > 0L &&
            shareable(session, today(nowMillis, zone), zone) &&
            sharedByChoice(session, choice, since) &&
            released(session, nowMillis, zone)

    /** The next moment a shared session's part of the day ends (to upload it then); null = none waiting. */
    fun nextRelease(sessions: List<ProductivitySession>, choices: Map<Long, Boolean>, since: Long, nowMillis: Long, zone: ZoneId): Long? {
        if (since <= 0L) return null
        val today = today(nowMillis, zone)
        return sessions.asSequence()
            .filter { shareable(it, today, zone) && sharedByChoice(it, choices[it.id], since) }
            .map { releaseAt(it.endTimeMillis!!, zone) }
            .filter { it > nowMillis }
            .minOrNull()
    }

    /** A session's card (without its revision): what followers see. */
    fun card(session: ProductivitySession, events: List<SessionEvent>, zone: ZoneId, id: String): FeedCard {
        val start = Instant.ofEpochMilli(session.startTimeMillis).atZone(zone)
        val stats = SessionStatsCalculator.from(events)
        val spans = FocusLine.spans(session, events).filter { it.durationMillis > 0 }
        val blocks = FocusLine.blocks(spans, FeedCard.BLOCK_COUNT).takeIf { it.size == FeedCard.BLOCK_COUNT }
            ?: List(FeedCard.BLOCK_COUNT) { 1f }
        return FeedCard(
            id = id,
            rev = 0L,
            day = GroupWeeks.number(start.toLocalDate()),
            part = DayPart.ofHour(start.hour),
            title = SessionTitler.title(session, zone).take(FeedCard.MAX_TEXT),
            category = session.subject.trim().ifEmpty { "Other" }.take(FeedCard.MAX_TEXT),
            focusSeconds = session.creditedSeconds.coerceIn(MIN_SECONDS, 86_400L),
            pauses = stats.pauses.coerceIn(0, 999),
            breakMinutes = stats.breakMinutes.coerceIn(0, 1_440),
            blocks = blocks,
        )
    }

    /** yyyymmdd → the date. */
    fun dateOf(day: Int): LocalDate = LocalDate.of(day / 10_000, day / 100 % 100, day % 100)

    /** Newest first: by day, then part of the day, then the order they went up. */
    val newestFirst: Comparator<FriendCard> =
        compareByDescending<FriendCard> { it.card.day }.thenByDescending { it.card.part.ordinal }.thenByDescending { it.card.rev }

    private fun today(nowMillis: Long, zone: ZoneId) = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

    private fun startDay(session: ProductivitySession, zone: ZoneId) = Instant.ofEpochMilli(session.startTimeMillis).atZone(zone).toLocalDate()
}

/**
 * The user's own feed (S2): brings `feeds/{uid}` in line with the sessions on this phone. A change
 * (a new released session, an edit, the studio's switch, a discard, a session past 30 days) costs
 * one read and two or more writes; nothing changed costs nothing, apart from one check per run of
 * the app that also clears cards this phone doesn't know (an earlier install).
 */
@Singleton
class ShareSessions @Inject constructor(
    private val remote: FeedRepository,
    private val local: FeedLocalRepository,
    private val log: AppLogger,
) {
    private val mutex = Mutex()

    /** Accounts whose feed this run has checked against the server (once per run). */
    private val checked = mutableSetOf<String>()
    private val stopped = mutableSetOf<String>()
    private val names = mutableMapOf<String, String>()

    /** Accounts being deleted: nothing is published to them (Delete account reopens them after a problem). */
    private val closed = mutableSetOf<String>()

    /**
     * Accounts whose kudos may still sit on cards that left the feed (S3): checked once a run (a phone
     * on 0.7.0 may have hidden cards) and after every removal, until a clean-up works.
     */
    private val kudosToClear = mutableSetOf<String>()
    private val kudosChecked = mutableSetOf<String>()

    val available: Boolean get() = remote.available

    /**
     * [history]: the user's sessions; [events] reads a session's events. Returns how many cards
     * were written or deleted.
     */
    suspend fun publish(
        uid: String,
        name: String,
        since: Long,
        history: List<ProductivitySession>,
        choices: Map<Long, Boolean>,
        nowMillis: Long,
        zone: ZoneId,
        events: suspend (Long) -> List<SessionEvent>,
    ): GroupResult<Int> = mutex.withLock {
        if (uid in closed) return@withLock GroupResult.Ok(0)
        if (since <= 0L) return@withLock stopLocked(uid).let { if (it is GroupResult.Problem) it else GroupResult.Ok(0) }
        val uploads = local.uploads(uid).associateBy { it.sessionId }
        val wanted = history.filter { FeedRules.onFeed(it, choices[it.id], since, nowMillis, zone) }
        val cards = wanted.map { session ->
            session.id to FeedRules.card(session, events(session.id), zone, uploads[session.id]?.cardId ?: newCardId())
        }
        val upserts = cards.filter { (id, card) -> uploads[id]?.contentKey != card.contentKey }
        val removed = uploads.keys - wanted.map { it.id }.toSet()
        val keep = cards.map { it.second.id }.toSet()
        if (upserts.isEmpty() && removed.isEmpty() && uid in checked && names[uid] == name) {
            clearKudosLocked(uid, keep)
            return@withLock GroupResult.Ok(0)
        }
        when (val result = remote.publish(uid, name, cards.map { it.second }, upserts.map { it.second.id }.toSet())) {
            is GroupResult.Ok -> {
                local.saveUploads(uid, cards.map { (id, card) -> FeedUpload(id, card.id, card.contentKey) }, removed)
                checked += uid
                stopped -= uid
                names[uid] = name
                if (upserts.isNotEmpty() || removed.isNotEmpty()) log.info(TAG, "feed: ${upserts.size} written, ${removed.size} removed, ${cards.size} shared")
                if (removed.isNotEmpty()) kudosToClear += uid
                clearKudosLocked(uid, result.value.cards.keys)
                GroupResult.Ok(upserts.size + removed.size)
            }
            is GroupResult.Problem -> result
        }
    }

    /**
     * S3: kudos on cards that left the feed go, with their counts (hidden, discarded, past 30 days,
     * or hidden by this account on a phone still on 0.7.0). One read when nothing is left over.
     */
    private suspend fun clearKudosLocked(uid: String, keep: Set<String>) {
        if (uid in kudosChecked && uid !in kudosToClear) return
        when (val cleared = remote.clearKudos(uid, keep)) {
            is GroupResult.Ok -> {
                kudosChecked += uid
                kudosToClear -= uid
            }
            // Tried again at the next publish.
            is GroupResult.Problem -> kudosToClear += uid
        }
    }

    /** Sharing is off: the feed goes (once per run, or whenever this phone still has uploads). */
    suspend fun stop(uid: String): GroupResult<Unit> = mutex.withLock { stopLocked(uid) }

    private suspend fun stopLocked(uid: String): GroupResult<Unit> {
        val nothingHere = local.uploads(uid).isEmpty()
        if (uid in stopped && nothingHere) return GroupResult.Ok(Unit)
        if (nothingHere) {
            // Most people never share: one read a run to be sure no feed is left (an earlier install),
            // instead of a delete every time.
            when (val read = remote.header(uid)) {
                is GroupResult.Problem -> return read
                is GroupResult.Ok -> if (read.value == null) {
                    stopped += uid
                    return GroupResult.Ok(Unit)
                }
            }
        }
        return when (val result = remote.deleteFeed(uid)) {
            is GroupResult.Ok -> {
                local.clearUploads(uid)
                stopped += uid
                checked -= uid
                names -= uid
                result
            }
            is GroupResult.Problem -> result
        }
    }

    /** Delete account: the feed, and this phone's copies of it and of friends' cards. Publishing to [uid] stops. */
    suspend fun deleteAll(uid: String): GroupResult<Unit> = mutex.withLock {
        closed += uid
        val result = remote.deleteFeed(uid)
        if (result is GroupResult.Ok) {
            local.clearUploads(uid)
            local.clearFriendsExcept(null)
            checked -= uid
            stopped += uid
            names -= uid
        }
        result
    }

    /** Delete account stopped (offline…) and the account stays: its feed is kept current again. */
    suspend fun reopen(uid: String) = mutex.withLock {
        closed -= uid
        checked -= uid
    }

    private companion object {
        const val TAG = "KeepupFeed"
    }
}

/** A random card ID: 20 letters and digits (never derived from the session or its time). */
fun newCardId(): String {
    val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    val random = SecureRandom()
    return String(CharArray(20) { chars[random.nextInt(chars.length)] })
}

/**
 * Friends' cards (S2) for the signed-in user, kept on this phone. A refresh reads each followed
 * person's header (one read); only new or changed cards are then fetched, and cards gone from the
 * header (hidden, discarded, past 30 days) are deleted from the copy. A refused read (the person
 * removed the user as a follower) or a missing header (they stopped sharing, deleted the account)
 * takes all of theirs away. At most every 5 minutes, apart from people never read yet.
 */
@Singleton
class FriendsFeed @Inject constructor(
    private val remote: FeedRepository,
    private val local: FeedLocalRepository,
    private val accounts: AccountRepository,
    private val time: TimeSource,
    private val log: AppLogger,
) {
    private val mutex = Mutex()
    private val state = MutableStateFlow(FeedStatus())
    val status: StateFlow<FeedStatus> = state.asStateFlow()

    /** viewer uid → when the last full refresh reached Firebase. */
    private val lastRefresh = mutableMapOf<String, Long>()

    /** Viewers whose own kudos were read from the server in this run (S3: once a run, one query). */
    private val givenRead = mutableSetOf<String>()
    private val kudosMutex = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    val cards: Flow<List<FriendCard>> = accounts.account.map { it?.uid }.distinctUntilChanged().flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList()) else local.observeFriendCards(uid)
    }

    /** Reads what is new from the people the user follows ([people] = the live follows). */
    suspend fun refresh(people: People) {
        if (!remote.available) return
        mutex.withLock {
            val viewer = people.me
            if (accounts.account.value?.uid != viewer) return
            val now = time.currentTimeMillis()
            val followed = people.following.map { it.to }.toSet()
            val kept = local.friendRevisions(viewer)
            // Unfollowed: their cards go at once (and the display already leaves them out).
            (kept.keys - followed).forEach { local.dropFriend(viewer, it) }
            val recent = now - (lastRefresh[viewer] ?: 0L) < FeedRules.REFRESH_MS
            val toRead = if (recent) followed - kept.keys else followed
            if (toRead.isEmpty()) return
            state.update { it.copy(refreshing = true) }
            var reached = false
            var offline = false
            for (owner in toRead) {
                when (val read = readOne(viewer, owner, kept[owner])) {
                    ReadResult.Done -> reached = true
                    ReadResult.Offline -> {
                        offline = true
                        break
                    }
                    ReadResult.Failed -> Unit
                }
            }
            if (reached && !offline && !recent) lastRefresh[viewer] = now
            if (reached && !offline && viewer !in givenRead) readGiven(viewer)
            state.update {
                FeedStatus(refreshing = false, lastSuccessMillis = if (reached) now else it.lastSuccessMillis, offline = offline)
            }
            log.info(TAG, "feed refresh: ${toRead.size} people read${if (offline) ", offline" else ""}")
        }
    }

    private enum class ReadResult { Done, Offline, Failed }

    private suspend fun readOne(viewer: String, owner: String, kept: Pair<String, Long>?): ReadResult {
        val header = when (val read = remote.header(owner)) {
            is GroupResult.Ok -> read.value
            is GroupResult.Problem -> when (read.problem) {
                GroupProblem.OFFLINE -> return ReadResult.Offline
                // No longer allowed to read it: removed as a follower (or the follow just ended).
                GroupProblem.NOT_ALLOWED -> {
                    local.dropFriend(viewer, owner)
                    return ReadResult.Done
                }
                else -> return ReadResult.Failed
            }
        }
        if (header == null) {
            local.dropFriend(viewer, owner)
            return ReadResult.Done
        }
        if (kept != null && kept.second == header.rev && kept.first == header.name) return readCounts(viewer, owner, header)
        val have = local.friendCardRevisions(viewer, owner)
        val deleted = have.keys - header.cards.keys
        val need = header.cards.filter { (id, rev) -> have[id] != rev }.keys
        val fetched = if (need.isEmpty()) {
            emptyList()
        } else {
            when (val read = remote.cards(owner, need)) {
                is GroupResult.Ok -> read.value
                is GroupResult.Problem -> return if (read.problem == GroupProblem.OFFLINE) ReadResult.Offline else ReadResult.Failed
            }
        }
        local.applyFriend(viewer, owner, header.name, header.rev, fetched, deleted)
        return readCounts(viewer, owner, header)
    }

    /**
     * S3: the kudos counts change without the header, so they are read on every refresh (one read),
     * only for someone with cards on their feed.
     */
    private suspend fun readCounts(viewer: String, owner: String, header: FeedHeader): ReadResult {
        if (header.cards.isEmpty()) return ReadResult.Done
        return when (val read = remote.kudosCounts(owner)) {
            is GroupResult.Ok -> {
                local.applyKudosCounts(viewer, owner, read.value)
                ReadResult.Done
            }
            is GroupResult.Problem -> if (read.problem == GroupProblem.OFFLINE) ReadResult.Offline else ReadResult.Done
        }
    }

    /** Marks the kept cards the user has given kudos to, as the server lists them (after a reinstall too). */
    private suspend fun readGiven(viewer: String) {
        when (val read = remote.kudosGiven(viewer)) {
            is GroupResult.Ok -> {
                local.markGiven(viewer, read.value.toSet())
                givenRead += viewer
            }
            is GroupResult.Problem -> Unit
        }
    }

    /**
     * Gives kudos to [owner]'s card, or takes them back when the user already gave them (S3). The card
     * changes on screen at once and goes back if Firebase refuses: [count] and [given] are what the
     * card shows now. [name] is the user's card name (the rules check it).
     */
    suspend fun toggleKudos(owner: String, cardId: String, count: Int, given: Boolean, name: suspend () -> String?): GroupResult<Unit> =
        kudosMutex.withLock {
            val viewer = accounts.account.value?.uid ?: return@withLock GroupResult.Problem(GroupProblem.FAILED)
            if (!remote.available || viewer == owner) return@withLock GroupResult.Problem(GroupProblem.FAILED)
            local.setKudos(viewer, owner, cardId, !given, if (given) count - 1 else count + 1)
            val result = if (given) {
                remote.takeBackKudos(owner, cardId, viewer)
            } else {
                val signed = name() ?: run {
                    local.setKudos(viewer, owner, cardId, given, count)
                    return@withLock GroupResult.Problem(GroupProblem.FAILED)
                }
                remote.giveKudos(owner, cardId, viewer, signed)
            }
            if (result is GroupResult.Problem) {
                local.setKudos(viewer, owner, cardId, given, count)
                // Refused: this phone may be out of date (given from another phone, the card hidden,
                // no longer followed). The next refresh reads it all again.
                if (result.problem == GroupProblem.NOT_ALLOWED) {
                    givenRead -= viewer
                    lastRefresh -= viewer
                }
                log.info(TAG, "kudos ${if (given) "take-back" else "give"} failed: ${result.problem}")
            } else {
                log.info(TAG, if (given) "kudos taken back" else "kudos given")
            }
            result
        }

    /** Delete account: every kudos the user gave goes, with its count (one write pair each). */
    suspend fun takeBackAll(uid: String): GroupResult<Int> = kudosMutex.withLock {
        val given = when (val read = remote.kudosGiven(uid)) {
            is GroupResult.Ok -> read.value
            is GroupResult.Problem -> return@withLock read
        }
        for (ref in given) {
            val back = remote.takeBackKudos(ref.author, ref.cardId, uid)
            if (back is GroupResult.Problem) return@withLock back
        }
        if (given.isNotEmpty()) log.info(TAG, "took back ${given.size} kudos")
        GroupResult.Ok(given.size)
    }

    private companion object {
        const val TAG = "KeepupFeed"
    }
}
