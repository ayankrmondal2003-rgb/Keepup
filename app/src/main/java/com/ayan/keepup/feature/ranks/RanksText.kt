package com.ayan.keepup.feature.ranks

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.InboxNote
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.usecase.InviteLinks
import com.ayan.keepup.domain.usecase.LeaderRow

/*
 * Texts of the study groups on Ranks (Part C step 15a), without Compose so they are unit-tested.
 */

/** The ranking's numbers, as in the Momentum drawings: "4", "12". */
fun rankLabel(rank: Int): String = rank.toString()

/** Figma's week totals have padded minutes: "32h 15m", "25h 05m"; under an hour "45m"; nothing yet "0m". */
fun leaderTime(seconds: Long): String = if (seconds < 60) "0m" else formatStudyTime(seconds)

fun memberCountText(count: Int): String = if (count == 1) "1 member" else "$count members"

/** Under the group's name: "6 members · Dec 21–27". */
fun groupLine(memberCount: Int, week: String): String =
    if (week.isBlank()) memberCountText(memberCount) else "${memberCountText(memberCount)} · $week"

/** Beside "This week". */
const val RESETS_NOTE = "Resets every Monday"

/** The podium (README 7.5) needs three members with focus time this week; otherwise only rows. */
fun showsPodium(rows: List<LeaderRow>): Boolean = rows.count { it.seconds >= 60 } >= 3

/** A name on the board: the user is "You". */
fun boardName(row: LeaderRow): String = if (row.isMe) "You" else row.name

/** What TalkBack reads for a row: "Priya, 19h 40m this week. Cheer or nudge" (yours has no action). */
fun boardRowDescription(row: LeaderRow): String {
    val week = "${boardName(row)}, ${leaderTime(row.seconds)} this week"
    return if (row.isMe) "$week. Place ${row.rank}" else "$week. Place ${row.rank}. Cheer or nudge"
}

/** "first", "second", "third" for the podium. */
fun placeWord(rank: Int): String = when (rank) {
    1 -> "first"
    2 -> "second"
    3 -> "third"
    else -> "place $rank"
}

/** What TalkBack reads for a podium place: "Maya, first place, 31h 20m this week". */
fun podiumDescription(row: LeaderRow): String =
    "${boardName(row)}, ${placeWord(row.rank)} place, ${leaderTime(row.seconds)} this week"

/** The goal bar's one sentence: "87 percent of the group goal". */
fun goalPercentText(totalSeconds: Long, goalSeconds: Long): String {
    if (goalSeconds <= 0) return "No group goal"
    val percent = (totalSeconds * 100 / goalSeconds).toInt()
    return "$percent percent of the group goal"
}

/**
 * What the share sheet sends (step 15b): the invite link, which opens Stoic on the group, and the
 * code in its own words for typing it in (pasting the whole message into "Join with a code" works too).
 */
fun inviteMessage(group: Group): String =
    "Join my study group \"${group.name}\" on Stoic and let's compare focus time each week: " +
        "${InviteLinks.link(group.code)}\n\nOr open Stoic → Ranks → Join with a code and enter ${group.code}"

/** The code, spaced for reading out: "K7P 2QM". */
fun spacedCode(code: String): String = if (code.length == 6) "${code.take(3)} ${code.drop(3)}" else code

/** Who sees what, said wherever a name goes online (making or joining a group); less with a private profile (step 18). */
fun whoSeesWhat(name: String, privateProfile: Boolean = false): String = if (privateProfile) {
    "Members see your name, $name, and your focus time this week (your profile is private). Change your name in Profile."
} else {
    "Members see your name, $name, your focus time today and this week, and when you're recording. " +
        "Change your name in Profile."
}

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

// ---- Step 15b: focusing now, the group goal, cheers and nudges ----

/** One face under "Focusing now": today's time = synced today + this session so far. */
data class FocusingFace(val uid: String, val name: String, val todaySeconds: Long, val isMe: Boolean)

/** Figma's "3 focusing now". */
fun focusingCountText(count: Int): String = "$count focusing now"

/** Figma's "Maya, Leo, Priya": at most three names, then "+2"; the user is "You". */
fun focusingNames(faces: List<FocusingFace>): String {
    val names = faces.map { if (it.isMe) "You" else it.name }
    return if (names.size <= 3) names.joinToString(", ") else names.take(3).joinToString(", ") + " +${names.size - 3}"
}

const val NOBODY_FOCUSING = "Nobody focusing right now"

