package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.GroupWeek
import com.ayan.keepup.domain.model.KudosMarks
import kotlinx.coroutines.flow.Flow

/**
 * What this phone remembers about the user's study groups between runs of the app (Part C step
 * 16), so a restart (the background check starts Stoic's process every 15 minutes) repeats
 * nothing: what the alerts were raised for, and the member line last written to the groups.
 */
interface GroupMemoryRepository {
    /** Null until the first check for an account. */
    val alertMarks: Flow<AlertMarks?>

    suspend fun setAlertMarks(marks: AlertMarks)

    /** What GroupStatsPublisher last wrote to every one of the user's groups ("uid|…"), or null. */
    suspend fun lastPublished(): String?

    suspend fun setLastPublished(stamp: String?)

    /** The groups' weeks saved for the weekly wrap (step 19), oldest week first. */
    val groupWeeks: Flow<List<GroupWeek>>

    /** Replaces every saved group week with [weeks]. */
    suspend fun setGroupWeeks(weeks: List<GroupWeek>)

    /** What the kudos check last saw (Tier 2 S3), or null before its first check. */
    val kudosMarks: Flow<KudosMarks?>

    suspend fun setKudosMarks(marks: KudosMarks)

    /** Forgets all of it (the account was deleted, step 18). */
    suspend fun forget()
}
