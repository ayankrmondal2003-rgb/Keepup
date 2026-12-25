package com.ayan.keepup.domain.model

/*
 * Following (Tier 2 step S1). People are found only through a shared study group or a follow link
 * (no search). Firestore layout and rules: `firestore.rules`, section "Following".
 */

/**
 * A person's card, `users/{uid}`: the name followers see, whether each new follower waits for their
 * OK, and the code of their follow link (https://stoic-9a515.web.app/follow/CODE).
 */
data class FollowCard(
    val uid: String,
    val name: String,
    val approvesFollowers: Boolean,
    val code: String,
)

enum class FollowStatus(val key: String) {
    /** Waits for the person followed to accept. */
    REQUESTED("requested"),
    FOLLOWING("following"),
}

/** One follow, `follows/{from}_{to}`: [from] follows (or asked to follow) [to]. */
data class Follow(
    val from: String,
    val to: String,
    val status: FollowStatus,
    /** Server time it was made or accepted (epoch ms); null while not confirmed. */
    val atMillis: Long? = null,
) {
    val id: String get() = id(from, to)

    companion object {
        fun id(from: String, to: String) = "${from}_$to"
    }
}

/**
 * What followers see, `followStats/{uid}`: this week's focus time ([weekStart] = its Monday,
 * yyyymmdd), the daily streak with the last day it counts ([streakDay], yyyymmdd), and the total.
 * Written by the person's own phone while Stoic runs, so it can be a few days old: readers count an
 * old week as 0 and an old streak as over.
 */
data class FollowNumbers(
    val weekStart: Int,
    val weekSeconds: Long,
    val streakDays: Int,
    val streakDay: Int,
    val totalSeconds: Long,
)

/** The signed-in user's follows, split up. */
data class People(
    val me: String,
    /** Following the user (accepted). */
    val followers: List<Follow>,
    /** People the user follows (accepted). */
    val following: List<Follow>,
    /** Waiting for the user's OK, oldest first. */
    val requests: List<Follow>,
    /** The user's own requests, waiting for the other person. */
    val sent: List<Follow>,
) {
    fun followsMe(uid: String) = followers.any { it.from == uid }

    companion object {
        fun of(me: String, all: List<Follow>): People {
            val sorted = all.sortedBy { it.atMillis ?: Long.MAX_VALUE }
            return People(
                me = me,
                followers = sorted.filter { it.to == me && it.status == FollowStatus.FOLLOWING },
                following = sorted.filter { it.from == me && it.status == FollowStatus.FOLLOWING },
                requests = sorted.filter { it.to == me && it.status == FollowStatus.REQUESTED },
                sent = sorted.filter { it.from == me && it.status == FollowStatus.REQUESTED },
            )
        }
    }
}
