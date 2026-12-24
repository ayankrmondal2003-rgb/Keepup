package com.ayan.keepup.feature.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.designsystem.component.stoic.ActivityCellData
import com.ayan.keepup.core.designsystem.component.stoic.ChartBarData
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.repository.GoalRepository
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import com.ayan.keepup.domain.usecase.FocusHeatmap
import com.ayan.keepup.domain.usecase.FocusHeatmapCalculator
import com.ayan.keepup.domain.usecase.PeriodTotals
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.ProductivitySummary
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.RecapCalculator
import com.ayan.keepup.domain.usecase.RecapPeriod
import com.ayan.keepup.domain.usecase.WeeklyWrap
import com.ayan.keepup.feature.recap.recapTotal
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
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

/** What the Productivity screen draws, as ready-made strings. */
data class ProductivityUi(
    val range: ProductivityRange,
    /** "May 18–24", "December", "Since Dec 1". */
    val rangeLabel: String,
    val total: String,
    /** "18% more than last week"; null when there is nothing to compare with. */
    val change: String?,
    val bars: List<ChartBarData>,
    val axis: Triple<String, String, String>,
    /** "6" / "Active days", "12" / "Sessions", "6 days" / "Current streak". */
    val metrics: List<Pair<String, String>>,
    /** "Today · 2h 00m". */
    val today: String,
    val goalReached: Boolean,
    /** "Daily goal reached" or "4h 00m to go". */
    val goalText: String,
    /** "Study" to "18h 10m", most first. */
    val categories: List<Pair<String, String>>,
    /** "Best day: Friday · 8h"; null when nothing yet. */
    val bestDay: String?,
    /** Day cells under Activity (null on All time); [activityFirstColumn] places day 1 under its weekday. */
    val activity: List<ActivityCellData>?,
    val activityFirstColumn: Int,
    /** The user's goals for the current week / month / year (T7), whatever range is picked. */
    val goals: List<GoalRowUi> = emptyList(),
    /** "When you focus best" for the picked range (T8); null when it has no focus yet. */
    val heatmap: HeatmapUi? = null,
)

/** The new weekly wrap on Progress (step 19): "Your week in focus" / "12h 30m of focus · see your story cards". */
data class WrapOfferUi(val week: Int, val title: String, val subtitle: String)

/** The weekday × hour grid: 168 levels 0..4 (Monday first) and "Most focus on Mondays · 5–7 pm". */
data class HeatmapUi(val levels: List<Int>, val caption: String)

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
        settings.settings.map { it.dailyGoalMinutes }.distinctUntilChanged(),
        range,
        combine(goals.observeGoals(), freezes.observeFrozenDays(), ::Pair),
    ) { now, list, goalMinutes, range, (goalList, frozen) ->
        val today = now.toLocalDate()
        val summary = calculator.summarize(list, range, today, now.zone, frozen)
        summary.toUi(today, goalMinutes).copy(
            goals = sortedGoals(goalList).map { goalRow(PeriodTotals.progress(it, list, today, now.zone), today) },
            heatmap = FocusHeatmapCalculator.of(list, summary.firstDay, summary.lastDay, now.zone).toUi(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectRange(range: ProductivityRange) {
        savedState[KEY_RANGE] = range.name
    }

    companion object {
        private const val KEY_RANGE = "range"

        fun ProductivitySummary.toUi(today: LocalDate, dailyGoalMinutes: Int): ProductivityUi {
            val top = chartTopHours(bars.maxOfOrNull { it.seconds } ?: 0)
            val bestBar = bars.withIndex().filter { it.value.seconds > 0 }.maxByOrNull { it.value.seconds }?.index
            val goalSeconds = dailyGoalMinutes * 60L
            val reached = todaySeconds >= goalSeconds
            return ProductivityUi(
                range = range,
                rangeLabel = rangeLabel(range, firstDay, lastDay, today),
                total = formatStudyTime(totalSeconds),
                change = changePercent?.let { changeText(it, range) },
                bars = bars.mapIndexed { i, bar ->
                    val label = when (range) {
                        ProductivityRange.WEEK -> weekdayLetter(bar.start.dayOfWeek)
                        // Every 7th day (1, 8, 15, 22, 29) so the numbers don't crowd.
                        ProductivityRange.MONTH -> if (i % 7 == 0) bar.start.dayOfMonth.toString() else null
                        ProductivityRange.ALL_TIME -> monthLabel(bar.start)
                    }
                    ChartBarData(
                        fraction = if (bar.future) 0f else bar.seconds / (top * 3600f),
                        label = label,
                        best = i == bestBar,
                    )
                },
                axis = Triple("${top}h", "${formatHalf(top)}h", "0h"),
                metrics = listOf(
                    activeDays.toString() to "Active days",
                    sessions.toString() to "Sessions",
                    daysText(currentStreak) to "Current streak",
                ),
                today = "Today · ${formatStudyTime(todaySeconds)}",
                goalReached = reached,
                goalText = if (reached) "Daily goal reached" else "${formatStudyTime(goalSeconds - todaySeconds)} to go",
                categories = categories.map { (name, seconds) -> name to formatStudyTime(seconds) },
                bestDay = bestDay?.let { bestDayText(range, it.date, it.seconds) },
                activity = activity?.map { day ->
                    ActivityCellData(
                        label = day.date.dayOfMonth.toString(),
                        level = ProductivityCalculator.activityLevel(day.seconds),
                        isToday = day.isToday,
                        future = day.future,
                    )
                },
                activityFirstColumn = if (range == ProductivityRange.MONTH) firstDay.dayOfWeek.value - 1 else 0,
            )
        }

        /** Null when nothing reaches a minute in any cell (the grid would be blank). */
        fun FocusHeatmap.toUi(): HeatmapUi? {
            val day = bestDay ?: return null
            val hour = bestHour ?: return null
            val max = maxSeconds
            if (max < FocusHeatmapCalculator.MIN_SECONDS) return null
            return HeatmapUi(
                levels = seconds.map { FocusHeatmapCalculator.level(it, max) },
                caption = heatmapCaption(day, hour, bestHours),
            )
        }

        /** Half of the top value for the middle guide: "4", or "2.5" for an odd top. */
        private fun formatHalf(top: Int): String = if (top % 2 == 0) (top / 2).toString() else "${top / 2}.5"
    }
}
