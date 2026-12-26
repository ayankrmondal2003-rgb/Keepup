package com.ayan.keepup.feature.record

import androidx.camera.core.Preview
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.BuildConfig
import com.ayan.keepup.core.util.AmbientPlayer
import com.ayan.keepup.core.util.DoNotDisturb
import com.ayan.keepup.core.util.Haptics
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.data.camera.CameraLenses
import com.ayan.keepup.data.camera.CameraProblem
import com.ayan.keepup.data.camera.CameraSegmentRecorder
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.recording.PauseReason
import com.ayan.keepup.domain.recording.RecordingProblem
import com.ayan.keepup.domain.recording.RecordingState
import com.ayan.keepup.domain.recording.SessionManager
import com.ayan.keepup.domain.recording.StartResult
import com.ayan.keepup.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import android.util.Log
import javax.inject.Inject
import com.ayan.keepup.domain.model.VideoQuality

/**
 * What a session would record at: the stored choice, but 1080p only when the picked camera can
 * ([lenses] unknown yet = 720p, as before).
 */
fun qualityInUse(chosen: VideoQuality, lenses: CameraLenses?, front: Boolean): VideoQuality =
    if (chosen == VideoQuality.FHD && lenses?.fhd(front) == true) VideoQuality.FHD else VideoQuality.HD

/**
 * The quality to record at when Start is tapped: [wanted] (what the screen shows) once the camera is
 * bound at it, waiting up to [waitMs] for a re-bind on its way; else whatever the camera is bound at,
 * so a session never asks for a quality the camera isn't set up for (720p when it isn't bound at all).
 */
suspend fun awaitBoundQuality(wanted: VideoQuality, bound: StateFlow<VideoQuality?>, waitMs: Long): VideoQuality =
    if (bound.value == wanted) wanted
    else withTimeoutOrNull(waitMs) { bound.first { it == wanted } } ?: bound.value ?: VideoQuality.HD

/** Why the Record screen can't show the camera or start, explained on the screen. */
sealed interface StartProblem {
    data class Camera(val problem: CameraProblem) : StartProblem
    /** [forFhd]: there would be room in 720p, just not in 1080p. */
    data class LowStorage(val freeMb: Long, val forFhd: Boolean = false) : StartProblem

    /** The app was closed during the session and Android reopened this screen. */
    data object SessionEnded : StartProblem
}

/**
 * The Record screen (Figma's "02 · Record" frames): the live camera, Start, then the
 * session with Pause/Resume and Stop, and the preferences sheet. The screen only shows
 * this state and calls these functions; the recording logic lives in [SessionManager].
 */
