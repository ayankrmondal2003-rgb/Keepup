package com.ayan.keepup.domain.usecase

import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** Yesterday can still be saved with its month's streak freeze, keeping a [streak]-day streak. */
data class FreezeOffer(val day: LocalDate, val streak: Int)

/** Everything Profile's streak card shows (Phase 4 T7): the daily and weekly streaks and the freeze. */
data class StreakStatus(
    /** The daily streak, frozen days bridging. */
    val days: Int,
    /** Today already has a minute of focus. */
    val studiedToday: Boolean,
    /** Weeks in a row that met the weekly target ([WeeklyStreak.current]). */
    val weeks: Int,
    val daysThisWeek: Int,
    val weeklyTarget: Int,
    /** How many more focus days this week can still get (today included while it has none). */
    val daysStillPossible: Int,
    /** Null unless a freeze would save a streak of at least [StreakStatusCalculator.MIN_STREAK_TO_SAVE] days. */
    val freezeOffer: FreezeOffer?,
    /** The day this month's freeze was used on; null = still free. */
    val freezeUsedThisMonth: LocalDate?,
)

class StreakStatusCalculator @Inject constructor(private val streaks: StreakCalculator) {

    fun of(creditedSecondsByDay: Map<LocalDate, Long>, today: LocalDate, frozen: Set<LocalDate>, weeklyTarget: Int): StreakStatus {
        val studiedToday = (creditedSecondsByDay[today] ?: 0) >= StreakCalculator.MIN_SECONDS_FOR_A_DAY
        val days = streaks.currentStreak(creditedSecondsByDay, today, frozen)
        val offer = streaks.freezeCandidate(creditedSecondsByDay, today, frozen)?.let { day ->
            val saved = streaks.currentStreak(creditedSecondsByDay, today, frozen + day)
            FreezeOffer(day, saved).takeIf { saved >= MIN_STREAK_TO_SAVE && saved > days }
        }
        // Monday = 1 … Sunday = 7: from today to Sunday, less today once it already counts.
        val daysLeftInWeek = 8 - today.dayOfWeek.value
        val month = YearMonth.from(today)
        return StreakStatus(
            days = days,
            studiedToday = studiedToday,
            weeks = WeeklyStreak.current(creditedSecondsByDay, today, weeklyTarget),
            daysThisWeek = WeeklyStreak.daysThisWeek(creditedSecondsByDay, today),
            weeklyTarget = weeklyTarget,
            daysStillPossible = daysLeftInWeek - if (studiedToday) 1 else 0,
            freezeOffer = offer,
            freezeUsedThisMonth = frozen.filter { YearMonth.from(it) == month }.maxOrNull(),
        )
    }

    companion object {
        /** A freeze is offered only for a streak worth saving: one day alone is not. */
        const val MIN_STREAK_TO_SAVE = 2
    }
}
