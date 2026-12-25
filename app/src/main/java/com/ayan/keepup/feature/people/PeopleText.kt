package com.ayan.keepup.feature.people

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.FollowNumbers
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.People
import com.ayan.keepup.domain.usecase.FollowNumbersRules
import java.time.LocalDate

/* The People pages' texts (Tier 2 S1), kept here so they can be tested on the JVM. */

/** Profile's row: "12 followers · 8 following". */
fun peopleLine(followers: Int, following: Int): String =
    "${if (followers == 1) "1 follower" else "$followers followers"} · $following following"

/** How the user stands with [uid]. */
fun followStateOf(people: People, uid: String): FollowState = when {
    people.following.any { it.to == uid } -> FollowState.FOLLOWING
    people.sent.any { it.to == uid } -> FollowState.REQUESTED
    else -> FollowState.NOT_FOLLOWING
}

/** A list row's line: "6h 20m this week · 5-day streak" / "2h 05m this week" / "Nothing yet this week". */
fun personLine(numbers: FollowNumbers, today: LocalDate): String {
    val week = FollowNumbersRules.weekSeconds(numbers, today)
    val streak = FollowNumbersRules.streakDays(numbers, today)
    val first = if (week >= 60) "${formatStudyTime(week)} this week" else "Nothing yet this week"
    return if (streak >= 2) "$first · $streak-day streak" else first
}

/** A person's page: "6h 20m" This week, "5 days" Streak, "84h" Total. */
fun personStats(numbers: FollowNumbers, today: LocalDate): List<Pair<String, String>> {
    val streak = FollowNumbersRules.streakDays(numbers, today)
    return listOf(
        formatStudyTime(FollowNumbersRules.weekSeconds(numbers, today)) to "This week",
        (if (streak == 1) "1 day" else "$streak days") to "Streak",
        totalText(numbers.totalSeconds) to "Total",
    )
}

/** Whole hours from an hour on ("84h", "1,392h"), else minutes. */
fun totalText(seconds: Long): String =
    if (seconds >= 3600) "%,dh".format(java.util.Locale.ENGLISH, seconds / 3600) else formatStudyTime(seconds)

/** What happened after a follow tap. */
fun followDoneText(name: String, status: FollowStatus): String = when (status) {
    FollowStatus.REQUESTED -> "Request sent. $name sees it on their Profile."
    FollowStatus.FOLLOWING -> "You follow $name now."
}

fun followProblemText(problem: GroupProblem, name: String?): String = when (problem) {
    GroupProblem.OFFLINE -> "You're offline. Try again once you're connected."
    GroupProblem.NO_SUCH_CODE ->
        if (name != null) "$name needs the newest Stoic before you can follow them." else "That follow link doesn't work any more."
    else -> "That didn't work. Try again in a moment."
}

/** The People page's problem line while its lists can't be read. */
fun peopleListProblem(problem: GroupProblem): String =
    if (problem == GroupProblem.OFFLINE) "You're offline. Your followers show once you're connected." else "Couldn't load your followers. Try again in a moment."