/** Under a face: "1h 32m today". */
fun faceTimeText(seconds: Long): String = "${leaderTime(seconds)} today"

/** The face's letter. */
fun initialOf(name: String): String = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

/** "of 20h together". */
fun goalOfText(goalHours: Int): String = "of ${goalHours}h together"

/** "7h 30m to go · 4 days left", "… · last day", or "Goal reached together". */
fun goalLeftText(leftSeconds: Long, daysLeft: Int): String {
    if (leftSeconds <= 0) return "Goal reached together"
    val days = if (daysLeft <= 1) "last day" else "$daysLeft days left"
    return "${leaderTime(leftSeconds.coerceAtLeast(60))} to go · $days"
}

/** "Set by Maya" / "Set by you"; nothing once the member who set it has left. */
fun goalSetByText(setByUid: String?, setByName: String?, myUid: String?): String? = when {
    setByUid.isNullOrBlank() -> null
    setByUid == myUid -> "Set by you"
    setByName.isNullOrBlank() -> null
    else -> "Set by $setByName"
}

/** A part of the goal bar in its legend: "You 5h 00m", "Maya 3h 10m", "3 others 2h". */
fun goalShareText(name: String, isMe: Boolean, seconds: Long): String = "${if (isMe) "You" else name} ${leaderTime(seconds)}"

const val NO_GOAL_TEXT = "Pick a number of hours for the whole group this week. Everyone's focus time adds up."

/** The goal dialog's line under the hours: "About 10h each for 2 members". */
fun goalEachText(goalHours: Int, memberCount: Int): String {
    if (memberCount <= 1) return "Everyone who joins adds to it."
    val each = goalHours * 60 / memberCount
    val time = if (each % 60 == 0) "${each / 60}h" else "${each / 60}h ${(each % 60).toString().padStart(2, '0')}m"
    return "About $time each for $memberCount members"
}

/** The nudge card: "Meera hasn't focused yet today". */
fun nudgeLine(name: String): String = "$name hasn't focused yet today"

/** The member dialog: "1h 20m this week · 25m today", or "1h 20m this week · Private profile" (step 18). */
fun memberStatsText(weekSeconds: Long, todaySeconds: Long, privateProfile: Boolean = false): String =
    "${leaderTime(weekSeconds)} this week · " + if (privateProfile) "Private profile" else "${leaderTime(todaySeconds)} today"

/** "Maya", "Maya and Leo", "Maya, Leo and 2 others" (the notifications say it the same way). */
fun namesText(names: List<String>): String = com.ayan.keepup.domain.usecase.GroupNames.listed(names)

/**
 * The cheers and nudges card: "Maya and Leo cheered you on" / "Leo nudged you to focus today",
 * one line for each kind, newest sender first.
 */
fun inboxLines(notes: List<InboxNote>): List<String> {
    fun senders(type: NoteType) = notes.filter { it.note.type == type }.map { it.note.fromName.ifBlank { "A friend" } }.distinct()
    val cheers = senders(NoteType.CHEER)
    val nudges = senders(NoteType.NUDGE)
    return listOfNotNull(
        cheers.takeIf { it.isNotEmpty() }?.let { "${namesText(it)} cheered you on" },
        nudges.takeIf { it.isNotEmpty() }?.let { "${namesText(it)} nudged you to focus today" },
    )
}

/** Where they came from: "In Probe Owls" or "In your groups". */
fun inboxDetail(notes: List<InboxNote>): String {
    val groups = notes.map { it.groupName }.distinct()
    return if (groups.size == 1) "In ${groups[0]}" else "In your groups"
}

fun cheerSentText(name: String): String = "You cheered $name on."

fun nudgeSentText(name: String): String = "Nudge sent to $name."

/** A cheer or nudge that didn't go. */
fun noteProblemText(problem: GroupProblem, type: NoteType): String = when (problem) {
    GroupProblem.OFFLINE -> "You're offline. Connect to the internet and try again."
    GroupProblem.NOT_ALLOWED -> if (type == NoteType.CHEER) {
        "You've cheered them on today already."
    } else {
        "No nudge needed: they've focused today, or you nudged them already."
    }
    else -> "Something went wrong. Try again."
}

/** A goal that wasn't saved. */
fun goalProblemText(problem: GroupProblem): String = when (problem) {
    GroupProblem.OFFLINE -> "You're offline. Connect to the internet and try again."
    else -> "Couldn't save the goal. Try again."
}

const val CHEER_HINT = "Tap a friend to cheer them on."
