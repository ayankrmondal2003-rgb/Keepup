package com.ayan.keepup.feature.setup

import androidx.camera.core.Preview
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.BuildConfig
import com.ayan.keepup.data.camera.CameraLenses
import com.ayan.keepup.data.camera.CameraPreviewBinder
import com.ayan.keepup.data.camera.CameraProblem
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Everything the "Set the mood" screen shows. */
data class SetupUiState(
    val subjects: List<String> = emptyList(),
    val selectedSubject: String? = null,
    /** The chosen timer and its minutes (remembered for next time). */
    val timer: TimerSettings = TimerSettings(),
    val sound: AmbientSound = AmbientSound.Silence,
    val hushNotifications: Boolean = false,
    val lockPhone: Boolean = false,
    val dimScreen: Boolean = true,
    val useFrontCamera: Boolean = false,
    val canSwitchCamera: Boolean = false,
    val cameraProblem: CameraProblem? = null,
)

/** What Begin hands to the recording screen. */
data class SessionStartRequest(val subject: String, val intention: String?)

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    sessionRepository: SessionRepository,
    private val camera: CameraPreviewBinder,
) : ViewModel() {

    /** Choices made on this screen that aren't saved anywhere yet. */
    private data class ScreenChoices(
        val selectedSubject: String? = null,
        val addedSubjects: List<String> = emptyList(),
        val hush: Boolean = false,
        val lock: Boolean = false,
        val lenses: CameraLenses? = null,
        val cameraProblem: CameraProblem? = null,
    )

    private val choices = MutableStateFlow(ScreenChoices())

    /**
     * The intention typed into the polaroid caption. A TextFieldState is Compose's
     * editable-text holder; keeping it here means it survives screen rotation.
     */
    val intention = TextFieldState()

    /** Limits what can be typed into [intention]. */
    val intentionInputLimit = InputTransformation.maxLengthTrim(MAX_INTENTION_LENGTH)

    val uiState: StateFlow<SetupUiState> = combine(
        settingsRepository.settings,
        sessionRepository.observeRecentSubjects(limit = MAX_SUBJECTS),
        choices,
    ) { settings, recent, c ->
        val subjects = subjectChoices(recent = recent, lastSubject = settings.lastSubject, added = c.addedSubjects)
        SetupUiState(
            subjects = subjects,
            selectedSubject = c.selectedSubject ?: settings.lastSubject?.takeIf { it in subjects } ?: subjects.firstOrNull(),
            timer = settings.timer,
            sound = settings.ambientSound,
            hushNotifications = c.hush,
            lockPhone = c.lock,
            dimScreen = settings.dimScreenWhileRecording,
            useFrontCamera = settings.useFrontCamera,
            canSwitchCamera = c.lenses?.canSwitch == true,
            cameraProblem = c.cameraProblem,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetupUiState())

    // ---- user actions ----

    fun selectSubject(subject: String) = choices.update { it.copy(selectedSubject = subject) }

    fun addSubject(text: String) {
        val subject = cleanSubject(text) ?: return
        choices.update {
            it.copy(
                addedSubjects = listOf(subject) + it.addedSubjects.filterNot { s -> s.equals(subject, ignoreCase = true) },
                selectedSubject = subject,
            )
        }
    }

    // The timer is saved as soon as it's picked, so it's remembered next time and the
    // recording screen reads it from the settings when the session starts.
    fun selectTimer(mode: TimerMode) = updateTimer { it.copy(mode = mode) }

    /** Tapping a number in the timer line steps it to the next choice. */
    fun cycleTimerValue(field: TimerField) = updateTimer { t ->
        when (field) {
            TimerField.COUNTDOWN -> t.copy(countdownMinutes = TimerSettings.next(withTestMinute(TimerSettings.COUNTDOWN_CHOICES), t.countdownMinutes))
            TimerField.FOCUS -> t.copy(focusMinutes = TimerSettings.next(withTestMinute(TimerSettings.FOCUS_CHOICES), t.focusMinutes))
            TimerField.REST -> t.copy(restMinutes = TimerSettings.next(withTestMinute(TimerSettings.REST_CHOICES), t.restMinutes))
            TimerField.ROUNDS -> t.copy(rounds = TimerSettings.next(TimerSettings.ROUND_CHOICES, t.rounds))
        }
    }

    /** Debug builds only: a 1-minute choice first, so timers can be tried on the phone quickly. */
    private fun withTestMinute(choices: List<Int>) = if (BuildConfig.DEBUG) listOf(1) + choices else choices

    private fun updateTimer(change: (TimerSettings) -> TimerSettings) {
        viewModelScope.launch { settingsRepository.setTimer(change(uiState.value.timer)) }
    }

    /** Saved at once, like the timer: the recording screen plays it from the settings. */
    fun selectSound(sound: AmbientSound) {
        viewModelScope.launch { settingsRepository.setAmbientSound(sound) }
    }
    fun toggleHush() = choices.update { it.copy(hush = !it.hush) }
    fun toggleLock() = choices.update { it.copy(lock = !it.lock) }

    fun toggleDimScreen() {
        viewModelScope.launch { settingsRepository.setDimScreenWhileRecording(!uiState.value.dimScreen) }
    }

    fun switchCamera() {
        viewModelScope.launch { settingsRepository.setUseFrontCamera(!uiState.value.useFrontCamera) }
    }

    /** Remembers the subject for next time and returns what the recording screen needs. */
    fun begin(): SessionStartRequest? {
        val state = uiState.value
        val subject = state.selectedSubject ?: return null
        viewModelScope.launch { settingsRepository.setLastSubject(subject) }
        return SessionStartRequest(subject = subject, intention = intention.text.toString().trim().ifEmpty { null })
    }

    // ---- camera (the screen supplies its lifecycle and the PreviewView's surface) ----

    suspend fun bindCamera(lifecycleOwner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider, useFront: Boolean) {
        if (choices.value.lenses == null) {
            val lenses = camera.lenses()
            choices.update { it.copy(lenses = lenses) }
        }
        camera.bindPreview(lifecycleOwner, surfaceProvider, useFront) { problem ->
            choices.update { it.copy(cameraProblem = problem) }
        }
    }

    fun releaseCamera() = camera.unbindPreview()

    companion object {
        const val MAX_SUBJECTS = 8
        /** Below this many subjects of their own, the defaults are offered too. */
        const val MIN_OWN_SUBJECTS = 3
        const val MAX_SUBJECT_LENGTH = 24
        const val MAX_INTENTION_LENGTH = 80

        /** Shown until the user has sessions of their own (matches the Journal mockup's subjects). */
        val DEFAULT_SUBJECTS = listOf("chemistry", "coding", "reading")

        /**
         * The subject chips: ones added just now first, then the last-used one, then
         * the rest of the history; each only once (ignoring case). Until the user has
         * a few subjects of their own, [DEFAULT_SUBJECTS] fill the row up.
         */
        fun subjectChoices(recent: List<String>, lastSubject: String?, added: List<String>): List<String> {
            val history = (listOfNotNull(lastSubject) + recent).distinctBy { it.lowercase() }
            val suggestions = if (history.size < MIN_OWN_SUBJECTS) DEFAULT_SUBJECTS else emptyList()
            return (added + history + suggestions)
                .distinctBy { it.lowercase() }
                .take(MAX_SUBJECTS)
        }

        /** Trims, collapses spaces, limits length; null if nothing is left. */
        fun cleanSubject(text: String): String? =
            text.trim().replace(Regex("\\s+"), " ").take(MAX_SUBJECT_LENGTH).trim().ifEmpty { null }
    }
}
