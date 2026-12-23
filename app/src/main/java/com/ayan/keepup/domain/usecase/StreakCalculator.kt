package com.ayan.keepup.domain.usecase

import java.time.LocalDate
import javax.inject.Inject

/**
 * The "7-day streak" on Home: how many days in a row the user has studied.
 *
 * - A day counts once it has at least [MIN_SECONDS_FOR_A_DAY] of credited time.
 * - Today not studied *yet* doesn't break the streak: counting then starts from
 *   yesterday, so the morning after a 7-day run still shows "7-day streak".
 * - Any day without study ends it, unless a streak freeze was used on it ([frozen], Phase 4 T7):
 *   a frozen day keeps the streak going but doesn't add to it.
 */
class StreakCalculator @Inject constructor() {

    fun currentStreak(creditedSecondsByDay: Map<LocalDate, Long>, today: LocalDate, frozen: Set<LocalDate> = emptySet()): Int {
        fun studied(day: LocalDate) = (creditedSecondsByDay[day] ?: 0) >= MIN_SECONDS_FOR_A_DAY

        var day = if (studied(today)) today else today.minusDays(1)
        var streak = 0
        while (true) {
            when {
                studied(day) -> streak++
                day in frozen -> Unit // bridges the gap, adds nothing
                else -> return streak
            }
            day = day.minusDays(1)
        }
    }

    /** The longest run of studied days ever (frozen days bridge, as in [currentStreak]). */
    fun longestStreak(creditedSecondsByDay: Map<LocalDate, Long>, frozen: Set<LocalDate> = emptySet()): Int {
        val studiedDays = creditedSecondsByDay.filterValues { it >= MIN_SECONDS_FOR_A_DAY }.keys.sorted()
        var best = 0
        var run = 0
        var last: LocalDate? = null
        for (day in studiedDays) {
            var gapBridged = last != null
            var d = last?.plusDays(1)
            while (gapBridged && d != null && d < day) {
                if (d !in frozen) gapBridged = false
                d = d.plusDays(1)
            }
            run = if (gapBridged) run + 1 else 1
            best = maxOf(best, run)
            last = day
        }
        return best
    }

    /**
     * The day a streak freeze would save now (Phase 4 T7, one a month): yesterday, if it has no
     * study, its month has no freeze yet, and the day before it was studied. Null otherwise.
     */
    fun freezeCandidate(
        creditedSecondsByDay: Map<LocalDate, Long>,
        today: LocalDate,
        frozen: Set<LocalDate>,
    ): LocalDate? {
        val missed = today.minusDays(1)
        fun studied(day: LocalDate) = (creditedSecondsByDay[day] ?: 0) >= MIN_SECONDS_FOR_A_DAY
        if (studied(missed) || missed in frozen) return null
        if (frozen.any { it.year == missed.year && it.month == missed.month }) return null
        return missed.takeIf { studied(missed.minusDays(1)) }
    }

    companion object {
        /** A few seconds of camera time shouldn't keep a streak alive. */
        const val MIN_SECONDS_FOR_A_DAY = 60L
    }
}
