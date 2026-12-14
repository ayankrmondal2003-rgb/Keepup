package com.ayan.keepup.feature.studio

import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.data.share.ShareTarget
import com.ayan.keepup.data.share.StoryShareIntents
import com.ayan.keepup.data.timelapse.PostRenderer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.StoryFormat
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.MakeThumbnails
import com.ayan.keepup.domain.usecase.MakeTimelapse
import com.ayan.keepup.domain.usecase.ReviewSession
import com.ayan.keepup.domain.usecase.SaveOutcome
import com.ayan.keepup.domain.usecase.SaveStory
import com.ayan.keepup.domain.usecase.SessionStatsCalculator
import com.ayan.keepup.domain.usecase.ShareOutcome
import com.ayan.keepup.domain.usecase.ShareStory
import com.ayan.keepup.domain.usecase.TimelapsePlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Where the session's time-lapse is. */
sealed interface TimelapseUi {
    /** Being made (or waiting to start); [progress] 0..1 while it runs. → "Creating your time-lapse". */
    data class Making(val progress: Float?) : TimelapseUi

    /** Ready to play in the preview. */
    data class Done(val path: String) : TimelapseUi

    /** Failed; "Try again" makes it again. */
    data class Failed(val message: String) : TimelapseUi

    /** No video survived (or it was cleaned up before a time-lapse was made). */
    data object NoVideo : TimelapseUi
}

sealed interface TimelapseStudioUiState {
    data object Loading : TimelapseStudioUiState

    /** The session is gone (e.g. it was discarded). */
    data object Missing : TimelapseStudioUiState

    data class Ready(
        /** "Evening study · May 24" under the title. */
        val subtitle: String,
        /** "Evening study · 2h 00m focus" on the Creating screen. */
        val creatingLine: String,
        val timelapse: TimelapseUi,
        /** The real length of the time-lapse, for "18s clip" and the share sheet. */
        val clipSeconds: Int,
        val thumbnailPath: String?,
        val tab: StudioTab,
        val template: VideoTemplate,
        val postTemplate: PostTemplate,
        val content: TemplateContent,
        val category: String,
        val categories: List<String>,
        val warning: String?,
        val creditedSeconds: Long,
        val sessionStartMillis: Long,
    ) : TimelapseStudioUiState
}

/** The studio's two tabs: the 9:16 video, or the 4:5 photo post (Figma 03 / 03b). */
enum class StudioTab { Video, Post }

/** Making the video or post to share or save (one at a time), shown above the Share button. */
sealed interface ShareUi {
    data object Idle : ShareUi
    data class Making(val progress: Float) : ShareUi
    data class Saved(val location: String) : ShareUi
    /** Android 8–9: the screen should ask for the storage permission. */
    data object NeedsPermission : ShareUi
    data object PermissionDenied : ShareUi
    data object Failed : ShareUi
}

/**
 * The Time-lapse studio for one finished session (Figma 03 · Templates, 03b Photo posts,
 * 03a Creating, 03c/03d Share). Opening it makes the time-lapse if there isn't one; until it's ready the screen
 * shows "Creating your time-lapse". The session already counts: leaving keeps it, the
 * "Discard session" link throws it away after a confirm.
 */
