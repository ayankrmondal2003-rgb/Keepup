package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.FeedCard
import com.ayan.keepup.domain.model.FeedHeader
import com.ayan.keepup.domain.model.FeedUpload
import com.ayan.keepup.domain.model.FriendCard
import com.ayan.keepup.domain.model.GroupResult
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

    /** Sharing off, or Delete account: every card and the header. */
    suspend fun deleteFeed(uid: String): GroupResult<Unit>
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
}
