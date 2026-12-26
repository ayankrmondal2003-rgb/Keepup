package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.GroupAlert
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.KudosMarks
import com.ayan.keepup.domain.model.KudosPerson
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.FeedLocalRepository
import com.ayan.keepup.domain.repository.FeedRepository
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import com.ayan.keepup.domain.repository.SessionRepository
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * Kudos on the user's own shared sessions (Tier 2 S3, the owner, 26 Dec 2026). Only the author sees
 * who gave kudos: in the studio, and as a notification from the 15-minute background check
 * ("Ana and Ben gave you kudos · On Evening Physics"). Followers see only the count.
 */

/** Who gave kudos to one of the user's sessions, for its studio. */
@Singleton
class AuthorKudos @Inject constructor(
    private val remote: FeedRepository,
    private val local: FeedLocalRepository,
    private val accounts: AccountRepository,
    private val marks: KudosMarksStore,
) {
    /** Newest first; null when the session isn't on the feed or Firebase can't be reached. Up to one read a person. */
    suspend fun people(sessionId: Long): List<KudosPerson>? {
        if (!remote.available) return null
        val uid = accounts.account.value?.uid ?: return null
        val cardId = local.uploads(uid).firstOrNull { it.sessionId == sessionId }?.cardId ?: return null
        val people = (remote.kudosOn(uid, cardId) as? GroupResult.Ok)?.value ?: return null
        // Seen here: the background check won't announce them again.
        marks.seen(uid, cardId, people)
        return people
    }
}

/** The kudos check's marks, shared by the check and the studio (seen there = not announced). */
@Singleton
class KudosMarksStore @Inject constructor(private val memory: GroupMemoryRepository) {
    private val mutex = Mutex()

    suspend fun current(): KudosMarks? = memory.kudosMarks.first()

    suspend fun save(marks: KudosMarks) = mutex.withLock { memory.setKudosMarks(marks) }

    suspend fun seen(uid: String, cardId: String, people: List<KudosPerson>) = mutex.withLock {
        val now = memory.kudosMarks.first()?.takeIf { it.uid == uid } ?: KudosMarks(uid, emptyMap())
        val newest = people.maxOfOrNull { it.atMillis } ?: 0L
        val old = now.cards[cardId]
        val mark = KudosMarks.KudosMark(people.size, maxOf(newest, old?.lastAtMillis ?: 0L))
        memory.setKudosMarks(now.copy(cards = now.cards + (cardId to mark)))
    }
}

/**
 * The background check's kudos part: one read of the user's counts; a card whose count rose is
 * then asked for the kudos since the last one seen (one read each). A card the check hasn't seen
 * yet (also every card at an account's first check) counts kudos from the last
 * [LOOK_BACK_MS] as news, as the group notes' first check does: older ones were given while
 * the checks didn't run and are left quiet.
 */
@Singleton
class KudosAlerts @Inject constructor(
    private val remote: FeedRepository,
    private val local: FeedLocalRepository,
    private val sessions: SessionRepository,
    private val marks: KudosMarksStore,
    private val time: TimeSource,
    private val log: AppLogger,
) {
    /** New kudos as alerts (one per session, the newest name first); null when Firebase can't be reached. */
    suspend fun check(uid: String, zone: ZoneId): List<GroupAlert>? {
        val counts = when (val read = remote.kudosCounts(uid)) {
            is GroupResult.Ok -> read.value
            is GroupResult.Problem -> return null
        }
        val now = time.currentTimeMillis()
        val before = marks.current()?.takeIf { it.uid == uid } ?: KudosMarks(uid, emptyMap())
        val sessionOf = local.uploads(uid).associate { it.cardId to it.sessionId }
        val alerts = mutableListOf<GroupAlert>()
        val after = mutableMapOf<String, KudosMarks.KudosMark>()
        for ((cardId, count) in counts) {
            val old = before.cards[cardId]
            if (count <= (old?.count ?: 0)) {
                after[cardId] = KudosMarks.KudosMark(count, old?.lastAtMillis ?: now)
                continue
            }
            val since = old?.lastAtMillis ?: (now - LOOK_BACK_MS)
            val people = when (val read = remote.kudosOn(uid, cardId, since)) {
                is GroupResult.Ok -> read.value.filter { it.atMillis > since }
                // Tried again at the next check (the mark stays as it was).
                is GroupResult.Problem -> {
                    old?.let { after[cardId] = it }
                    continue
                }
            }
            after[cardId] = KudosMarks.KudosMark(count, maxOf(since, people.maxOfOrNull { it.atMillis } ?: since))
            val session = sessionOf[cardId]?.let { sessions.getSession(it) } ?: continue
            if (people.isEmpty()) continue
            alerts += GroupAlert(
                kind = AlertKind.KUDOS,
                groupId = session.id.toString(),
                groupName = SessionTitler.title(session, zone),
                names = people.map { it.name }.distinct(),
                atMillis = people.maxOf { it.atMillis },
            )
        }
        marks.save(KudosMarks(uid, after))
        if (alerts.isNotEmpty()) log.info(TAG, "kudos: ${alerts.size} sessions with new kudos")
        return alerts
    }

    companion object {
        /** How far back the first look at a card goes. */
        const val LOOK_BACK_MS = 24 * 60 * 60 * 1000L
        private const val TAG = "KeepupAlerts"
    }
}
