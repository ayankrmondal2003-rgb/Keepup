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
    /** The group's weekly goal in hours (step 15b); 0 = none. Any member can change it. */
    val weeklyGoalHours: Int = 0,
    /**
     * The user ID of the member who set the goal last (never their name: the app shows the name
     * they have now, and nothing once they leave).
     */
    val goalSetBy: String? = null,
    /**
     * The week (its Monday, yyyymmdd) whose goal the members' totals reached (step 16), marked by
     * the member whose synced session got it there; 0 = not reached. Changing the goal clears it.
     */
    val goalReachedWeek: Int = 0,
    /**
     * True while this phone's own change to the group (a goal, a "reached" mark, a join) waits for the
     * server, which may still refuse it. Notifications ignore such a group until it is confirmed (step 16).
     */
    val unconfirmed: Boolean = false,
) {
    companion object {
        const val MAX_MEMBERS = 50
        const val MAX_NAME_LENGTH = 30
        const val MAX_GOAL_HOURS = 500

        /** Groups one person can be in (checked by the app; plenty for friends, class, exam batch). */
        const val MAX_GROUPS_PER_PERSON = 10
    }
}

/**
 * One member's line on the leaderboard: `groups/{id}/members/{uid}`. Each member's own phone
 * writes their name and this week's focus time ([weekStart] = that Monday as yyyymmdd), today's
 * ([todayDate] yyyymmdd in their zone) and, while they record, when they started ([focusingSince])
 * with a heartbeat ([beatAt], server time) every few minutes (step 15b).
 */
data class GroupMember(
    val uid: String,
    val name: String,
    val weekStart: Int,
    val weekSeconds: Long,
    val todayDate: Int = 0,
    val todaySeconds: Long = 0,
    val focusingSince: Long? = null,
    val beatAt: Long? = null,
    /** When they joined (server time, epoch ms); step 16 reads it to name new members. */
    val joinedAt: Long? = null,
    /**
     * A private profile (step 18): the line holds only the name and week, so [todayDate] and
     * [focusingSince] are empty, and nobody can nudge them.
     */
    val isPrivate: Boolean = false,
)

/** What this phone publishes about its user to each of their groups. */
data class MemberStats(
    val name: String,
    val weekStart: Int,
    val weekSeconds: Long,
    val todayDate: Int = 0,
    val todaySeconds: Long = 0,
    /** When the session being recorded started (epoch ms); null when not recording or hidden. */
    val focusingSince: Long? = null,
    /** Settings → Privacy → Private profile (step 18): only [name] and the week are sent. */
    val isPrivate: Boolean = false,
)

/** A cheer or nudge for the user, with the name of the group it came in. */
data class InboxNote(val note: GroupNote, val groupName: String)

enum class NoteType(val key: String) {
    CHEER("cheer"),
    NUDGE("nudge"),
}

/**
 * A cheer or a nudge (step 15b): `groups/{gid}/notes/{type_from_to_day}`, so one of each kind per
 * person per day. Only the sender and the receiver can read it; the receiver deletes it.
 */
data class GroupNote(
    val id: String,
    val groupId: String,
    val type: NoteType,
    val from: String,
    val fromName: String,
    val to: String,
    /** The sender's day (yyyymmdd). */
    val day: Int,
    /** Server time it was sent; null while not confirmed. */
    val atMillis: Long?,
) {
    companion object {
        fun id(type: NoteType, from: String, to: String, day: Int) = "${type.key}_${from}_${to}_$day"
    }
}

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
