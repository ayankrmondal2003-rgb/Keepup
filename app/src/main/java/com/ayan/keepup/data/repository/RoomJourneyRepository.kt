package com.ayan.keepup.data.repository

import com.ayan.keepup.data.db.JourneyEntity
import com.ayan.keepup.data.db.ProgressDao
import com.ayan.keepup.domain.model.Journey
import com.ayan.keepup.domain.repository.JourneyRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** [JourneyRepository] on the `journeys` table (dates stored as epoch days). */
class RoomJourneyRepository @Inject constructor(private val dao: ProgressDao) : JourneyRepository {

    override fun observeCurrent(): Flow<Journey?> =
        dao.observeActiveJourneys().map { rows -> rows.firstOrNull()?.toDomain() } // newest start first

    override suspend fun save(journey: Journey): Long {
        val row = journey.toEntity()
        return if (journey.id == 0L) dao.insertJourney(row) else row.id.also { dao.updateJourney(row) }
    }

    override suspend fun end(id: Long) {
        val row = dao.observeActiveJourneys().first().firstOrNull { it.id == id } ?: return
        dao.updateJourney(row.copy(archived = true))
    }

    private fun JourneyEntity.toDomain() = Journey(
        id = id,
        name = name,
        startDate = LocalDate.ofEpochDay(startEpochDay),
        examDate = examEpochDay?.let(LocalDate::ofEpochDay),
        archived = archived,
    )

    private fun Journey.toEntity() = JourneyEntity(
        id = id,
        name = name,
        startEpochDay = startDate.toEpochDay(),
        examEpochDay = examDate?.toEpochDay(),
        archived = archived,
    )
}
