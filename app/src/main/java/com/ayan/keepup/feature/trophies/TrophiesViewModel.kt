package com.ayan.keepup.feature.trophies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import com.ayan.keepup.domain.usecase.Trophies
import com.ayan.keepup.domain.usecase.TrophyCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** The trophy case page (Phase 4 T6): badges and personal records, live from the history. */
@HiltViewModel
class TrophiesViewModel @Inject constructor(
    sessions: SessionRepository,
    freezes: StreakFreezeRepository,
    private val trophyCase: TrophyCase,
    private val time: TimeSource,
    @IoDispatcher io: CoroutineDispatcher,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    val state: StateFlow<Trophies?> = combine(
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        freezes.observeFrozenDays(),
    ) { history, frozen ->
        trophyCase.of(history, Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate(), zone, frozen)
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
