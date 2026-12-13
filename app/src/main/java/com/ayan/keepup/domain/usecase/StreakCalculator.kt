package com.ayan.keepup.domain.usecase

import java.time.LocalDate
import javax.inject.Inject

/**
 * The "7-day streak" on Home: how many days in a row the user has studied.
 *
 * - A day counts once it has at least [MIN_SECONDS_FOR_A_DAY] of credited time.
 * - Today not studied *yet* doesn't break the streak: counting then starts from
 *   yesterday, so the morning after a 7-day run still shows "7-day streak".
 * - Any day without study ends it.
 */
class StreakCalculator @Inject constructor() {

    fun currentStreak(creditedSecondsByDay: Map<LocalDate, Long>, today: LocalDate): Int {
        fun studied(day: LocalDate) = (creditedSecondsByDay[day] ?: 0) >= MIN_SECONDS_FOR_A_DAY

        var day = if (studied(today)) today else today.minusDays(1)
        var streak = 0
        while (studied(day)) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    companion object {
        /** A few seconds of camera time shouldn't keep a streak alive. */
        const val MIN_SECONDS_FOR_A_DAY = 60L
    }
}
