package com.ayan.keepup.data.repository

import com.ayan.keepup.data.db.ProgressDao
import com.ayan.keepup.data.db.StreakFreezeEntity
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * [StreakFreezeRepository] on the `streak_freezes` table: one row per month (the month is the
 * primary key, so a second freeze in the same month is refused by the database itself).
 */
class RoomStreakFreezeRepository @Inject constructor(private val dao: ProgressDao) : StreakFreezeRepository {

    override fun observeFrozenDays(): Flow<Set<LocalDate>> =
        dao.observeStreakFreezes().map { rows -> rows.map { LocalDate.ofEpochDay(it.epochDay) }.toSet() }

    override suspend fun freeze(day: LocalDate): Boolean =
        dao.insertStreakFreeze(StreakFreezeEntity(month = YearMonth.from(day).toString(), epochDay = day.toEpochDay())) != -1L
}
