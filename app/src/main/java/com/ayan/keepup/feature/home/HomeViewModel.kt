package com.ayan.keepup.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.TodoItem
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.TodoRepository
import com.ayan.keepup.domain.usecase.DailyCredit
import com.ayan.keepup.domain.usecase.StreakCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/** One polaroid in "today's pages". */
data class TodayPage(
    val sessionId: Long,
    val subject: String,
    val creditedSeconds: Long,
    val interrupted: Boolean,
    /** Started on an earlier day and ran past midnight into today ("from last night"). */
    val fromLastNight: Boolean = false,
    /** A frame from the session's video; null until it's made (the polaroid shows the placeholder). */
    val thumbnailPath: String? = null,
)

data class HomeUiState(
    /** "Good afternoon" (the screen adds ", you"). */
    val greeting: String = "",
    /** "Saturday · 12 December". */
    val dateLine: String = "",
    val creditedTodaySeconds: Long = 0,
    val dailyGoalMinutes: Int = UserSettings.DEFAULT_DAILY_GOAL_MINUTES,
    /** 0.76 = 76 % of the daily goal; can go above 1. */
    val goalProgress: Float = 0f,
    val streakDays: Int = 0,
    val pages: List<TodayPage> = emptyList(),
    val todos: List<TodoItem> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    sessionRepository: SessionRepository,
    settingsRepository: SettingsRepository,
    private val todoRepository: TodoRepository,
    private val time: TimeSource,
    private val streakCalculator: StreakCalculator,
) : ViewModel() {

    /** The current time, once a minute, so greeting/date/"today" update by themselves. */
    private val now: Flow<ZonedDateTime> = flow {
        while (true) {
            emit(ZonedDateTime.ofInstant(Instant.ofEpochMilli(time.currentTimeMillis()), ZoneId.systemDefault()))
            delay(60_000)
        }
    }

    /**
     * Sessions from the last [STREAK_LOOKBACK_DAYS] days up to the end of today: enough
     * for both today's pages and the streak. Re-queried when the date changes.
     */
    private val recentSessions: Flow<List<ProductivitySession>> = now
        .map { it.toLocalDate() to it.zone }
        .distinctUntilChanged()
        .flatMapLatest { (today, zone) ->
            sessionRepository.observeSessionsStartedBetween(
                fromMillis = today.minusDays(STREAK_LOOKBACK_DAYS).atStartOfDay(zone).toInstant().toEpochMilli(),
                toMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                statuses = CountedSessionStatuses,
            )
        }

    val uiState: StateFlow<HomeUiState> = combine(
        now,
        recentSessions,
        todoRepository.observeTodos(),
        settingsRepository.settings,
    ) { now, sessions, todos, settings ->
        val today = now.toLocalDate()
        val zone = now.zone
        // A session's time is split across midnight if it ran past it (same rule as the Journal).
        val creditedByDay = DailyCredit.byDay(sessions, zone)
        val creditedToday = creditedByDay[today] ?: 0L

        HomeUiState(
            greeting = greetingFor(now.hour),
            dateLine = now.format(DATE_LINE),
            creditedTodaySeconds = creditedToday,
            dailyGoalMinutes = settings.dailyGoalMinutes,
            goalProgress = creditedToday / (settings.dailyGoalMinutes * 60f),
            streakDays = streakCalculator.currentStreak(creditedByDay, today),
            pages = todayPages(sessions, today, zone),
            todos = todosForToday(todos, startOfTodayMillis = today.atStartOfDay(zone).toInstant().toEpochMilli()),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    // ---- to-do actions ----

    fun setTodoDone(id: Long, done: Boolean) {
        viewModelScope.launch { todoRepository.setDone(id, done) }
    }

    fun addTodo(text: String) {
        viewModelScope.launch { todoRepository.addTodo(text) }
    }

    fun deleteTodo(id: Long) {
        viewModelScope.launch { todoRepository.deleteTodo(id) }
    }

    companion object {
        /** Streaks longer than this are shown as this (about 13 months). */
        const val STREAK_LOOKBACK_DAYS = 400L

        private val DATE_LINE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE · d MMMM", Locale.getDefault())

        fun greetingFor(hour: Int): String = when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..22 -> "Good evening"
            else -> "Up late"
        }

        /**
         * The sticky note shows what's still open, plus what was ticked off today.
         * Items finished on earlier days quietly drop off (they stay in the database).
         */
        /**
         * The polaroids under "today's pages": sessions that started today, plus one that
         * started earlier and ran past midnight into today (marked [TodayPage.fromLastNight]).
         * Oldest first. A polaroid shows the whole session, even the part before midnight.
         */
        fun todayPages(sessions: List<ProductivitySession>, today: LocalDate, zone: ZoneId): List<TodayPage> =
            sessions
                .filter { DailyCredit.split(it, zone).containsKey(today) || it.startDay(zone) == today }
                .sortedBy { it.startTimeMillis }
                .map {
                    TodayPage(
                        it.id, it.subject, it.creditedSeconds, it.wasInterrupted,
                        fromLastNight = it.startDay(zone) < today,
                        thumbnailPath = it.media.thumbnailPath,
                    )
                }

        private fun ProductivitySession.startDay(zone: ZoneId): LocalDate =
            Instant.ofEpochMilli(startTimeMillis).atZone(zone).toLocalDate()

        fun todosForToday(all: List<TodoItem>, startOfTodayMillis: Long): List<TodoItem> =
            all.filter { it.completedAtMillis == null || it.completedAtMillis >= startOfTodayMillis }
    }
}
