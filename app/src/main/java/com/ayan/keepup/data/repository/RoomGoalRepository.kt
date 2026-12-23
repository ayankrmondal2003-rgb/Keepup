package com.ayan.keepup.data.repository

import com.ayan.keepup.data.db.GoalEntity
import com.ayan.keepup.data.db.ProgressDao
import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.repository.GoalRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [GoalRepository] on the `goals` table (period stored by name; a row with an unknown period is skipped). */
class RoomGoalRepository @Inject constructor(private val dao: ProgressDao) : GoalRepository {

    override fun observeGoals(): Flow<List<Goal>> = dao.observeGoals().map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun save(goal: Goal): Long {
        val id = dao.upsertGoal(GoalEntity(goal.id, goal.period.name, goal.category, goal.targetMinutes))
        // @Upsert returns -1 when it updated an existing row.
        return if (goal.id != 0L) goal.id else id
    }

    override suspend fun delete(id: Long) = dao.deleteGoal(id)

    private fun GoalEntity.toDomain(): Goal? {
        val period = GoalPeriod.entries.firstOrNull { it.name == period } ?: return null
        return Goal(id = id, period = period, category = category, targetMinutes = targetMinutes)
    }
}
