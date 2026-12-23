package com.ayan.keepup.feature.studio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.MakeTimelapse
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * The Studio tab (R7b): every counted session as a time-lapse card, "This week" then "Earlier".
 * Shows live progress for time-lapses being made (they are only made while Stoic is open).
 */
@HiltViewModel
class StudioViewModel @Inject constructor(
    sessions: SessionRepository,
    timelapses: MakeTimelapse,
    time: TimeSource,
) : ViewModel() {

    private val zone = ZoneId.systemDefault()

    /** Today's date, checked once a minute so "This week" moves on at midnight on Monday. */
    private val today = flow {
        while (true) {
            emit(Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate())
            delay(60_000)
        }
    }.distinctUntilChanged()

    /** null while loading, then the sections (empty list = no sessions yet). */
    val sections: StateFlow<List<StudioSection>?> = combine(
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        timelapses.progress,
        today,
    ) { list, progress, day: LocalDate -> studioSections(list, progress, day, zone) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
