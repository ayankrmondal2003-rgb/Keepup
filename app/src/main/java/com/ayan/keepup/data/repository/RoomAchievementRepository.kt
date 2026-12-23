package com.ayan.keepup.data.repository

import com.ayan.keepup.data.db.AchievementEntity
import com.ayan.keepup.data.db.ProgressDao
import com.ayan.keepup.domain.model.Achievement
import com.ayan.keepup.domain.repository.AchievementRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [AchievementRepository] on the `achievements` table. */
class RoomAchievementRepository @Inject constructor(private val dao: ProgressDao) : AchievementRepository {

    override fun observeAll(): Flow<List<Achievement>> = dao.observeAchievements().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getAll(): List<Achievement> = dao.getAchievements().map { it.toDomain() }

    override suspend fun addBadge(achievement: Achievement) {
        dao.insertAchievement(achievement.toEntity())
    }

    override suspend fun putRecord(achievement: Achievement) = dao.upsertAchievement(achievement.toEntity())

    override suspend fun removeFor(sessionId: Long) = dao.deleteAchievementsOf(sessionId)

    private fun AchievementEntity.toDomain() = Achievement(key, earnedAtMillis, sessionId, value)

    private fun Achievement.toEntity() = AchievementEntity(key, earnedAtMillis, sessionId, value)
}
