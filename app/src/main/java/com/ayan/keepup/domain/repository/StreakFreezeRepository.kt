package com.ayan.keepup.domain.repository

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/**
 * Streak freezes (Phase 4 T7): one a month, used on a missed day so the daily streak keeps going.
 * A frozen day bridges the gap but adds nothing to the streak ([com.ayan.keepup.domain.usecase.StreakCalculator]).
 */
interface StreakFreezeRepository {
    /** Every day a freeze was used on. Re-emits when one is used. */
    fun observeFrozenDays(): Flow<Set<LocalDate>>

    /** Uses [day]'s month's freeze on it; false when that month's freeze is already used. */
    suspend fun freeze(day: LocalDate): Boolean
}
