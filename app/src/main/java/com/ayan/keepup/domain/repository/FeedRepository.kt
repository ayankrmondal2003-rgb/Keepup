package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.FeedCard
import com.ayan.keepup.domain.model.FeedHeader
import com.ayan.keepup.domain.model.FeedUpload
import com.ayan.keepup.domain.model.FriendCard
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.KudosPerson
import com.ayan.keepup.domain.model.KudosRef
import kotlinx.coroutines.flow.Flow

/**
 * The feed in Cloud Firestore (Tier 2 step S2): a header and one document per card (see
 * `firestore.rules`, "Feed"). Problems use the groups' [com.ayan.keepup.domain.model.GroupProblem]:
 * NOT_ALLOWED when the user doesn't follow that person (any more).
 */
interface FeedRepository {
    val available: Boolean

    /** [uid]'s header from the server; null when they share nothing. */
    suspend fun header(uid: String): GroupResult<FeedHeader?>

    /** [uid]'s cards with these IDs (missing ones are left out). */
    suspend fun cards(uid: String, ids: Collection<String>): GroupResult<List<FeedCard>>

    /**
     * Brings the user's own feed to exactly [cards]: those in [changed], and any the header doesn't
     * list, are written (their rev set to the new revision); cards not in [cards] are deleted; the
     * header is named [name]. One transaction; nothing is written when nothing differs. Returns the
     * header as it is afterwards.
     */
    suspend fun publish(uid: String, name: String, cards: List<FeedCard>, changed: Set<String>): GroupResult<FeedHeader>

    /** Sharing off, or Delete account: every card with its kudos, the counts and the header. */
    suspend fun deleteFeed(uid: String): GroupResult<Unit>

    // ---- Kudos (S3) ----

    /** [author]'s kudos counts, card ID → count, from the server (empty when nobody gave any). */
    suspend fun kudosCounts(author: String): GroupResult<Map<String, Int>>

    /** The kudos and the count one up, in one batch, signed [name] (the user's card name). */
    suspend fun giveKudos(author: String, cardId: String, me: String, name: String): GroupResult<Unit>

    /** The kudos gone and the count one down. */
    suspend fun takeBackKudos(author: String, cardId: String, me: String): GroupResult<Unit>

    /** Every kudos [me] gave, wherever it is (one collection-group query). */
    suspend fun kudosGiven(me: String): GroupResult<List<KudosRef>>

    /** Who gave kudos to [me]'s card [cardId], newest first; only those after [afterMillis] when given. */
    suspend fun kudosOn(me: String, cardId: String, afterMillis: Long? = null): GroupResult<List<KudosPerson>>

    /**
     * The author's clean-up: every card in the counts that isn't in [keep] (it left the feed, also
     * through a phone on 0.7.0) loses its kudos and its count. Returns how many cards were cleared.
     */
    suspend fun clearKudos(me: String, keep: Set<String>): GroupResult<Int>
}

/** What this phone keeps for the feed (Room): the studio's choices, uploads, and friends' cards. */
interface FeedLocalRepository {
    /** The studio's "Shared with followers" per session, where the user changed it. */
    fun observeChoices(): Flow<Map<Long, Boolean>>
    suspend fun setChoice(sessionId: Long, shared: Boolean)

    suspend fun uploads(uid: String): List<FeedUpload>
    suspend fun saveUploads(uid: String, saved: List<FeedUpload>, removed: Collection<Long>)
    suspend fun clearUploads(uid: String)

    /** Friends' cards kept for [viewer]. */
    fun observeFriendCards(viewer: String): Flow<List<FriendCard>>

    /** [viewer]'s copy of each followed person's header: owner → (name, rev). */
    suspend fun friendRevisions(viewer: String): Map<String, Pair<String, Long>>

    /** The card revisions kept for [owner]: card ID → rev. */
    suspend fun friendCardRevisions(viewer: String, owner: String): Map<String, Long>

    /** After reading [owner]'s header: write [upserts], delete [deleted], store the header's name and rev. */
    suspend fun applyFriend(viewer: String, owner: String, name: String, rev: Long, upserts: List<FeedCard>, deleted: Collection<String>)

    /** Everything kept of [owner] (unfollowed, removed as a follower, or they stopped sharing). */
    suspend fun dropFriend(viewer: String, owner: String)

    /** Every friend's card kept for anyone but [viewer] (null = for everyone: signed out). */
    suspend fun clearFriendsExcept(viewer: String?)

    /** [owner]'s kudos counts as just read (S3): every kept card of theirs gets its count (0 when missing). */
    suspend fun applyKudosCounts(viewer: String, owner: String, counts: Map<String, Int>)

    /** The user gave ([given]) or took back kudos on a card: its count is [count] now. */
    suspend fun setKudos(viewer: String, owner: String, cardId: String, given: Boolean, count: Int)

    /** Every kudos the user has given, as the server lists them: the kept cards are marked to match. */
    suspend fun markGiven(viewer: String, given: Set<KudosRef>)
}
