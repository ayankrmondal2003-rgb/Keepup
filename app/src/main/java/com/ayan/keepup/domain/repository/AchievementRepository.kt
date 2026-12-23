package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.Achievement
import kotlinx.coroutines.flow.Flow

/** The earned badges and celebrated records (Phase 4 T6). */
interface AchievementRepository {
    fun observeAll(): Flow<List<Achievement>>

    suspend fun getAll(): List<Achievement>

    /** Stores a badge, keeping the first time it was earned if it is already there. */
    suspend fun addBadge(achievement: Achievement)

    /** Stores a record, replacing an older one with the same key (records can be beaten again). */
    suspend fun putRecord(achievement: Achievement)

    /** Forgets what a discarded session earned, so reaching it again is celebrated again. */
    suspend fun removeFor(sessionId: Long)
}
