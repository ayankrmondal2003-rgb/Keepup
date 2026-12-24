package com.ayan.keepup.feature.recap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.RecapCalculator
import com.ayan.keepup.domain.usecase.RecapPeriod
import com.ayan.keepup.domain.usecase.WeeklyWrap
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * A row of the Recaps page: "December 2026" / "5 sessions · so far" / "2m". [month] 0 = the whole
 * year and [week] a week's Monday (yyyymmdd; 0 = not a week), as in `RecapRoute`.
 */
data class RecapEntryUi(val year: Int, val month: Int, val title: String, val detail: String, val total: String, val week: Int = 0)

/**
 * The Recaps page: the new weekly wrap on top (from Sunday 6 pm through Monday, step 19), this year's
 * Year in Focus (from December), then the weeks, the months and earlier years.
 */
data class RecapsUi(
    val year: RecapEntryUi?,
    val months: List<RecapEntryUi>,
    val earlierYears: List<RecapEntryUi>,
    val freshWeek: RecapEntryUi? = null,
    val weeks: List<RecapEntryUi> = emptyList(),
) {
    val isEmpty: Boolean get() = year == null && months.isEmpty() && earlierYears.isEmpty() && freshWeek == null && weeks.isEmpty()
}

/** The list of recaps (Phase 4 T9, weeks since Part C step 19), opened from Profile. */
@HiltViewModel
class RecapsViewModel @Inject constructor(
    sessions: SessionRepository,
    calculator: RecapCalculator,
    time: TimeSource,
    @IoDispatcher io: CoroutineDispatcher,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    /** The time, checked once a minute: this week's wrap appears at 6 pm on Sunday. */
    private val now = flow {
        while (true) {
            emit(Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDateTime().withSecond(0).withNano(0))
            delay(60_000)
        }
    }.distinctUntilChanged { a, b -> a.toLocalDate() == b.toLocalDate() && (a.hour >= WeeklyWrap.OPEN_HOUR) == (b.hour >= WeeklyWrap.OPEN_HOUR) }

    val state: StateFlow<RecapsUi?> = combine(sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses), now) { history, now ->
        val today = now.toLocalDate()
        fun entry(period: RecapPeriod) = calculator.totals(history, period, today, zone)?.let { totals ->
            period to RecapEntryUi(
                year = period.first.year,
                month = (period as? RecapPeriod.Month)?.month?.monthValue ?: 0,
                title = recapTitle(period),
                detail = recapRowDetail(totals),
                total = recapTotal(totals.totalSeconds),
                week = (period as? RecapPeriod.Week)?.let { GroupWeeks.number(it.monday) } ?: 0,
            )
        }
        val entries = calculator.available(history, today, zone).mapNotNull(::entry)
        val years = entries.filter { it.first is RecapPeriod.Year }.map { it.second }
        val fresh = WeeklyWrap.freshWeek(now)
        val weeks = WeeklyWrap.listedWeeks(now).mapNotNull { entry(RecapPeriod.Week(it))?.second }
        val freshEntry = fresh?.let { monday -> weeks.firstOrNull { it.week == GroupWeeks.number(monday) } }
        RecapsUi(
            year = years.firstOrNull { it.year == today.year },
            months = entries.filter { it.first is RecapPeriod.Month }.map { it.second },
            earlierYears = years.filter { it.year != today.year },
            freshWeek = freshEntry,
            weeks = weeks - listOfNotNull(freshEntry).toSet(),
        )
    }
        .flowOn(io)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
