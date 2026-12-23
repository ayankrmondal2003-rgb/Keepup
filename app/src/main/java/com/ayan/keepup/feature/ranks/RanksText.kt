package com.ayan.keepup.feature.ranks

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupProblem

/*
 * Texts of the study groups on Ranks (Part C step 15a), without Compose so they are unit-tested.
 */

/** The ranking's numbers, as in Figma: "01", "02" … "10", "50". */
fun rankLabel(rank: Int): String = rank.toString().padStart(2, '0')

/** Figma's week totals have padded minutes: "32h 15m", "25h 05m"; under an hour "45m"; nothing yet "0m". */
fun leaderTime(seconds: Long): String = if (seconds < 60) "0m" else formatStudyTime(seconds)

fun memberCountText(count: Int): String = if (count == 1) "1 member" else "$count members"

/** What the share sheet sends: the code in its own words, so pasting the whole message works too. */
fun inviteMessage(group: Group): String =
    "Join my study group \"${group.name}\" on Stoic and let's compare focus time each week. " +
        "In Stoic, open Ranks → Join with a code and enter ${group.code}"

/** The code, spaced for reading out: "K7P 2QM". */
fun spacedCode(code: String): String = if (code.length == 6) "${code.take(3)} ${code.drop(3)}" else code

/** Who sees what, said wherever a name goes online (making or joining a group). */
fun whoSeesWhat(name: String): String =
    "Members see your name, $name, and your focus time each week. Change your name in Profile."

fun leaveMessage(group: Group): String = if (group.memberCount <= 1) {
    "You're its only member, so the group and its invite code are deleted."
} else {
    "You leave its leaderboard. You can join again with its invite code."
}

/** Why making, finding, joining or leaving a group didn't work. */
fun groupProblemText(problem: GroupProblem, code: String? = null): String = when (problem) {
    GroupProblem.OFFLINE -> "You're offline. Connect to the internet and try again."
    GroupProblem.NO_SUCH_CODE -> if (code.isNullOrEmpty()) {
        "That isn't an invite code. Codes have 6 letters and numbers, like K7P2QM."
    } else {
        "No group has the code $code. Check it with the friend who sent it."
    }
    GroupProblem.ALREADY_MEMBER -> "You're already in that group."
    GroupProblem.TOO_MANY_GROUPS -> "You're in ${Group.MAX_GROUPS_PER_PERSON} groups, the most Stoic allows. Leave one to join another."
    GroupProblem.NOT_ALLOWED -> "Couldn't join. The group may be full (${Group.MAX_MEMBERS} people)."
    GroupProblem.FAILED -> "Something went wrong. Try again."
}

/** A list that couldn't be read. */
fun groupsLoadProblemText(problem: GroupProblem): String = when (problem) {
    GroupProblem.OFFLINE -> "You're offline. Your groups show once you're connected."
    else -> "Couldn't load your groups. Try again later."
}

/** Profile's "Study groups" card. */
fun groupsCardLine(signedIn: Boolean, groups: List<Group>?): String = when {
    !signedIn -> "Sign in to join one"
    groups == null -> "Your groups and this week's leaderboard"
    groups.isEmpty() -> "Make one or join with an invite code"
    groups.size == 1 -> "${groups[0].name} · ${memberCountText(groups[0].memberCount)}"
    groups.size == 2 -> "${groups[0].name} and 1 more group"
    else -> "${groups[0].name} and ${groups.size - 1} more groups"
}

const val GLOBAL_COMING_TITLE = "Global ranking comes later"
const val GLOBAL_COMING_TEXT =
    "A ranking of everyone on Stoic arrives in a later update, with checks that keep it fair. " +
        "For now, compare focus time with your groups."

const val NO_GROUPS_TEXT =
    "Make a group for your friends or class and share its invite code, or join a group with a code a friend sent you."
