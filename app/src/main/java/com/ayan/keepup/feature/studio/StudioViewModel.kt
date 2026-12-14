package com.ayan.keepup.feature.studio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Interim Studio tab (R2): every counted session, newest first. R7 turns this into the time-lapse grid. */
@HiltViewModel
class StudioViewModel @Inject constructor(sessions: SessionRepository) : ViewModel() {

    /** null while loading, then the rows (possibly empty). */
    val rows: StateFlow<List<StudioRow>?> =
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses)
            .map { studioRows(it, ZoneId.systemDefault()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
