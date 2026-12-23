package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.repository.SessionRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * The words and numbers on a session's sticker (Phase 4 T2): its title, focus time, category,
 * date, the daily streak as of the session's day (so an old session shows the streak it made),
 * its focus line, and the chart stickers' numbers (T5). Null when the session is gone.
 */
class BuildStickerContent @Inject constructor(
    private val sessions: SessionRepository,
    private val streaks: StreakCalculator,
) {
    /** [frozen] = days a streak freeze was used on (T7): they keep the streak going. */
    suspend operator fun invoke(sessionId: Long, zone: ZoneId, frozen: Set<LocalDate> = emptySet()): StickerContent? {
        val session = sessions.getSession(sessionId) ?: return null
        val events = sessions.getEvents(sessionId)
        val day = Instant.ofEpochMilli(session.startTimeMillis).atZone(zone).toLocalDate()
        val history = sessions.getSessionsWithStatus(CountedSessionStatuses)
        val upToThis = history.filter { it.id == session.id || it.startTimeMillis <= session.startTimeMillis }
        val byDay = DailyCredit.byDay(upToThis, zone)
        val spans = FocusLine.spans(session, events)
        return StickerContent(
            title = SessionTitler.title(session, zone),
            focusTime = formatStudyTime(session.creditedSeconds),
            category = session.subject.trim().ifEmpty { "Study" }.replaceFirstChar { it.titlecase(Locale.ENGLISH) },
            dateLabel = DATE.format(Instant.ofEpochMilli(session.startTimeMillis).atZone(zone)),
            streakDays = streaks.currentStreak(byDay, day, frozen),
            spans = spans,
            note = session.note?.trim()?.ifEmpty { null },
            blocks = ChartStickers.sessionBlocks(spans, zone),
            week = ChartStickers.weekBars(upToThis, day, zone),
        )
    }

    private companion object {
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
    }
}
