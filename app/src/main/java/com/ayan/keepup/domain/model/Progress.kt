package com.ayan.keepup.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * A named goal the user is working towards ("JEE prep"), Phase 4 T4.
 * "Day N" = calendar days since [startDate], the start day being Day 1 (owner, 21 Dec 2026).
 */
data class Journey(
    val id: Long = 0,
    val name: String,
    val startDate: LocalDate,
    val examDate: LocalDate? = null,
    val archived: Boolean = false,
) {
    /** "Day 47"; 0 before the journey starts. */
    fun dayNumber(today: LocalDate): Int =
        if (today < startDate) 0 else ChronoUnit.DAYS.between(startDate, today).toInt() + 1

    /** "32 days to go"; 0 on the exam day; null without an exam date or once it has passed. */
    fun daysToExam(today: LocalDate): Int? =
        examDate?.let { ChronoUnit.DAYS.between(today, it).toInt() }?.takeIf { it >= 0 }

    /**
     * What a session on [day] shows of this journey ("Day 47 of JEE prep · 32 days to go"), or
     * null when the day is outside it: before the start, or after the exam.
     */
    fun stampOn(day: LocalDate): JourneyStamp? {
        if (day < startDate) return null
        if (examDate != null && day > examDate) return null
        return JourneyStamp(name, dayNumber(day), daysToExam(day))
    }

    companion object {
        const val MAX_NAME_LENGTH = 30
    }
}

/** A journey as of one session's day (T4): its name, the day number and the days left to the exam. */
data class JourneyStamp(val name: String, val day: Int, val daysToExam: Int? = null) {
    /** "Day 47 of JEE prep". */
    val dayLine: String get() = "Day $day of $name"

    /** "32 days to go", "1 day to go", "Exam day"; null without an exam date. */
    val countdown: String? get() = daysToExam?.let(::countdownText)

    companion object {
        fun countdownText(days: Int): String = when (days) {
            0 -> "Exam day"
            1 -> "1 day to go"
            else -> "$days days to go"
        }
    }
}

enum class GoalPeriod { WEEK, MONTH, YEAR }

/** "20 hours a week", overall ([category] null) or for one category (Phase 4 T7). */
data class Goal(
    val id: Long = 0,
    val period: GoalPeriod,
    val category: String? = null,
    val targetMinutes: Int,
)
