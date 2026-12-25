package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.Follow
import com.ayan.keepup.domain.model.FollowCard
import com.ayan.keepup.domain.model.FollowNumbers
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import kotlinx.coroutines.flow.Flow

/**
 * Following in Cloud Firestore (Tier 2 step S1). Every call needs a connection; [follows] follows
 * the server live while collected. Problems use the groups' [com.ayan.keepup.domain.model.GroupProblem].
 */
interface FollowRepository {
    /** False when this build has no Firebase project. */
    val available: Boolean

    /** Someone's card, read once; null when they have none (an older Stoic, or a deleted account). */
    suspend fun card(uid: String): GroupResult<FollowCard?>

    /** Whose follow link [code] is; null when nobody's. */
    suspend fun findByCode(code: String): GroupResult<FollowCard?>

    /**
     * Writes [uid]'s card. The first time it also makes their follow code (in one batch, as the
     * rules want); afterwards the code stays. Returns the card as stored.
     */
    suspend fun saveCard(uid: String, name: String, approvesFollowers: Boolean): GroupResult<FollowCard>

    /** Every follow [uid] is in, either way (both queries, live). */
    fun follows(uid: String): Flow<Live<List<Follow>>>

    /** [from] follows [to]: a request when [to] approves followers, else following at once. */
    suspend fun follow(from: String, to: String): GroupResult<FollowStatus>

    /** [to] accepts [from]'s request. */
    suspend fun accept(from: String, to: String): GroupResult<Unit>

    /** Ends a follow or a request (unfollow, cancel, decline, remove a follower). */
    suspend fun remove(from: String, to: String): GroupResult<Unit>

    /** What [uid]'s followers see; only they and [uid] can read it. */
    suspend fun publishNumbers(uid: String, numbers: FollowNumbers): GroupResult<Unit>

    /** [uid]'s numbers, read once; null when there are none yet. */
    suspend fun numbers(uid: String): GroupResult<FollowNumbers?>

    /** Delete account: every follow both ways, the numbers, the code and the card. */
    suspend fun deleteAll(uid: String): GroupResult<Unit>
}
