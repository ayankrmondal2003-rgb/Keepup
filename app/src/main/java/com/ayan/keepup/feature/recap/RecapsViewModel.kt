package com.ayan.keepup.feature.recap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.RecapCalculator
import com.ayan.keepup.domain.usecase.RecapPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** A row of the Recaps page: "December 2026" / "5 sessions · so far" / "2m"; [month] 0 = the whole year (as in `RecapRoute`). */
data class RecapEntryUi(val year: Int, val month: Int, val title: String, val detail: String, val total: String)

/** The Recaps page: this year's Year in Focus on top (from December), then the months, then earlier years. */
data class RecapsUi(
    val year: RecapEntryUi?,
    val months: List<RecapEntryUi>,
    val earlierYears: List<RecapEntryUi>,
) {
    val isEmpty: Boolean get() = year == null && months.isEmpty() && earlierYears.isEmpty()
}

/** The list of recaps (Phase 4 T9), opened from Profile. */
@HiltViewModel
class RecapsViewModel @Inject constructor(
    sessions: SessionRepository,
    calculator: RecapCalculator,
    time: TimeSource,
    @IoDispatcher io: CoroutineDispatcher,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    val state: StateFlow<RecapsUi?> = sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses)
        .map { history ->
            val today = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate()
            val entries = calculator.available(history, today, zone).mapNotNull { period ->
                calculator.totals(history, period, today, zone)?.let { totals ->
                    period to RecapEntryUi(
                        year = period.first.year,
                        month = (period as? RecapPeriod.Month)?.month?.monthValue ?: 0,
                        title = recapTitle(period),
                        detail = recapRowDetail(totals),
                        total = recapTotal(totals.totalSeconds),
                    )
                }
            }
            val years = entries.filter { it.first is RecapPeriod.Year }.map { it.second }
            RecapsUi(
                year = years.firstOrNull { it.year == today.year },
                months = entries.filter { it.first is RecapPeriod.Month }.map { it.second },
                earlierYears = years.filter { it.year != today.year },
            )
        }
        .flowOn(io)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
