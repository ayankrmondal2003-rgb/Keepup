package com.ayan.keepup.domain.model

/**
 * One study group's week as this phone last saw it (Part C step 19), for the weekly wrap's group
 * card. Member lines in Firestore only hold the current week, and each phone starts a new week on
 * its line soon after Monday begins, so last week's numbers exist only where they were saved in
 * time: here, on the phone, by member ID only (no names; nothing of it is sent anywhere).
 */
data class GroupWeek(
    val groupId: String,
    val groupName: String,
    /** The week's Monday, yyyymmdd. */
    val monday: Int,
    /** Whose wrap this is (the account it was saved for). */
    val uid: String,
    /** The group's weekly goal in hours when it was saved; 0 = none. */
    val goalHours: Int,
    /** Each member's focus that week, by user ID (the user included). */
    val seconds: Map<String, Long>,
    /** When it was saved (epoch ms). */
    val savedAtMillis: Long,
) {
    val totalSeconds: Long get() = seconds.values.sum()
    val mySeconds: Long get() = seconds[uid] ?: 0L
    val memberCount: Int get() = seconds.size

    /** 1 = the most focus; equal times share a place (no names to break the tie on a shared card). */
    val myRank: Int get() = 1 + seconds.count { (id, s) -> id != uid && s > mySeconds }
}

/** What the weekly wrap's notification says (Part C step 19). [monday] = the week, yyyymmdd. */
data class WrapNotice(val monday: Int, val title: String, val body: String)
