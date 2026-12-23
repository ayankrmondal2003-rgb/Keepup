package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.ProductivitySession
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * The milestones and new records one session reached (Phase 4 T4), for the studio's milestone
 * card and the Milestone sticker. Worked out from the sessions before it, so an old session keeps
 * what it earned at the time ("Longest session yet" stays true of that day) and each milestone
 * belongs to exactly one session. Milestones come first, biggest first, then records.
 */
class SessionMilestones @Inject constructor(
    private val milestones: MilestoneDetector,
    private val records: RecordsCalculator,
    private val streaks: StreakCalculator,
) {
    /**
     * [history] = the counted sessions (any order; [session] may or may not be in it); [frozen] = days a
     * streak freeze was used on (T7).
     */
    fun of(session: ProductivitySession, history: List<ProductivitySession>, zone: ZoneId, frozen: Set<LocalDate> = emptySet()): List<MilestoneCard> {
        if (session.creditedSeconds < StreakCalculator.MIN_SECONDS_FOR_A_DAY) return emptyList()
        val before = history.filter { it.id != session.id && it.startedBefore(session) }
        val after = before + session
        val reached = milestones.reached(after, zone, frozen) - milestones.reached(before, zone, frozen)
        val old = records.records(before, zone, frozen)
        val new = records.records(after, zone, frozen)
        val beaten = records.newRecords(old, new).filter { kind ->
            when (kind) {
                // The first 2-hour session is the longest one anyway: one card says it.
                RecordKind.LONGEST_SESSION -> Milestone.FIRST_TWO_HOUR_SESSION !in reached
                // Only when another day/week takes the record, not for every later session of it, and
                // only when other sessions add up to it (a day of one session is its longest-session card).
                RecordKind.BEST_DAY -> old.bestDay?.date != new.bestDay?.date && (new.bestDay?.seconds ?: 0) > session.creditedSeconds
                RecordKind.BEST_WEEK -> old.bestWeek?.date != new.bestWeek?.date && (new.bestWeek?.seconds ?: 0) > session.creditedSeconds
                RecordKind.MOST_SESSIONS_IN_WEEK -> old.mostSessionsInWeek?.weekStart != new.mostSessionsInWeek?.weekStart
                RecordKind.LONGEST_STREAK -> reached.none { it in STREAKS } && passesAnOlderStreak(before, session, zone, frozen)
                RecordKind.EARLIEST_START -> true
            }
        }
        val counted = after.filter { it.creditedSeconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }
        return MILESTONE_ORDER.filter { it in reached }.map { milestoneCard(it, session, counted, zone) } +
            beaten.map { recordCard(it, old, new) }
    }

    private fun milestoneCard(m: Milestone, session: ProductivitySession, counted: List<ProductivitySession>, zone: ZoneId): MilestoneCard {
        val focus = formatStudyTime(session.creditedSeconds)
        fun hours(n: Int) = MilestoneCard(
            m.key, MilestoneCard.Kind.MILESTONE, "${n}h", "$n hours of focus",
            "Across ${counted.size} sessions since ${dateLabel(day(counted.minOf { it.startTimeMillis }, zone), day(session.startTimeMillis, zone))}",
        )
        fun streak(n: Int) = MilestoneCard(m.key, MilestoneCard.Kind.MILESTONE, "$n", "$n-day streak", "$n days of focus in a row")
        return when (m) {
            Milestone.FIRST_SESSION -> MilestoneCard(m.key, MilestoneCard.Kind.MILESTONE, "1st", "Your first session", "Day one · $focus of focus")
            Milestone.FIRST_TWO_HOUR_SESSION -> MilestoneCard(m.key, MilestoneCard.Kind.MILESTONE, "2h", "First 2-hour session", "$focus of focus in one session")
            Milestone.HOURS_10 -> hours(10)
            Milestone.HOURS_100 -> hours(100)
            Milestone.HOURS_500 -> hours(500)
            Milestone.STREAK_7 -> streak(7)
            Milestone.STREAK_30 -> streak(30)
            Milestone.STREAK_100 -> streak(100)
        }
    }

    private fun recordCard(kind: RecordKind, old: Records, new: Records): MilestoneCard {
        val value = when (kind) {
            RecordKind.LONGEST_SESSION -> new.longestSession?.seconds
            RecordKind.BEST_DAY -> new.bestDay?.seconds
            RecordKind.BEST_WEEK -> new.bestWeek?.seconds
            RecordKind.LONGEST_STREAK -> new.longestStreak.toLong()
            RecordKind.EARLIEST_START -> new.earliestStart?.time?.toSecondOfDay()?.toLong()
            RecordKind.MOST_SESSIONS_IN_WEEK -> new.mostSessionsInWeek?.count?.toLong()
        } ?: 0L
        fun card(title: String, detail: String) = MilestoneCard(kind.key, MilestoneCard.Kind.RECORD, "", title, detail, value)
        fun time(seconds: Long?) = formatStudyTime(seconds ?: 0)
        return when (kind) {
            RecordKind.LONGEST_SESSION ->
                card("Longest session yet", "${time(new.longestSession?.seconds)} · up from ${time(old.longestSession?.seconds)}")
            RecordKind.BEST_DAY -> card("Best day yet", "${time(new.bestDay?.seconds)} · up from ${time(old.bestDay?.seconds)}")
            RecordKind.BEST_WEEK -> card("Best week yet", "${time(new.bestWeek?.seconds)} · up from ${time(old.bestWeek?.seconds)}")
            RecordKind.LONGEST_STREAK -> card("Longest streak yet", "${new.longestStreak} days in a row · up from ${old.longestStreak}")
            RecordKind.EARLIEST_START ->
                card("Earliest start yet", "Started at ${clock(new.earliestStart?.time)} · before ${clock(old.earliestStart?.time)}")
            RecordKind.MOST_SESSIONS_IN_WEEK ->
                card("Most sessions in a week", "${new.mostSessionsInWeek?.count} sessions · up from ${old.mostSessionsInWeek?.count}")
        }
    }

    /**
     * Whether the streak running into [session]'s day only now passes the longest earlier streak, so
     * "Longest streak yet" shows once, not on every later day of the same streak.
     */
    private fun passesAnOlderStreak(before: List<ProductivitySession>, session: ProductivitySession, zone: ZoneId, frozen: Set<LocalDate>): Boolean {
        val byDay = DailyCredit.byDay(before.filter { it.creditedSeconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY }, zone)
        val day = day(session.startTimeMillis, zone)
        val running = streaks.currentStreak(byDay, day, frozen)
        val studiedToday = (byDay[day] ?: 0) >= StreakCalculator.MIN_SECONDS_FOR_A_DAY
        val runningStart = (if (studiedToday) day else day.minusDays(1)).minusDays((running - 1).coerceAtLeast(0).toLong())
        val earlier = streaks.longestStreak(if (running == 0) byDay else byDay.filterKeys { it < runningStart }, frozen)
        return running <= earlier
    }

    /** Earlier start first; the same start (seeded data) by id. */
    private fun ProductivitySession.startedBefore(other: ProductivitySession) =
        startTimeMillis < other.startTimeMillis || (startTimeMillis == other.startTimeMillis && id < other.id)

    private fun day(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** "Dec 13", or "Dec 13, 2025" from another year than [now]. */
    private fun dateLabel(day: LocalDate, now: LocalDate) = (if (day.year == now.year) SHORT_DATE else LONG_DATE).format(day)

    /** "5:12 am". */
    private fun clock(time: LocalTime?) = time?.let { CLOCK.format(it).lowercase(Locale.ENGLISH) } ?: "–"

    private companion object {
        /** Biggest first: the card and the sticker lead with the rarest one. */
        val MILESTONE_ORDER = listOf(
            Milestone.HOURS_500, Milestone.HOURS_100, Milestone.STREAK_100, Milestone.STREAK_30,
            Milestone.HOURS_10, Milestone.STREAK_7, Milestone.FIRST_TWO_HOUR_SESSION, Milestone.FIRST_SESSION,
        )
        val STREAKS = setOf(Milestone.STREAK_7, Milestone.STREAK_30, Milestone.STREAK_100)
        val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
        val LONG_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
        val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    }
}