@HiltViewModel
class RecordViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val manager: SessionManager,
    private val camera: CameraSegmentRecorder,
    private val settings: SettingsRepository,
    private val time: TimeSource,
    haptics: Haptics,
    private val ambientPlayer: AmbientPlayer,
    private val doNotDisturb: DoNotDisturb,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    val engine: StateFlow<RecordingState> = manager.state

    val userSettings: StateFlow<UserSettings> =
        settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    private val _lenses = MutableStateFlow<CameraLenses?>(null)
    val lenses: StateFlow<CameraLenses?> = _lenses.asStateFlow()

    private val _startProblem = MutableStateFlow<StartProblem?>(null)
    val startProblem: StateFlow<StartProblem?> = _startProblem.asStateFlow()

    /** Tapping the sound pill turns the sound off (and on) for this session. */
    private val _soundMuted = MutableStateFlow(false)
    val soundMuted: StateFlow<Boolean> = _soundMuted.asStateFlow()

    /** True between tapping Start and the engine answering (so a double tap starts once). */
    private var starting = false

    /** The Do Not Disturb row: on only when wanted and allowed (A3). */
    val doNotDisturbUi: StateFlow<DoNotDisturbRowUi> =
        combine(settings.settings.map { it.doNotDisturb }, doNotDisturb.accessGranted) { wanted, granted ->
            doNotDisturbRow(doNotDisturb.supported, wanted, granted)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, doNotDisturbRow(doNotDisturb.supported, false, false))

    /** The sheet that explains Do Not Disturb access before Android's own screen. */
    val doNotDisturbSheet: StateFlow<Boolean> = savedState.getStateFlow(KEY_DND_SHEET, false)

    /** The sheet that explains Lock mode's limits before it is turned on (A4). */
    val lockModeSheet: StateFlow<Boolean> = savedState.getStateFlow(KEY_LOCK_SHEET, false)

    /** What was last asked of the rule, so closing the screen can switch it off. */
    @Volatile private var doNotDisturbOn = false

    init {
        // The camera can report trouble at any time (e.g. a video call grabs it).
        viewModelScope.launch {
            camera.cameraProblem.filterNotNull().collect { problem ->
                if (manager.state.value is RecordingState.Active) {
                    manager.reportCameraProblem(
                        if (problem == CameraProblem.IN_USE) RecordingProblem.CAMERA_IN_USE else RecordingProblem.CAMERA_LOST,
                    )
                } else {
                    _startProblem.value = StartProblem.Camera(problem)
                }
            }
        }
        // Once the camera opens fine again, clear a camera problem shown before Start.
        viewModelScope.launch {
            camera.cameraProblem.collect { if (it == null && _startProblem.value is StartProblem.Camera) _startProblem.value = null }
        }
        // A soft vibration when a break starts or ends, or the timer completes the session.
        viewModelScope.launch { manager.cues.collect { haptics.softNudge() } }
        // The background sound plays only while the camera records (see ambientSoundNow).
        viewModelScope.launch {
            combine(manager.state, settings.settings.map { it.ambientSound }, _soundMuted, ::ambientSoundNow)
                .distinctUntilChanged()
                .collect { sound -> if (sound == AmbientSound.Silence) ambientPlayer.pause() else ambientPlayer.play(sound) }
        }
        // Do Not Disturb follows the same rule: on only while the camera records (A3).
        viewModelScope.launch {
            combine(manager.state, settings.settings.map { it.doNotDisturb }, doNotDisturb.accessGranted, ::doNotDisturbNow)
                .distinctUntilChanged()
                .collect { on ->
                    doNotDisturbOn = on
                    // One at a time, in order (collect waits for each).
                    withContext(io) { doNotDisturb.setActive(on) }
                }
        }
    }

    override fun onCleared() {
        ambientPlayer.release()
        // The session ends with the screen, so this is only a safety net.
        if (doNotDisturbOn) doNotDisturb.setActive(false)
    }

    fun nowElapsedMs(): Long = time.elapsedRealtimeMs()

    // ---- camera (the screen supplies its lifecycle and the PreviewView's surface) ----

    /**
     * Opens the camera for this screen: the live picture, ready to record. Called again
     * when the camera is switched or after "Try again". [lifecycleOwner] is the screen's
     * lifecycle: CameraX opens the camera while it's visible.
     */
    suspend fun bindCamera(lifecycleOwner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider) {
        if (_lenses.value == null) _lenses.value = camera.lenses()
        // A finished session that never reached its recap (e.g. the app was left right
        // after Stop) is kept as it is: its time already counts.
        if (manager.state.value is RecordingState.Finished) manager.handOffFinished()

        val current = settings.settings.first()
        // A running session keeps its own quality (fixed at Start), so every segment matches.
        val quality = (manager.state.value as? RecordingState.Active)?.quality
            ?: qualityInUse(current.videoQuality, _lenses.value, current.useFrontCamera)
        // One line per bind, so a camera restart can be traced: what was stored, what the camera can, what it got.
        Log.i(TAG, "bind: stored ${current.videoQuality.label}, ${if (current.useFrontCamera) "front" else "rear"}, lenses ${_lenses.value}, session ${(manager.state.value as? RecordingState.Active)?.quality?.label ?: "none"} -> ${quality.label}")
        val problem = camera.bind(lifecycleOwner, current.useFrontCamera, surfaceProvider, quality)
        _boundQuality.value = if (problem == null) quality else null
        _startProblem.value = problem?.let(StartProblem::Camera)

        // The app was closed while this screen was recording and Android brought it back
        // here: that session was recovered on launch, so don't pretend it's still going.
        if (problem == null && manager.state.value == RecordingState.Idle && savedState.get<Boolean>(KEY_STARTED) == true) {
            _startProblem.value = StartProblem.SessionEnded
        }
    }

    fun releaseCamera() {
        _boundQuality.value = null
        camera.unbind()
    }

    /** Front ↔ rear, before recording starts. The screen re-binds when the setting changes. */
    fun switchCamera() {
        if (manager.state.value is RecordingState.Active) return
        viewModelScope.launch { settings.setUseFrontCamera(!userSettings.value.useFrontCamera) }
    }

    // ---- the session ----

    fun start() {
        if (starting || manager.state.value is RecordingState.Active) return
        starting = true
        viewModelScope.launch {
            try {
                val current = settings.settings.first()
                // Which way up the phone stands now that it's placed on the desk.
                camera.lockRotationForNewSession()
                // The category is picked after recording (Time-lapse studio, R5); until then
                // the session gets the last-used one.
                val subject = current.lastSubject ?: DEFAULT_SUBJECT
                // Record at the quality the screen shows. Should the camera be bound at another one
                // just now (a re-bind on its way), wait a moment for the right one.
                val wanted = qualityInUse(current.videoQuality, _lenses.value, current.useFrontCamera)
                val quality = awaitBoundQuality(wanted, _boundQuality, BIND_WAIT_MS)
                if (quality != wanted) Log.w(TAG, "start: camera bound at ${quality.label}, not ${wanted.label}")
                when (val result = manager.start(subject, intention = null, current.timer.toPlan(), quality)) {
                    is StartResult.Started -> savedState[KEY_STARTED] = true
                    is StartResult.AlreadyRunning -> Unit
                    is StartResult.LowStorage -> _startProblem.value = StartProblem.LowStorage(
                        result.freeBytes / (1024 * 1024),
                        forFhd = quality == VideoQuality.FHD && result.freeBytes >= VideoQuality.HD.minFreeBytesToStart,
                    )
                }
            } finally {
                starting = false
            }
        }
    }

    /** The break length picked last time this screen was open (highlighted in the menu). */
    val lastBreakMinutes: StateFlow<Int> = savedState.getStateFlow(KEY_BREAK_MINUTES, BREAK_CHOICES_MINUTES.first())

    /** A break from the "Take a break" menu: recording pauses for [minutes]. */
    fun takeBreak(minutes: Int) {
        savedState[KEY_BREAK_MINUTES] = minutes
        viewModelScope.launch { manager.takeBreak(minutes * 60_000L) }
    }
    fun resume() {
        viewModelScope.launch { manager.resume() }
    }
    fun stop() {
        viewModelScope.launch { manager.stop() }
    }

    fun toggleSound() = _soundMuted.update { !it }

    fun dismissStartProblem() {
        _startProblem.value = null
    }

    /** The screen went to the background: close the current segment, offer Resume on return. */
    fun onBackgrounded() {
        viewModelScope.launch { manager.pause(PauseReason.BACKGROUND) }
    }

    /** The screen is visible again (a break that ends from now on carries on by itself). */
    fun onForegrounded() {
        viewModelScope.launch { manager.appVisible() }
    }

    /** The session ended: hands it to the recap and returns its id. */
    fun openRecap(then: (Long) -> Unit) {
        viewModelScope.launch { manager.handOffFinished()?.let(then) }
    }

    // ---- preferences (saved at once, so they're remembered and read when Start is tapped) ----

    /** The Do Not Disturb switch. Turning it on without Android's access explains it first. */
    fun setDoNotDisturb(enabled: Boolean) {
        viewModelScope.launch {
            settings.setDoNotDisturb(enabled)
            // Switched off: tidy Stoic's rule out of the phone's Do Not Disturb settings
            // (after the setting, so a session in progress has already let it go).
            if (!enabled) withContext(io) { doNotDisturb.removeRule() }
        }
        if (enabled && !doNotDisturb.accessGranted.value) savedState[KEY_DND_SHEET] = true
    }

    /**
     * Closes the explanation: "Allow in settings" ([allow], the screen then opens Android's
     * page; the switch turns on by itself once the access is there) or "Not now" (stays off).
     */
    fun closeDoNotDisturbSheet(allow: Boolean) {
        savedState[KEY_DND_SHEET] = false
        if (!allow) viewModelScope.launch { settings.setDoNotDisturb(false) }
    }

    /** The screen is shown again (maybe back from Android's access page): read the access again. */
    fun refreshDoNotDisturbAccess() = doNotDisturb.refreshAccess()

    /** The Lock mode switch: turning it on explains pinning first ([closeLockModeSheet] turns it on). */
    fun setLockMode(enabled: Boolean) {
        if (enabled) savedState[KEY_LOCK_SHEET] = true
        else viewModelScope.launch { settings.setLockMode(false) }
    }

    /** "Turn on" ([turnOn]) or "Not now" in the Lock mode sheet. */
    fun closeLockModeSheet(turnOn: Boolean) {
        savedState[KEY_LOCK_SHEET] = false
        if (turnOn) viewModelScope.launch { settings.setLockMode(true) }
    }

    fun setDimScreen(enabled: Boolean) {
        viewModelScope.launch { settings.setDimScreenWhileRecording(enabled) }
    }

    fun selectTimer(mode: TimerMode) = updateTimer { it.copy(mode = mode) }

    /** Tapping a number badge steps it to the next choice. */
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
        // The timer is fixed once the session has started.
        if (manager.state.value is RecordingState.Active) return
        viewModelScope.launch { settings.setTimer(change(userSettings.value.timer)) }
    }

    /** The quality the camera is bound at now (what Start records). */
    /** The quality the camera is bound at now; null while it isn't bound (or binding failed). */
    private val _boundQuality = MutableStateFlow<VideoQuality?>(null)

    /** 720p / 1080p, before recording only; the screen re-binds the camera when it changes. */
    fun selectVideoQuality(quality: VideoQuality) {
        if (manager.state.value is RecordingState.Active) return
        viewModelScope.launch { settings.setVideoQuality(quality) }
    }

    /** Can change during a session too: the sound follows the setting at once. */
    fun selectSound(sound: AmbientSound) {
        _soundMuted.value = false
        viewModelScope.launch { settings.setAmbientSound(sound) }
    }

    private companion object {
        const val KEY_STARTED = "started"
        const val KEY_BREAK_MINUTES = "breakMinutes"
        const val KEY_DND_SHEET = "doNotDisturbSheet"
        const val KEY_LOCK_SHEET = "lockModeSheet"
        const val DEFAULT_SUBJECT = "Study"
        const val TAG = "KeepupRecord"

        /** How long Start waits for the camera to be bound at the quality the screen shows. */
        const val BIND_WAIT_MS = 2_000L
    }
}
