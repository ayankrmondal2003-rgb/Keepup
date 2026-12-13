package com.ayan.keepup.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.StorageUsage
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.CleanUpRecordings
import com.ayan.keepup.domain.usecase.CleanupResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val keep: KeepFullRecordings = KeepFullRecordings.DEFAULT,
    /** Null until it has been measured (a moment after opening). */
    val usage: StorageUsage? = null,
    /** Old sessions that keep their full video because their time-lapse isn't made yet. */
    val waitingForTimelapse: Int = 0,
    val cleaning: Boolean = false,
    /** The last cleanup started from this screen, if any. */
    val lastCleanup: CleanupResult? = null,
)

/** Settings (opened from the Journal gear): how long full recordings stay, and storage. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val files: RecordingFiles,
    private val cleanUp: CleanUpRecordings,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    private val local = MutableStateFlow(SettingsUiState())

    val state: StateFlow<SettingsUiState> = combine(settings.settings, local) { s, l -> l.copy(keep = s.keepFullRecordings) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    init {
        viewModelScope.launch { measure() }
    }

    /** A new choice applies straight away: older full videos are removed now. */
    fun pickKeep(keep: KeepFullRecordings) {
        viewModelScope.launch {
            settings.setKeepFullRecordings(keep)
            runCleanup()
        }
    }

    fun cleanUpNow() {
        viewModelScope.launch { runCleanup() }
    }

    private suspend fun runCleanup() {
        if (local.value.cleaning) return
        local.value = local.value.copy(cleaning = true)
        val result = withContext(io) { cleanUp() }
        local.value = local.value.copy(cleaning = false, lastCleanup = result)
        measure()
    }

    private suspend fun measure() {
        val (usage, waiting) = withContext(io) { files.storageUsage() to cleanUp.waitingForTimelapse() }
        local.value = local.value.copy(usage = usage, waitingForTimelapse = waiting)
    }
}
