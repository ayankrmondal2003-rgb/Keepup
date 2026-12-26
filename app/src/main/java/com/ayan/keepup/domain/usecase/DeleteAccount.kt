package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.domain.model.DeleteProblem
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.SyncProblem
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import com.ayan.keepup.domain.repository.GroupRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Settings → Account → Delete account (Part C step 18). Firebase on the Spark plan has no server
 * code, so the phone deletes everything itself, in an order that never strands data:
 *  1. confirm it's the signed-in person (a fresh Google ID token: Firebase deletes an account only
 *     shortly after a sign-in);
 *  2. delete every synced day (sync to the account stops first, so none comes back). First, because
 *     rules that don't allow it yet (not published) then stop it before anything changed;
 *  3. leave every group, as Leave does (the member line, the cheers and nudges sent and got there; a
 *     group the user is the last member of goes with its invite code), then read the list again: the
 *     account goes only when no group is left (one joined on another phone meanwhile, or a list read
 *     that missed one, stops it here);
 *  4. delete the shared sessions (Tier 2 S2's feed, with the kudos on them), take back every kudos
 *     the user gave (S3), then end every follow both ways and delete the user's card, follow code and
 *     the numbers followers saw (Tier 2 S1);
 *  5. delete the Firebase account itself, which signs out. Only now: afterwards the rules let
 *     nobody touch the data any more.
 * Everything on the phone (sessions, videos, settings) stays. Each step can be repeated, so after a
 * problem (offline…) trying again carries on; while the account stays, syncing to it starts again
 * (the days come back), so phone and account agree.
 */
@Singleton
class DeleteAccount @Inject constructor(
    private val accounts: AccountRepository,
    private val groups: GroupRepository,
    private val following: Following,
    private val feed: ShareSessions,
    private val friendsFeed: FriendsFeed,
    private val sync: SyncSessions,
    private val memory: GroupMemoryRepository,
    private val log: AppLogger,
) {
    private val mutex = Mutex()

    /** [idToken]: from Google's account sheet, picked again just now. Null when everything was deleted. */
    suspend operator fun invoke(idToken: String): DeleteProblem? = mutex.withLock {
        val uid = accounts.account.value?.uid ?: return@withLock DeleteProblem.NOT_SIGNED_IN
        accounts.confirm(idToken)?.let { return@withLock it }

        sync.deleteAll(uid)?.let { problem ->
            sync.reopen(uid)
            return@withLock problem.asDeleteProblem()
        }
        val problem = leaveAll(uid) ?: deleteFeed(uid) ?: takeBackKudos(uid) ?: unfollowAll(uid) ?: accounts.delete()
        if (problem != null) {
            sync.reopen(uid)
            feed.reopen(uid)
            return@withLock problem
        }
        memory.forget()
        log.info(TAG, "account deleted: synced days deleted, every group left, following deleted")
        null
    }

    /** Leaves every group on the user's list, then checks the list is empty. Null when it is. */
    private suspend fun leaveAll(uid: String): DeleteProblem? {
        val ids = when (val mine = groups.myGroupIds(uid)) {
            is GroupResult.Ok -> mine.value
            is GroupResult.Problem -> return mine.problem.asDeleteProblem()
        }
        for (id in ids) {
            val left = groups.leave(uid, id)
            if (left is GroupResult.Problem) return left.problem.asDeleteProblem()
        }
        return when (val after = groups.myGroupIds(uid)) {
            is GroupResult.Problem -> after.problem.asDeleteProblem()
            is GroupResult.Ok -> if (after.value.isEmpty()) {
                log.info(TAG, "left ${ids.size} groups")
                null
            } else {
                log.warn(TAG, "still in ${after.value.size} groups after leaving: the account stays")
                DeleteProblem.FAILED
            }
        }
    }

    /** The shared sessions (S2). Null when gone. */
    private suspend fun deleteFeed(uid: String): DeleteProblem? = when (val result = feed.deleteAll(uid)) {
        is GroupResult.Ok -> null
        is GroupResult.Problem -> result.problem.asDeleteProblem()
    }

    /** Every kudos the account gave to other people's sessions (S3), with their counts. Null when gone. */
    private suspend fun takeBackKudos(uid: String): DeleteProblem? = when (val result = friendsFeed.takeBackAll(uid)) {
        is GroupResult.Ok -> null
        is GroupResult.Problem -> result.problem.asDeleteProblem()
    }

    /** Follows, card, code and numbers (S1). Null when gone. */
    private suspend fun unfollowAll(uid: String): DeleteProblem? = when (val result = following.deleteAll(uid)) {
        is GroupResult.Ok -> null
        is GroupResult.Problem -> result.problem.asDeleteProblem()
    }

    private fun GroupProblem.asDeleteProblem() = if (this == GroupProblem.OFFLINE) DeleteProblem.OFFLINE else DeleteProblem.FAILED

    private fun SyncProblem.asDeleteProblem() = if (this == SyncProblem.OFFLINE) DeleteProblem.OFFLINE else DeleteProblem.FAILED

    private companion object {
        const val TAG = "KeepupAccount"
    }
}
