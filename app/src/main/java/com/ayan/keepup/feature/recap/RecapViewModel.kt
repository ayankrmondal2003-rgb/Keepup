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
import com.ayan.keepup.domain.usecase.MakeThumbnails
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

private data class Looks(val style: RecapStyle, val frame: RecapFrame, val showFull: Boolean)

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
    sessions: SessionRepository,
    todos: TodoRepository,
    private val review: ReviewSession,
    @param:ApplicationScope private val appScope: CoroutineScope,
    @IoDispatcher io: CoroutineDispatcher,
    makeThumbnails: MakeThumbnails,
    private val timelapses: MakeTimelapse,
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

    // The two pickers survive rotation and process death through SavedStateHandle.
    private val style = savedState.getStateFlow(KEY_STYLE, RecapStyle.DEFAULT.name)
    private val frame = savedState.getStateFlow(KEY_FRAME, RecapFrame.DEFAULT.name)
    private val showFull = savedState.getStateFlow(KEY_SHOW_FULL, false) // default: the time-lapse
    private val looks = combine(style, frame, showFull) { s, f, full -> Looks(RecapStyle.valueOf(s), RecapFrame.valueOf(f), full) }
    private val progress = timelapses.progress.map { it[sessionId] }

    val state: StateFlow<RecapUiState> = combine(
        sessions.observeSession(sessionId),
        playable,
        todos.observeTodos(),
        looks,
        progress,
    ) { session, (allSegments, segments), todoList, (pickedStyle, pickedFrame, wantsFull), making ->
        if (session == null) return@combine RecapUiState.Missing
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
    }

    fun pickFrame(frame: RecapFrame) {
        savedState[KEY_FRAME] = frame.name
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
    }
}
