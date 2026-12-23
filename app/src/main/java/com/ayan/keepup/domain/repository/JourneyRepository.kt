package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.Journey
import kotlinx.coroutines.flow.Flow

/** The user's journey (Phase 4 T4): one running at a time, set up from Profile or the studio. */
interface JourneyRepository {
    /** The running journey (the newest one not ended), or null. Re-emits when it changes. */
    fun observeCurrent(): Flow<Journey?>

    /** Starts a journey (id 0) or saves changes to it; returns its id. */
    suspend fun save(journey: Journey): Long

    /** Ends the journey: it stays stored, but nothing shows it any more. */
    suspend fun end(id: Long)
}
