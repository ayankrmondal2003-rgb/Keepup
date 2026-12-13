package com.ayan.keepup.feature.recap

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.domain.model.RecapFrame
import com.ayan.keepup.domain.model.RecapStyle
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.TodoRepository
import com.ayan.keepup.domain.model.TimelapseLength
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.usecase.DailyCredit
import com.ayan.keepup.domain.usecase.MakeThumbnails
import com.ayan.keepup.domain.usecase.SaveOutcome
import com.ayan.keepup.domain.usecase.SaveStoryVideo
import com.ayan.keepup.domain.usecase.ShareOutcome
import com.ayan.keepup.domain.usecase.ShareStoryVideo
import com.ayan.keepup.data.share.StoryShareIntents
import android.content.Intent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import com.ayan.keepup.domain.usecase.StreakCalculator
import com.ayan.keepup.domain.usecase.TimelapsePlanner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import com.ayan.keepup.domain.usecase.MakeTimelapse
import com.ayan.keepup.domain.usecase.ReviewSession
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface RecapUiState {
    data object Loading : RecapUiState

    /** The session is gone (e.g. it was discarded). */
    data object Missing : RecapUiState

    data class Ready(
        val dateLine: String,
        val title: AccentText,
        /** Polaroid caption: the intention, or the subject if there was none. */
        val caption: String,
        val warning: String?,
        val minimalText: String,
        val journalText: String,
        val creditedSeconds: Long,
        val sessionStartMillis: Long,
        /** The playlist, in order. Empty if no video survived. */
        val segments: List<RecordingSegment>,
        /** Shown in the polaroid until the video's first frame appears; null until made. */
        val thumbnailPath: String?,
        val style: RecapStyle,
        val frame: RecapFrame,
        val timelapse: TimelapseUi,
        /** The "time-lapse / full video" switch: shown only while both exist. */
        val canSwitchVideo: Boolean,
        /** True when the polaroid plays the full recording although a time-lapse exists. */
        val showFullVideo: Boolean,
    ) : RecapUiState
}

/** The pickers' choices; null style/frame = not picked here (use the stored ones). */
private data class Looks(val style: RecapStyle?, val frame: RecapFrame?, val showFull: Boolean)

/** "Save video" and "Share to story" on the Recap (one at a time; Saving covers both). */
sealed interface SaveUi {
    data object Idle : SaveUi
    data class Saving(val progress: Float) : SaveUi
    data class Saved(val location: String) : SaveUi
    /** Android 8–9: the screen should ask for the storage permission. */
    data object NeedsPermission : SaveUi
    data object PermissionDenied : SaveUi
    data object Failed : SaveUi
    data object ShareFailed : SaveUi
}

/** The "time-lapse" part of the recap. */
data class TimelapseUi(
    val length: TimelapseLength,
    val status: TimelapseStatus,
    /** 0..1 while it is being made right now; null while waiting to start. */
    val progress: Float?,
    val error: String?,
    /** The finished file to play in the polaroid, when [status] is DONE. */
    val path: String?,
    /** False when there's no video to make one from (then the section is hidden). */
    val canMake: Boolean,
)

/**
 * Recap of one finished session (04_Recap.html). The session already counts; leaving
 * this screen saves it, the trash icon discards it.
 */
