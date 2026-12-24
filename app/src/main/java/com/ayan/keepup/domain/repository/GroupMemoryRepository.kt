package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.AlertMarks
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

    /** Forgets both (the account was deleted, step 18). */
    suspend fun forget()
}
