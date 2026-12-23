package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Badges and milestones (Phase 4 T4/T6). [key] is stored in the achievements table. */
enum class Milestone(val key: String) {
    FIRST_SESSION("first_session"),
    FIRST_TWO_HOUR_SESSION("first_2h_session"),
    HOURS_10("hours_10"),
    HOURS_100("hours_100"),
    HOURS_500("hours_500"),
    STREAK_7("streak_7"),
    STREAK_30("streak_30"),
    STREAK_100("streak_100"),
}

/**
 * Which milestones the history has reached, and which session first reached each. What a new
 * session reaches is celebrated once and stored in the achievements table (T6).
 */
class MilestoneDetector @Inject constructor(private val streaks: StreakCalculator) {

    fun reached(sessions: List<ProductivitySession>, zone: ZoneId, frozen: Set<LocalDate> = emptySet()): Set<Milestone> {
        val counted = sessions.filter { it.creditedSeconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
        if (counted.isEmpty()) return emptySet()
        val hours = counted.sumOf { it.creditedSeconds } / 3600
        val longest = streaks.longestStreak(DailyCredit.byDay(counted, zone), frozen)
        return buildSet {
            add(Milestone.FIRST_SESSION)
            if (counted.any { it.creditedSeconds >= 2 * 3600 }) add(Milestone.FIRST_TWO_HOUR_SESSION)
            if (hours >= 10) add(Milestone.HOURS_10)
            if (hours >= 100) add(Milestone.HOURS_100)
            if (hours >= 500) add(Milestone.HOURS_500)
            if (longest >= 7) add(Milestone.STREAK_7)
            if (longest >= 30) add(Milestone.STREAK_30)
            if (longest >= 100) add(Milestone.STREAK_100)
        }
    }

    /**
     * The session that first reached each milestone (T6's trophy case): walks the history oldest
     * first, adding one session at a time. Milestones not reached are left out.
     */
    fun firstReached(sessions: List<ProductivitySession>, zone: ZoneId, frozen: Set<LocalDate> = emptySet()): Map<Milestone, ProductivitySession> {
        val counted = sessions.filter { it.creditedSeconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
            .sortedWith(compareBy({ it.startTimeMillis }, { it.id }))
        val result = linkedMapOf<Milestone, ProductivitySession>()
        val byDay = mutableMapOf<LocalDate, Long>()
        var seconds = 0L
        for (session in counted) {
            seconds += session.creditedSeconds
            DailyCredit.split(session, zone).forEach { (day, s) -> byDay.merge(day, s, Long::plus) }
            fun mark(milestone: Milestone, reached: Boolean) {
                if (reached && milestone !in result) result[milestone] = session
            }
            val hours = seconds / 3600
            mark(Milestone.FIRST_SESSION, true)
            mark(Milestone.FIRST_TWO_HOUR_SESSION, session.creditedSeconds >= 2 * 3600)
            mark(Milestone.HOURS_10, hours >= 10)
            mark(Milestone.HOURS_100, hours >= 100)
            mark(Milestone.HOURS_500, hours >= 500)
            if (Milestone.STREAK_100 !in result) {
                val longest = streaks.longestStreak(byDay, frozen)
                mark(Milestone.STREAK_7, longest >= 7)
                mark(Milestone.STREAK_30, longest >= 30)
                mark(Milestone.STREAK_100, longest >= 100)
            }
        }
        return result
    }

    /** Reached but not yet celebrated ([celebratedKeys] = keys in the achievements table). */
    fun newlyReached(sessions: List<ProductivitySession>, zone: ZoneId, celebratedKeys: Set<String>, frozen: Set<LocalDate> = emptySet()) =
        reached(sessions, zone, frozen).filter { it.key !in celebratedKeys }
}