@HiltViewModel
class RecapViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val sessions: SessionRepository,
    todos: TodoRepository,
    private val review: ReviewSession,
    @param:ApplicationScope private val appScope: CoroutineScope,
    @IoDispatcher io: CoroutineDispatcher,
    makeThumbnails: MakeThumbnails,
    private val timelapses: MakeTimelapse,
    private val saveStory: SaveStoryVideo,
    private val shareStory: ShareStoryVideo,
    private val shareIntents: StoryShareIntents,
    private val streaks: StreakCalculator,
) : ViewModel() {

    init {
        // A just-finished session has no thumbnail yet: make it now (in the app's scope,
        // so it still finishes if the user leaves straight away).
        appScope.launch(io) { makeThumbnails() }
    }

    /** From the route `RecapRoute(sessionId)`; navigation stores route fields by name. */
    private val sessionId: Long = checkNotNull(savedState.get<Long>("sessionId")) { "RecapRoute needs a sessionId" }

    private val zone: ZoneId = ZoneId.systemDefault()

    init {
        // Opening a recap starts its time-lapse if it never had one (right after a
        // session, that's the "automatic" one). It runs in the app's scope.
        appScope.launch { timelapses.ensure(sessionId) }
    }

    // Only segments whose file is still on disk can be played (checked off the main thread).
    private val playable = sessions.observeSegments(sessionId)
        .map { all -> all to playableSegments(all).filter { File(it.filePath).exists() } }
        .flowOn(io)

    // Style and frame are stored with the session (so the recap reopens with them, and the
    // export uses them); a pick shows at once through SavedStateHandle while it is written.
    private val style = savedState.getStateFlow<String?>(KEY_STYLE, null)
    private val frame = savedState.getStateFlow<String?>(KEY_FRAME, null)
    private val showFull = savedState.getStateFlow(KEY_SHOW_FULL, false) // default: the time-lapse
    private val looks = combine(style, frame, showFull) { s, f, full ->
        Looks(s?.let(RecapStyle::valueOf), f?.let(RecapFrame::valueOf), full)
    }
    private val progress = timelapses.progress.map { it[sessionId] }

    val state: StateFlow<RecapUiState> = combine(
        sessions.observeSession(sessionId),
        playable,
        todos.observeTodos(),
        looks,
        progress,
    ) { session, (allSegments, segments), todoList, looks, making ->
        if (session == null) return@combine RecapUiState.Missing
        val pickedStyle = looks.style ?: session.media.style
        val pickedFrame = looks.frame ?: session.media.frame
        val wantsFull = looks.showFull
        val timelapseUi = session.media.let { m ->
            TimelapseUi(
                length = m.timelapseLength,
                status = m.timelapseStatus,
                progress = making,
                error = m.timelapseError,
                path = m.timelapsePath.takeIf { m.timelapseStatus == TimelapseStatus.DONE },
                canMake = m.hasFullVideo && segments.isNotEmpty(),
            )
        }
        // Once storage cleanup deletes the full video, only the time-lapse is left.
        val canSwitch = timelapseUi.path != null && timelapseUi.canMake
        val end = session.endTimeMillis ?: (session.startTimeMillis + session.creditedSeconds * 1000)
        RecapUiState.Ready(
            dateLine = recapDateLine(session.startTimeMillis, end, zone),
            title = recapTitle(session.creditedSeconds),
            caption = session.intention ?: session.subject,
            warning = recapWarning(session.interruptionReason, session.creditedSeconds, allSegments),
            minimalText = overlayDuration(session.creditedSeconds),
            journalText = journalSticker(todoList, startOfDay(session.startTimeMillis), end, session.subject),
            creditedSeconds = session.creditedSeconds,
            sessionStartMillis = session.startTimeMillis,
            segments = segments,
            thumbnailPath = session.media.thumbnailPath,
            style = pickedStyle,
            frame = pickedFrame,
            timelapse = timelapseUi,
            canSwitchVideo = canSwitch,
            showFullVideo = canSwitch && wantsFull,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecapUiState.Loading)

    private fun startOfDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

    fun pickStyle(style: RecapStyle) {
        savedState[KEY_STYLE] = style.name
        if (_save.value is SaveUi.Saved) _save.value = SaveUi.Idle // a new look isn't saved yet
        appScope.launch { sessions.getSession(sessionId)?.let { sessions.updateMedia(sessionId, it.media.copy(style = style)) } }
    }

    fun pickFrame(frame: RecapFrame) {
        savedState[KEY_FRAME] = frame.name
        if (_save.value is SaveUi.Saved) _save.value = SaveUi.Idle // a new look isn't saved yet
        appScope.launch { sessions.getSession(sessionId)?.let { sessions.updateMedia(sessionId, it.media.copy(frame = frame)) } }
    }

    private val _save = MutableStateFlow<SaveUi>(SaveUi.Idle)

    /** How "Save video" is going. */
    val save: StateFlow<SaveUi> = _save.asStateFlow()
    private var saveJob: Job? = null

    /**
     * "Save video": makes the story with the current style and frame and puts it in the
     * gallery. On Android 8–9 the screen asks for the storage permission first
     * ([SaveUi.NeedsPermission]) and calls this again once it is granted.
     */
    fun saveVideo() {
        if (saveJob?.isActive == true) return // one video at a time (Save or Share)
        val ready = state.value as? RecapUiState.Ready ?: return
        val timelapsePath = ready.timelapse.path ?: return
        saveJob = viewModelScope.launch {
            _save.value = SaveUi.Saving(0f)
            val request = storyRequest(ready, timelapsePath) ?: return@launch run { _save.value = SaveUi.Failed }
            _save.value = when (val outcome = saveStory(request, zone) { p -> _save.value = SaveUi.Saving(p) }) {
                is SaveOutcome.Saved -> SaveUi.Saved(outcome.location)
                SaveOutcome.NeedsPermission -> SaveUi.NeedsPermission
                SaveOutcome.Failed -> SaveUi.Failed
            }
        }
    }

    private val _shareIntents = Channel<Intent>(Channel.BUFFERED)

    /** One-off: the screen starts each of these (Instagram or the share sheet). */
    val shareRequests: Flow<Intent> = _shareIntents.receiveAsFlow()

    /** "Share to story": makes the same video as Save, then hands it to Instagram or the share sheet. */
    fun shareVideo() {
        if (saveJob?.isActive == true) return
        val ready = state.value as? RecapUiState.Ready ?: return
        val timelapsePath = ready.timelapse.path ?: return
        saveJob = viewModelScope.launch {
            _save.value = SaveUi.Saving(0f)
            val request = storyRequest(ready, timelapsePath) ?: return@launch run { _save.value = SaveUi.ShareFailed }
            when (val outcome = shareStory(request, zone) { p -> _save.value = SaveUi.Saving(p) }) {
                is ShareOutcome.Ready -> {
                    _save.value = SaveUi.Idle
                    _shareIntents.send(shareIntents.forVideo(outcome.path))
                }
                ShareOutcome.Failed -> _save.value = SaveUi.ShareFailed
            }
        }
    }

    /** The storage permission was refused (Android 8–9). */
    fun storagePermissionDenied() {
        _save.value = SaveUi.PermissionDenied
    }

    /** What the story shows: the Recap's texts plus the stats line with the streak. */
    private suspend fun storyRequest(ready: RecapUiState.Ready, timelapsePath: String): StoryRequest? {
        val session = sessions.getSession(sessionId) ?: return null
        val end = session.endTimeMillis ?: (session.startTimeMillis + session.creditedSeconds * 1000)
        // The streak as it was on the session's day (counting that day).
        val day = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        val history = sessions.observeSessionsStartedBetween(
            day.minusDays(STREAK_LOOKBACK_DAYS).atStartOfDay(zone).toInstant().toEpochMilli(), end + 1, CountedSessionStatuses,
        ).first()
        val streak = streaks.currentStreak(DailyCredit.byDay(history, zone), day)
        // The time-lapse squeezes the recording evenly: map its position back for the Clock style.
        val timelapseMs = TimelapsePlanner.plan(ready.segments.sumOf { it.validDurationMs }, ready.timelapse.length.seconds)?.outputMs ?: 0
        return StoryRequest(
            sessionId = sessionId,
            timelapsePath = timelapsePath,
            dateLine = ready.dateLine,
            title = ready.title.text,
            titleAccent = ready.title.accent,
            statsLine = storyStatsLine(session.creditedSeconds, session.subject, streak, showTime = ready.style != RecapStyle.Minimal),
            caption = ready.caption,
            style = ready.style,
            frame = ready.frame,
            minimalText = ready.minimalText,
            journalText = ready.journalText,
            clockTextAt = { pos -> clock(timelapseWallClock(ready.sessionStartMillis, ready.segments, pos, timelapseMs), zone) },
            sessionStartMillis = session.startTimeMillis,
        )
    }

    /** The "time-lapse / full video" switch. */
    fun showFullVideo(full: Boolean) {
        savedState[KEY_SHOW_FULL] = full
    }

    /** A length chip: makes a time-lapse of that length (unless it already exists). */
    fun pickLength(length: TimelapseLength) {
        appScope.launch { timelapses.request(sessionId, length) }
    }

    /** "Try again" after a failed time-lapse. */
    fun retryTimelapse() {
        val ready = state.value as? RecapUiState.Ready ?: return
        pickLength(ready.timelapse.length)
    }

    /** "%s" in the clock overlay, e.g. "3:52 pm". */
    fun clockText(wallMillis: Long): String = clock(wallMillis, zone)

    /**
     * Leaving keeps the session. The save runs in the app's scope, so it still
     * finishes after this screen (and its ViewModel) is gone.
     */
    fun leave(then: () -> Unit) {
        appScope.launch { review.save(sessionId) }
        then()
    }

    /** Throws the session away (after the user confirmed) and leaves. */
    fun discard(then: () -> Unit) {
        then() // leave first, so the screen never shows a half-deleted session
        timelapses.cancel(sessionId)
        appScope.launch { review.discard(sessionId) }
    }

    private companion object {
        const val KEY_STYLE = "style"
        const val KEY_FRAME = "frame"
        const val KEY_SHOW_FULL = "show_full_video"
        /** Far enough back for any realistic streak. */
        const val STREAK_LOOKBACK_DAYS = 400L
    }
}
