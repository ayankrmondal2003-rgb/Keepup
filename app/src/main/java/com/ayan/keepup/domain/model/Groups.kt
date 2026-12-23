package com.ayan.keepup.domain.model

/**
 * A study group (Part C step 15a) as its members see it: Firestore `groups/{id}`. People join
 * with its [code]; at most [MAX_MEMBERS] members.
 */
data class Group(
    val id: String,
    val name: String,
    val code: String,
    val memberCount: Int,
) {
    companion object {
        const val MAX_MEMBERS = 50
        const val MAX_NAME_LENGTH = 30

        /** Groups one person can be in (checked by the app; plenty for friends, class, exam batch). */
        const val MAX_GROUPS_PER_PERSON = 10
    }
}

/**
 * One member's line on the leaderboard: `groups/{id}/members/{uid}`. Each member's own phone
 * writes their name and this week's focus time ([weekStart] = that Monday as yyyymmdd).
 */
data class GroupMember(
    val uid: String,
    val name: String,
    val weekStart: Int,
    val weekSeconds: Long,
)

/** What this phone publishes about its user to each of their groups. */
data class MemberStats(val name: String, val weekStart: Int, val weekSeconds: Long)

/** A group found by its invite code, before joining. */
data class JoinPreview(val groupId: String, val name: String, val code: String)

enum class GroupProblem {
    OFFLINE,
    NO_SUCH_CODE,
    ALREADY_MEMBER,
    TOO_MANY_GROUPS,

    /** The server said no: when joining, most likely a full group. */
    NOT_ALLOWED,
    FAILED,
}

sealed interface GroupResult<out T> {
    data class Ok<T>(val value: T) : GroupResult<T>
    data class Problem(val problem: GroupProblem) : GroupResult<Nothing>
}

/** A live list from Firestore: still loading, the list, or why it couldn't be read. */
sealed interface Live<out T> {
    data object Loading : Live<Nothing>
    data class Ready<T>(val value: T) : Live<T>
    data class Failed(val problem: GroupProblem) : Live<Nothing>
}
