package com.ayan.keepup.feature.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.repository.GoalRepository
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import com.ayan.keepup.domain.usecase.FocusHeatmapCalculator
import com.ayan.keepup.domain.usecase.PeriodTotals
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.RecapCalculator
import com.ayan.keepup.domain.usecase.RecapPeriod
import com.ayan.keepup.domain.usecase.WeeklyWrap
import com.ayan.keepup.feature.recap.recapTotal
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The Progress tab (Figma "05 · Productivity") on real sessions: Week / Month / All time.
 * Updates when sessions or the daily goal change, and when the day changes.
 */
@HiltViewModel
class ProductivityViewModel @Inject constructor(
    sessions: SessionRepository,
    settings: SettingsRepository,
    goals: GoalRepository,
    freezes: StreakFreezeRepository,
    private val time: TimeSource,
    private val calculator: ProductivityCalculator,
    private val savedState: SavedStateHandle,
    recaps: RecapCalculator,
) : ViewModel() {

    /**
     * The new weekly wrap (Sunday 6 pm through Monday, step 19) until it is opened; null otherwise
     * or when that week had no focus. The time is checked once a minute.
     */
    val wrap: StateFlow<WrapOfferUi?> = combine(
        flow {
            while (true) {
                emit(Instant.ofEpochMilli(time.currentTimeMillis()).atZone(ZoneId.systemDefault()).toLocalDateTime())
                delay(60_000)
            }
        }.map(WeeklyWrap::freshWeek).distinctUntilChanged(),
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        settings.settings.map { it.wrapSeenWeek }.distinctUntilChanged(),
    ) { fresh, list, seen ->
        val monday = fresh ?: return@combine null
        val week = GroupWeeks.number(monday)
        if (seen >= week) return@combine null
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate()
        recaps.totals(list, RecapPeriod.Week(monday), today, zone)?.let { totals ->
            WrapOfferUi(week, "Your week in focus", "${recapTotal(totals.totalSeconds)} of focus · see your story cards")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Today's date, checked once a minute so the screen rolls over at midnight. */
    private val today: Flow<ZonedDateTime> = flow {
        while (true) {
            emit(ZonedDateTime.ofInstant(Instant.ofEpochMilli(time.currentTimeMillis()), ZoneId.systemDefault()))
            delay(60_000)
        }
    }.distinctUntilChanged { a, b -> a.toLocalDate() == b.toLocalDate() && a.zone == b.zone }

    private val range = savedState.getStateFlow(KEY_RANGE, ProductivityRange.WEEK.name)
        .map { ProductivityRange.valueOf(it) }

    val state: StateFlow<ProductivityUi?> = combine(
        today,
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        settings.settings.map { ProgressPrefs(it.dailyGoalMinutes, it.displayName, it.timer) }.distinctUntilChanged(),
        range,
        combine(goals.observeGoals(), freezes.observeFrozenDays(), ::Pair),
    ) { now, list, prefs, range, (goalList, frozen) ->
        val today = now.toLocalDate()
        val summary = calculator.summarize(list, range, today, now.zone, frozen)
        summary.toUi(today, prefs).copy(
            goals = sortedGoals(goalList).map { goalRow(PeriodTotals.progress(it, list, today, now.zone), today) },
            heatmap = FocusHeatmapCalculator.of(list, summary.firstDay, summary.lastDay, now.zone).toUi(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectRange(range: ProductivityRange) {
        savedState[KEY_RANGE] = range.name
    }

    companion object {
        private const val KEY_RANGE = "range"
    }
}