@HiltViewModel
class TimelapseStudioViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val sessions: SessionRepository,
    private val review: ReviewSession,
    private val timelapses: MakeTimelapse,
    private val saveStory: SaveStory,
    private val shareStory: ShareStory,
    private val shareIntents: StoryShareIntents,
    private val posts: PostRenderer,
    @param:ApplicationScope private val appScope: CoroutineScope,
    @IoDispatcher io: CoroutineDispatcher,
    makeThumbnails: MakeThumbnails,
) : ViewModel() {

    /** From the route `TimelapseStudioRoute(sessionId)`; navigation stores route fields by name. */
    private val sessionId: Long = checkNotNull(savedState.get<Long>("sessionId")) { "TimelapseStudioRoute needs a sessionId" }

    private val zone: ZoneId = ZoneId.systemDefault()

    init {
        // A just-finished session has no thumbnail (template tiles) or time-lapse yet: start
        // both in the app's scope, so they still finish if the user leaves straight away.
        appScope.launch(io) { makeThumbnails() }
        appScope.launch { timelapses.ensure(sessionId) }
    }

    // The events don't change once a session has ended: read them once.
    private val stats = flow { emit(SessionStatsCalculator.from(sessions.getEvents(sessionId))) }.flowOn(io)

    // Whether any segment file is still on disk (checked off the main thread).
    private val segments = sessions.observeSegments(sessionId)
        .map { all -> all to all.any { it.finalized && it.validDurationMs > 0 && File(it.filePath).exists() } }
        .flowOn(io)

    // Picked templates show at once on a tap, while they are written to the database.
    private val picks = combine(
        savedState.getStateFlow<String?>(KEY_TEMPLATE, null),
        savedState.getStateFlow<String?>(KEY_POST_TEMPLATE, null),
        savedState.getStateFlow(KEY_TAB, StudioTab.Video.name),
    ) { video, post, tab -> Picks(video?.let(VideoTemplate::valueOf), post?.let(PostTemplate::valueOf), StudioTab.valueOf(tab)) }

    private data class Picks(val video: VideoTemplate?, val post: PostTemplate?, val tab: StudioTab)

    val state: StateFlow<TimelapseStudioUiState> = combine(
        sessions.observeSession(sessionId),
        segments,
        stats,
        combine(picks, timelapses.progress.map { it[sessionId] }, sessions.observeRecentSubjects(RECENT_CATEGORIES)) { a, b, c -> Triple(a, b, c) },
    ) { session, (allSegments, hasVideo), stats, (picks, making, recent) ->
        if (session == null) return@combine TimelapseStudioUiState.Missing
        val media = session.media
        val template = picks.video ?: media.template
        val sourceMs = allSegments.filter { it.finalized }.sumOf { it.validDurationMs }
        val timelapse = when {
            media.timelapseStatus == TimelapseStatus.DONE && media.timelapsePath != null -> TimelapseUi.Done(media.timelapsePath)
            media.timelapseStatus == TimelapseStatus.FAILED -> TimelapseUi.Failed(failureText(media.timelapseError))
            !hasVideo || !media.hasFullVideo -> TimelapseUi.NoVideo
            else -> TimelapseUi.Making(making)
        }
        val clipMs = TimelapsePlanner.plan(sourceMs, media.timelapseSeconds)?.outputMs ?: 0
        TimelapseStudioUiState.Ready(
            subtitle = studioSubtitle(session.startTimeMillis, session.subject, zone),
            creatingLine = "${sessionLabel(session.startTimeMillis, session.subject, zone)} · ${formatStudyTime(session.creditedSeconds)} focus",
            timelapse = timelapse,
            clipSeconds = (clipMs / 1000.0).roundToInt().coerceAtLeast(1),
            thumbnailPath = media.thumbnailPath,
            tab = picks.tab,
            template = template,
            postTemplate = picks.post ?: media.postTemplate,
            content = templateContent(session.startTimeMillis, session.creditedSeconds, session.subject, stats.pauses, stats.breakMinutes, zone),
            category = session.subject,
            categories = categoryChoices(session.subject, recent),
            warning = sessionWarning(session.interruptionReason, session.creditedSeconds, allSegments),
            creditedSeconds = session.creditedSeconds,
            sessionStartMillis = session.startTimeMillis,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelapseStudioUiState.Loading)

    fun pickTemplate(template: VideoTemplate) {
        savedState[KEY_TEMPLATE] = template.name
        if (_share.value is ShareUi.Saved) _share.value = ShareUi.Idle // a new look isn't saved yet
        appScope.launch { sessions.getSession(sessionId)?.let { sessions.updateMedia(sessionId, it.media.copy(template = template)) } }
    }

    fun pickPostTemplate(template: PostTemplate) {
        savedState[KEY_POST_TEMPLATE] = template.name
        if (_share.value is ShareUi.Saved) _share.value = ShareUi.Idle
        appScope.launch { sessions.getSession(sessionId)?.let { sessions.updateMedia(sessionId, it.media.copy(postTemplate = template)) } }
    }

    fun pickTab(tab: StudioTab) {
        savedState[KEY_TAB] = tab.name
        if (_share.value is ShareUi.Saved) _share.value = ShareUi.Idle
    }

    /**
     * The photo under the post templates: the time-lapse's middle frame, the same one the
     * PNG uses. Decoded once per time-lapse, off the main thread.
     */
    val postPhoto: StateFlow<ImageBitmap?> = state
        .map { ((it as? TimelapseStudioUiState.Ready)?.timelapse as? TimelapseUi.Done)?.path }
        .distinctUntilChanged()
        .map { path -> path?.let { posts.photo(it)?.asImageBitmap() } }
        .flowOn(io)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun pickCategory(category: String) {
        if (_share.value is ShareUi.Saved) _share.value = ShareUi.Idle
        appScope.launch { review.setCategory(sessionId, category) }
    }

    fun retryTimelapse() {
        appScope.launch { timelapses.retry(sessionId) }
    }

    private val _share = MutableStateFlow<ShareUi>(ShareUi.Idle)
    val share: StateFlow<ShareUi> = _share.asStateFlow()
    private var shareJob: Job? = null

    private val _shareIntents = Channel<Intent>(Channel.BUFFERED)

    /** One-off: the screen starts each of these (Instagram, WhatsApp or the share sheet). */
    val shareRequests: Flow<Intent> = _shareIntents.receiveAsFlow()

    /** A row of the share sheet: makes the video or post with the current template, then hands it over. */
    fun shareTo(target: ShareTarget) {
        if (shareJob?.isActive == true) return // one at a time
        val request = storyRequest() ?: return
        shareJob = viewModelScope.launch {
            _share.value = ShareUi.Making(0f)
            when (val outcome = shareStory(request, zone) { p -> _share.value = ShareUi.Making(p) }) {
                is ShareOutcome.Ready -> {
                    _share.value = ShareUi.Idle
                    _shareIntents.send(shareIntents.forFile(outcome.path, target))
                }
                ShareOutcome.Failed -> _share.value = ShareUi.Failed
            }
        }
    }

    /**
     * "Save MP4" / "Save PNG": makes the video or post and puts it in the gallery. On
     * Android 8–9 the screen asks for the storage permission first
     * ([ShareUi.NeedsPermission]) and calls this again once it is granted.
     */
    fun save() {
        if (shareJob?.isActive == true) return
        val request = storyRequest() ?: return
        shareJob = viewModelScope.launch {
            _share.value = ShareUi.Making(0f)
            _share.value = when (val outcome = saveStory(request, zone) { p -> _share.value = ShareUi.Making(p) }) {
                is SaveOutcome.Saved -> ShareUi.Saved(outcome.location)
                SaveOutcome.NeedsPermission -> ShareUi.NeedsPermission
                SaveOutcome.Failed -> ShareUi.Failed
            }
        }
    }

    fun storagePermissionDenied() {
        _share.value = ShareUi.PermissionDenied
    }

    /** The share sheet's fallback when the chosen app can't be opened after all. */
    fun chooser(intent: Intent): Intent = shareIntents.chooser(intent)

    private fun storyRequest(): StoryRequest? {
        val ready = state.value as? TimelapseStudioUiState.Ready ?: return null
        val done = ready.timelapse as? TimelapseUi.Done ?: return null
        return StoryRequest(
            sessionId = sessionId,
            timelapsePath = done.path,
            format = when (ready.tab) {
                StudioTab.Video -> StoryFormat.Video(ready.template)
                StudioTab.Post -> StoryFormat.Post(ready.postTemplate)
            },
            content = ready.content,
            sessionStartMillis = ready.sessionStartMillis,
        )
    }

    /**
     * Leaving keeps the session. The save runs in the app's scope, so it still finishes
     * after this screen (and its ViewModel) is gone.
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

    private fun failureText(error: String?): String = when (error) {
        MakeTimelapse.LOW_STORAGE -> "Not enough free space for the time-lapse. Free some up, then try again."
        MakeTimelapse.NO_VIDEO -> "There's no video left to make a time-lapse from."
        else -> "The time-lapse didn't work out. Your full video is safe."
    }

    private companion object {
        const val KEY_TEMPLATE = "template"
        const val KEY_POST_TEMPLATE = "post_template"
        const val KEY_TAB = "tab"
        const val RECENT_CATEGORIES = 8
    }
}
