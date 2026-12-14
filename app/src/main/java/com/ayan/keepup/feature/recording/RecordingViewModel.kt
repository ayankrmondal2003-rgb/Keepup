package com.ayan.keepup.feature.recording

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.AmbientPlayer
import com.ayan.keepup.core.util.Haptics
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.data.camera.CameraProblem
import com.ayan.keepup.data.camera.CameraSegmentRecorder
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.usecase.DailyCredit
import com.ayan.keepup.domain.recording.RecordingProblem
import com.ayan.keepup.domain.recording.RecordingState
import com.ayan.keepup.domain.recording.SessionManager
import com.ayan.keepup.domain.recording.StartResult
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** Why recording couldn't begin at all (shown instead of the timer). */
sealed interface SetupProblem {
    data class Camera(val problem: CameraProblem) : SetupProblem
    data class LowStorage(val freeMb: Long) : SetupProblem

    /** The app was closed mid-session; that session was already recovered. */
    data object SessionEnded : SetupProblem
}

/** Today's goal, for the dots under the timer. */
data class GoalProgress(
    /** Credited today by sessions before this one. */
    val earlierTodayMs: Long = 0,
    val goalMs: Long = 6 * 3600_000L,
) {
    /** Today's progress including [currentSessionMs] (0.6 = 60 %). */
    fun progressWith(currentSessionMs: Long): Float = (earlierTodayMs + currentSessionMs) / goalMs.toFloat()
}

/**
 * Connects the recording screen to the [SessionManager]. The screen only shows
 * [engine] and calls these functions; all the recording logic lives in the manager.
 */
@HiltViewModel
class RecordingViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val manager: SessionManager,
    private val camera: CameraSegmentRecorder,
    private val settings: SettingsRepository,
    sessions: SessionRepository,
    private val time: TimeSource,
    haptics: Haptics,
    private val ambientPlayer: AmbientPlayer,
) : ViewModel() {

    val engine: StateFlow<RecordingState> = manager.state

    /**
     * Time already studied today plus the goal. The running session is ACTIVE, so it
     * isn't in this sum; the screen adds the live timer on top.
     */
    val goal: StateFlow<GoalProgress> = run {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate()
        combine(
            // From yesterday: a session that crossed midnight gives part of its time to today.
            sessions.observeSessionsStartedBetween(
                fromMillis = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                toMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                statuses = CountedSessionStatuses,
            ),
            settings.settings,
        ) { recentSessions, userSettings ->
            GoalProgress(
                earlierTodayMs = (DailyCredit.byDay(recentSessions, zone)[today] ?: 0L) * 1000,
                goalMs = userSettings.dailyGoalMinutes * 60_000L,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalProgress())
    }

    /** The "Dim screen" choice from Set the mood. */
    val dimScreen: StateFlow<Boolean> = settings.settings.map { it.dimScreenWhileRecording }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Tapping the sound pill turns the sound off (and on) for this session. */
    private val soundMuted = MutableStateFlow(false)

    /** The background sound picked on Set the mood; null = Silence (no pill). */
    val soundPill: StateFlow<SoundPill?> = combine(settings.settings.map { it.ambientSound }, soundMuted) { sound, muted ->
        if (sound == AmbientSound.Silence) null else SoundPill(sound, muted)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun toggleSound() = soundMuted.update { !it }

    private val _setupProblem = MutableStateFlow<SetupProblem?>(null)
    val setupProblem: StateFlow<SetupProblem?> = _setupProblem.asStateFlow()

    /** True once [begin] has run for this screen, so re-composition doesn't start twice. */
    private var begun = false

    init {
        // The camera can report trouble at any time (e.g. a video call grabs it).
        viewModelScope.launch {
            camera.cameraProblem.filterNotNull().collect { problem ->
                manager.reportCameraProblem(
                    if (problem == CameraProblem.IN_USE) RecordingProblem.CAMERA_IN_USE else RecordingProblem.CAMERA_LOST,
                )
            }
        }
        // A soft vibration when a break starts or ends, or the timer completes the session.
        viewModelScope.launch { manager.cues.collect { haptics.softNudge() } }
        // The background sound plays only while the camera records (see ambientSoundNow).
        viewModelScope.launch {
            combine(manager.state, settings.settings.map { it.ambientSound }, soundMuted, ::ambientSoundNow)
                .distinctUntilChanged()
                .collect { sound -> if (sound == AmbientSound.Silence) ambientPlayer.pause() else ambientPlayer.play(sound) }
        }
    }

    override fun onCleared() {
        ambientPlayer.release()
    }

    fun nowElapsedMs(): Long = time.elapsedRealtimeMs()

    /**
     * Opens the camera for this screen and starts the session. [lifecycleOwner] is
     * the screen's lifecycle: CameraX opens the camera while it's visible.
     */
    fun begin(lifecycleOwner: LifecycleOwner, subject: String, intention: String?, retry: Boolean = false) {
        if (begun && !retry) return
        begun = true
        _setupProblem.value = null
        viewModelScope.launch {
            // A finished session that never reached its recap (e.g. the app was left
            // right after Stop) is kept as it is: its time already counts.
            if (manager.state.value is RecordingState.Finished) manager.handOffFinished()

            val cameraProblem = camera.bind(lifecycleOwner, settings.settings.first().useFrontCamera)
            if (cameraProblem != null) {
                _setupProblem.value = SetupProblem.Camera(cameraProblem)
                return@launch
            }
            if (manager.state.value is RecordingState.Active) return@launch // already running

            // The app was closed while this screen was open and Android brought it
            // back here: that session was recovered on launch, so don't start another.
            if (savedState.get<Boolean>(KEY_STARTED) == true) {
                _setupProblem.value = SetupProblem.SessionEnded
                return@launch
            }
            // The timer picked on Set the mood (saved there as it was chosen).
            val timer = settings.settings.first().timer.toPlan()
            when (val result = manager.start(subject, intention, timer)) {
                is StartResult.Started -> savedState[KEY_STARTED] = true
                is StartResult.AlreadyRunning -> Unit
                is StartResult.LowStorage -> _setupProblem.value = SetupProblem.LowStorage(result.freeBytes / (1024 * 1024))
            }
        }
    }

    fun pause() {
        viewModelScope.launch { manager.pause(PauseReason.USER) }
    }
    fun takeBreak() {
        viewModelScope.launch { manager.pause(PauseReason.BREAK) }
    }
    fun resume() {
        viewModelScope.launch { manager.resume() }
    }
    fun stop() {
        viewModelScope.launch { manager.stop() }
    }

    /** The screen went to the background: close the current segment, offer Resume on return. */
    fun onBackgrounded() {
        viewModelScope.launch { manager.pause(PauseReason.BACKGROUND) }
    }

    /** The screen is visible again (a break that ends from now on carries on by itself). */
    fun onForegrounded() {
        viewModelScope.launch { manager.appVisible() }
    }

    /**
     * The session ended: hand it to the recap screen ([then] gets its id). The
     * engine goes back to idle; the recap saves or discards the session.
     */
    fun openRecap(then: (Long) -> Unit) {
        viewModelScope.launch { manager.handOffFinished()?.let(then) }
    }

    /** Leaving the screen: let go of the camera. */
    fun releaseCamera() = camera.unbind()

    private companion object {
        const val KEY_STARTED = "started"
    }
}
