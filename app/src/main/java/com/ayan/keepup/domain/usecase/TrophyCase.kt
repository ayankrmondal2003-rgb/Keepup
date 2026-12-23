package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.ProductivitySession
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/** One badge in the trophy case (Phase 4 T6). */
data class Badge(
    val milestone: Milestone,
    /** The ring's text: "1st", "2h", "10h", "7". */
    val badge: String,
    /** "First session", "10 hours", "7-day streak". */
    val name: String,
    /** When it was earned (the start of the session that first reached it); null = not yet. */
    val earnedAtMillis: Long?,
    /** The session that earned it. */
    val sessionId: Long?,
    /** "Dec 13" once earned, else how far along: "24h 10m so far", "Best 3 days". */
    val note: String,
) {
    val earned: Boolean get() = earnedAtMillis != null
}

/** One personal record (Phase 4 T6). */
data class RecordRow(
    val kind: RecordKind,
    /** "Longest session". */
    val name: String,
    /** "2h 40m"; null = not set yet. */
    val value: String?,
    /** "Dec 13", "Week of Dec 7", or "Not set yet". */
    val detail: String,
    /** The session that holds it (longest session, earliest start). */
    val sessionId: Long?,
)

data class Trophies(val badges: List<Badge>, val records: List<RecordRow>) {
    val earnedCount: Int get() = badges.count { it.earned }
    val recordCount: Int get() = records.count { it.value != null }

    /** Earned badges, newest first. */
    val latest: List<Badge> get() = badges.filter { it.earned }.sortedByDescending { it.earnedAtMillis }
}

/**
 * The trophy case (Phase 4 T6), worked out from the history: every badge, earned (with the date of
 * the session that first reached it) or not yet (with how far along it is), and the personal records.
 * Discarding a session takes away what it earned, as it was never there.
 */
class TrophyCase @Inject constructor(
    private val milestones: MilestoneDetector,
    private val records: RecordsCalculator,
    private val streaks: StreakCalculator,
) {
    /** [history] = the counted sessions; [frozen] = days a streak freeze was used on (T7). */
    fun of(history: List<ProductivitySession>, today: LocalDate, zone: ZoneId, frozen: Set<LocalDate> = emptySet()): Trophies {
        val counted = history.filter { it.creditedSeconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
        val reached = milestones.firstReached(counted, zone, frozen)
        val totalSeconds = counted.sumOf { it.creditedSeconds }
        val longestSession = counted.maxOfOrNull { it.creditedSeconds } ?: 0L
        val longestStreak = streaks.longestStreak(DailyCredit.byDay(counted, zone), frozen)

        val badges = ORDER.map { m ->
            val first = reached[m]
            val progress = when (m) {
                Milestone.FIRST_SESSION -> "Record a minute"
                Milestone.FIRST_TWO_HOUR_SESSION -> if (longestSession == 0L) "2h in one go" else "Best ${formatStudyTime(longestSession)}"
                Milestone.HOURS_10, Milestone.HOURS_100, Milestone.HOURS_500 -> "${formatStudyTime(totalSeconds)} so far"
                Milestone.STREAK_7, Milestone.STREAK_30, Milestone.STREAK_100 ->
                    if (longestStreak == 0) "No streak yet" else "Best $longestStreak ${if (longestStreak == 1) "day" else "days"}"
            }
            Badge(
                milestone = m,
                badge = BADGE.getValue(m),
                name = NAME.getValue(m),
                earnedAtMillis = first?.startTimeMillis,
                sessionId = first?.id,
                note = first?.let { date(day(it.startTimeMillis, zone), today) } ?: progress,
            )
        }

        val r = records.records(counted, zone, frozen)
        fun sessionDate(id: Long?) = history.firstOrNull { it.id == id }?.let { date(day(it.startTimeMillis, zone), today) }
        fun row(kind: RecordKind, name: String, value: String?, detail: String?, sessionId: Long? = null) =
            RecordRow(kind, name, value, if (value == null) "Not set yet" else detail.orEmpty(), sessionId?.takeIf { value != null })
        val recordRows = listOf(
            row(RecordKind.LONGEST_SESSION, "Longest session", r.longestSession?.let { formatStudyTime(it.seconds) },
                sessionDate(r.longestSession?.sessionId), r.longestSession?.sessionId),
            row(RecordKind.BEST_DAY, "Best day", r.bestDay?.let { formatStudyTime(it.seconds) }, r.bestDay?.let { date(it.date, today) }),
            row(RecordKind.BEST_WEEK, "Best week", r.bestWeek?.let { formatStudyTime(it.seconds) }, r.bestWeek?.let { "Week of ${date(it.date, today)}" }),
            row(RecordKind.LONGEST_STREAK, "Longest streak", r.longestStreak.takeIf { it > 0 }?.let { "$it ${if (it == 1) "day" else "days"}" },
                "Days of focus in a row"),
            row(RecordKind.EARLIEST_START, "Earliest start", r.earliestStart?.let { clock(it.time) },
                sessionDate(r.earliestStart?.sessionId), r.earliestStart?.sessionId),
            row(RecordKind.MOST_SESSIONS_IN_WEEK, "Most sessions in a week",
                r.mostSessionsInWeek?.let { "${it.count} ${if (it.count == 1) "session" else "sessions"}" },
                r.mostSessionsInWeek?.let { "Week of ${date(it.weekStart, today)}" }),
        )
        return Trophies(badges, recordRows)
    }

    private fun day(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** "Dec 13", or "Dec 13, 2025" in another year. */
    private fun date(day: LocalDate, today: LocalDate) = (if (day.year == today.year) SHORT else LONG).format(day)

    private fun clock(time: LocalTime) = CLOCK.format(time).lowercase(Locale.ENGLISH)

    companion object {
        /** The trophy case's order: firsts, hours, streaks. */
        val ORDER = listOf(
            Milestone.FIRST_SESSION, Milestone.FIRST_TWO_HOUR_SESSION,
            Milestone.HOURS_10, Milestone.HOURS_100, Milestone.HOURS_500,
            Milestone.STREAK_7, Milestone.STREAK_30, Milestone.STREAK_100,
        )
        private val BADGE = mapOf(
            Milestone.FIRST_SESSION to "1st", Milestone.FIRST_TWO_HOUR_SESSION to "2h",
            Milestone.HOURS_10 to "10h", Milestone.HOURS_100 to "100h", Milestone.HOURS_500 to "500h",
            Milestone.STREAK_7 to "7", Milestone.STREAK_30 to "30", Milestone.STREAK_100 to "100",
        )
        private val NAME = mapOf(
            Milestone.FIRST_SESSION to "First session", Milestone.FIRST_TWO_HOUR_SESSION to "2-hour session",
            Milestone.HOURS_10 to "10 hours", Milestone.HOURS_100 to "100 hours", Milestone.HOURS_500 to "500 hours",
            Milestone.STREAK_7 to "7-day streak", Milestone.STREAK_30 to "30-day streak", Milestone.STREAK_100 to "100-day streak",
        )
        private val SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
        private val LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
        private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    }
}
