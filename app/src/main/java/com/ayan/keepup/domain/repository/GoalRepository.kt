package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.Goal
import kotlinx.coroutines.flow.Flow

/** The user's goals (Phase 4 T7): hours a week, month or year, overall or for one category. */
interface GoalRepository {
    /** All goals, oldest first. Re-emits when they change. */
    fun observeGoals(): Flow<List<Goal>>

    /** Adds a goal (id 0) or saves changes to one; returns its id. */
    suspend fun save(goal: Goal): Long

    suspend fun delete(id: Long)
}
