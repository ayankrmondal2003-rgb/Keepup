package com.ayan.keepup.feature.studio

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.ayan.keepup.data.timelapse.UserMedia
import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerFrame
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.domain.model.StickerPlacement
import com.ayan.keepup.domain.model.StickerRequest
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.StickerMaker
import com.ayan.keepup.domain.usecase.BuildStickerContent
import com.ayan.keepup.domain.usecase.Celebrations
import com.ayan.keepup.domain.usecase.SessionMilestones
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.Journey
import com.ayan.keepup.domain.model.JourneyStamp
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.repository.JourneyRepository
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import java.time.Instant
import kotlinx.coroutines.flow.first
import dagger.hilt.android.qualifiers.ApplicationContext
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
import com.ayan.keepup.domain.usecase.FocusQuality
import com.ayan.keepup.domain.usecase.SessionStatsCalculator
import com.ayan.keepup.domain.usecase.SessionTitler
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.delay
import com.ayan.keepup.domain.usecase.FeedRules
import com.ayan.keepup.feature.feed.studioShareLine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        /** The title shown everywhere ("Evening Study" or the user's own, T3). */
        val title: String,
        /** What the title would be without the user's own: the dialog's placeholder. */
        val automaticTitle: String,
        /** The user wrote their own title (else it follows the time and category). */
        val ownTitle: Boolean,
        val note: String?,
        /** The running journey's name (T4), or null when none is set up. */
        val journeyName: String?,
        /** This session's place in it, "Day 47 of JEE prep · 32 days to go"; null = outside it (or none). */
        val journeyLine: String?,
        /** The focus quality card (T8); null for sessions under a minute. */
        val quality: FocusQualityUi? = null,
        /** S2: the "Shared with followers" row; null while sharing is off in Settings (or signed out). */
        val sharing: StudioSharingUi? = null,
        /** Under the clip: why a 1080p session's time-lapse is 720p; null when nothing to say. */
        val timelapseNote: String? = null,
    ) : TimelapseStudioUiState
}

/**
 * The studio's "Shared with followers" row (S2): on by default once sharing is on in Settings;
 * [line] says when followers see it ("After this evening") or that only the user sees it.
 */
data class StudioSharingUi(
    val shared: Boolean,
    val line: String,
    /** S3: who gave kudos (only the author sees them); null while nobody has. */
    val kudos: com.ayan.keepup.feature.feed.StudioKudosUi? = null,
)

/** The studio's two tabs: the 9:16 video, or the 4:5 photo post (Figma 03 / 03b). */
enum class StudioTab { Video, Post, Sticker }

/** The sticker editor (open = not null): what the sticker goes over, the shape, and where the sticker sits. */
data class StickerEditorUi(
    val background: StickerBackground = StickerBackground.None,
    val frame: StickerFrame = StickerFrame.Story,
    val placement: StickerPlacement = StickerPlacement(),
)

/** Making the video or post to share or save (one at a time), shown above the Share button. */
sealed interface ShareUi {
    data object Idle : ShareUi
    data class Making(val progress: Float) : ShareUi
    /** [in720]: a 1080p session's video was made in 720p on this phone. */
    data class Saved(val location: String, val in720: Boolean = false) : ShareUi

    /** Shared, but a 1080p session's video had to be made in 720p on this phone. */
    data object SharedIn720 : ShareUi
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
    private val stickerMaker: StickerMaker,
    private val buildSticker: BuildStickerContent,
    private val sessionMilestones: SessionMilestones,
    private val celebrations: Celebrations,
    journeys: JourneyRepository,
    private val freezes: StreakFreezeRepository,
    private val settings: SettingsRepository,
    private val accounts: com.ayan.keepup.domain.repository.AccountRepository,
    private val feedLocal: com.ayan.keepup.domain.repository.FeedLocalRepository,
    private val authorKudos: com.ayan.keepup.domain.usecase.AuthorKudos,
    private val time: com.ayan.keepup.core.util.TimeSource,
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope private val appScope: CoroutineScope,
    @IoDispatcher private val io: CoroutineDispatcher,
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

    private data class Extras(val picks: Picks, val making: Float?, val recent: List<String>, val journey: Journey?)

    private val journey = journeys.observeCurrent()

    /** The time, every minute. */
    private val minutes: Flow<Long> = flow {
        while (true) {
            emit(time.currentTimeMillis())
            delay(60_000)
        }
    }

    /** The session's day in the running journey ("Day 47 of JEE prep"), or null (T4). */
    private fun journeyStamp(journey: Journey?, startMillis: Long): JourneyStamp? =
        journey?.stampOn(Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate())

    /** S3: who gave this session kudos, read once when the studio opens (null: not on the feed, or offline). */
    private val kudosPeople = MutableStateFlow<List<com.ayan.keepup.domain.model.KudosPerson>?>(null)

    init {
        viewModelScope.launch { kudosPeople.value = authorKudos.people(sessionId) }
    }

    /**
     * S2's "Shared with followers" row: shown while signed in with sharing on (Settings → Privacy),
     * for sessions of a minute or more from the last 30 days. Checked every minute (when it goes up).
     */
    private val sharing: Flow<StudioSharingUi?> = combine(
        sessions.observeSession(sessionId),
        accounts.account,
        settings.settings.map { it.shareSessionsSince }.distinctUntilChanged(),
        feedLocal.observeChoices().map { it[sessionId] }.distinctUntilChanged(),
        combine(minutes, kudosPeople) { now, people -> now to people },
    ) { session, account, since, choice, (now, people) ->
        val end = session?.endTimeMillis
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        when {
            session == null || end == null || account == null || since <= 0L -> null
            session.creditedSeconds < FeedRules.MIN_SECONDS -> null
            Instant.ofEpochMilli(session.startTimeMillis).atZone(zone).toLocalDate().isBefore(FeedRules.firstDay(today)) -> null
            else -> {
                val shared = FeedRules.sharedByChoice(session, choice, since)
                // S3: who gave kudos, while it is shared (taking it off the feed takes them away).
                val kudos = people?.takeIf { shared && it.isNotEmpty() }?.let { list ->
                    com.ayan.keepup.feature.feed.StudioKudosUi(list.map { person ->
                        val day = Instant.ofEpochMilli(person.atMillis).atZone(zone).toLocalDate()
                        com.ayan.keepup.feature.feed.KudosPersonUi(person.uid, person.name, com.ayan.keepup.feature.feed.feedDayLabel(day, today))
                    })
                }
                StudioSharingUi(shared, studioShareLine(shared, FeedRules.releaseAt(end, zone), now, Instant.ofEpochMilli(end).atZone(zone).hour), kudos)
            }
        }
    }.distinctUntilChanged()

    fun setShareWithFollowers(shared: Boolean) {
        appScope.launch { feedLocal.setChoice(sessionId, shared) }
    }

    // Lazy: baseState is declared below.
    val state: StateFlow<TimelapseStudioUiState> by lazy {
        combine(baseState, sharing.onStart { emit(null) }) { base, share ->
            if (base is TimelapseStudioUiState.Ready) base.copy(sharing = share) else base
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelapseStudioUiState.Loading)
    }

    private val baseState: Flow<TimelapseStudioUiState> = combine(
        sessions.observeSession(sessionId),
        segments,
        stats,
        combine(picks, timelapses.progress.map { it[sessionId] }, sessions.observeRecentSubjects(RECENT_CATEGORIES), journey, ::Extras),
    ) { session, (allSegments, hasVideo), stats, (picks, making, recent, journey) ->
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
        val title = SessionTitler.title(session, zone)
        val stamp = journeyStamp(journey, session.startTimeMillis)
        TimelapseStudioUiState.Ready(
            subtitle = studioSubtitle(title, session.startTimeMillis, zone),
            creatingLine = "$title · ${formatStudyTime(session.creditedSeconds)} focus",
            timelapse = timelapse,
            clipSeconds = (clipMs / 1000.0).roundToInt().coerceAtLeast(1),
            thumbnailPath = media.thumbnailPath,
            tab = picks.tab,
            template = template,
            postTemplate = picks.post ?: media.postTemplate,
            content = templateContent(title, session.startTimeMillis, session.creditedSeconds, session.subject, stats.pauses, stats.breakMinutes, zone, session.note, stamp),
            category = session.subject,
            categories = categoryChoices(session.subject, recent),
            warning = sessionWarning(session.interruptionReason, session.creditedSeconds, allSegments),
            creditedSeconds = session.creditedSeconds,
            sessionStartMillis = session.startTimeMillis,
            title = title,
            automaticTitle = SessionTitler.automatic(session.startTimeMillis, session.subject, zone),
            ownTitle = !session.title.isNullOrBlank(),
            note = session.note?.takeIf { it.isNotBlank() },
            journeyName = journey?.name,
            journeyLine = stamp?.let { listOfNotNull(it.dayLine, it.countdown).joinToString(" · ") },
            quality = FocusQuality.score(session, stats)?.let { q ->
                FocusQualityUi(q.score.toString(), q.words, qualityDetail(q.cameraPercent, stats.pauses, session.wasInterrupted))
            },
            timelapseNote = timelapseNote(media.timelapseStatus, media.timelapseError),
        )
    }

    fun pickTemplate(template: VideoTemplate) {
        savedState[KEY_TEMPLATE] = template.name
        if (_share.value is ShareUi.Saved || _share.value == ShareUi.SharedIn720) _share.value = ShareUi.Idle // a new look isn't saved yet
        appScope.launch { sessions.getSession(sessionId)?.let { sessions.updateMedia(sessionId, it.media.copy(template = template)) } }
    }

    fun pickPostTemplate(template: PostTemplate) {
        savedState[KEY_POST_TEMPLATE] = template.name
        if (_share.value is ShareUi.Saved || _share.value == ShareUi.SharedIn720) _share.value = ShareUi.Idle
        appScope.launch { sessions.getSession(sessionId)?.let { sessions.updateMedia(sessionId, it.media.copy(postTemplate = template)) } }
    }

    fun pickTab(tab: StudioTab) {
        savedState[KEY_TAB] = tab.name
        if (_share.value is ShareUi.Saved || _share.value == ShareUi.SharedIn720) _share.value = ShareUi.Idle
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

    // ---- Milestones (Phase 4 T4) ----

    /** What this session reached (first session, 10 hours, longest session yet…), biggest first. */
    val milestones: StateFlow<List<MilestoneCard>> = combine(
        sessions.observeSession(sessionId),
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        freezes.observeFrozenDays(),
    ) { session, history, frozen -> if (session == null) emptyList() else sessionMilestones.of(session, history, zone, frozen) }
        .distinctUntilChanged()
        .flowOn(io)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ---- Celebration (Phase 4 T6) ----

    private val _celebration = MutableStateFlow<List<MilestoneCard>>(emptyList())

    /**
     * What a session that was just recorded reached and hasn't been celebrated yet (badges first,
     * then records), shown once in a dialog; empty = nothing to show.
     */
    val celebration: StateFlow<List<MilestoneCard>> = _celebration.asStateFlow()

    init {
        // Only straight after Stop (the route's justRecorded), and once (kept across process death).
        if (savedState.get<Boolean>("justRecorded") == true && savedState.get<Boolean>(KEY_CELEBRATED) != true) {
            viewModelScope.launch {
                val unseen = withContext(io) {
                    val session = sessions.getSession(sessionId) ?: return@withContext emptyList()
                    val history = sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses).first()
                    celebrations.unseen(session, sessionMilestones.of(session, history, zone, freezes.observeFrozenDays().first()))
                }
                if (unseen.isEmpty()) savedState[KEY_CELEBRATED] = true else _celebration.value = unseen
            }
        }
    }

    /** Closes the celebration and remembers it; [makeSticker] opens the Sticker tab with the first one. */
    fun dismissCelebration(makeSticker: Boolean) {
        val cards = _celebration.value
        if (cards.isEmpty()) return
        savedState[KEY_CELEBRATED] = true
        _celebration.value = emptyList()
        appScope.launch(io) {
            sessions.getSession(sessionId)?.let { celebrations.markSeen(it, cards) }
        }
        if (makeSticker) useMilestoneSticker(cards.first().key)
    }

    /** The milestone shown by the Milestone sticker (its key); null = another layout is picked. */
    private val milestonePick = savedState.getStateFlow<String?>(KEY_MILESTONE, null)

    /** "Make it a sticker" on a milestone row: the Sticker tab with that milestone. */
    fun useMilestoneSticker(key: String) {
        savedState[KEY_MILESTONE] = key
        pickTab(StudioTab.Sticker)
    }

    // ---- Sticker tab (Phase 4 T2) ----

    /** The sticker's words and numbers, made again when the category, title or note changes. */
    private val stickerBase: Flow<StickerContent?> = combine(
        sessions.observeSession(sessionId).map { Triple(it?.subject, it?.title, it?.note) }.distinctUntilChanged(),
        freezes.observeFrozenDays(),
    ) { _, frozen -> frozen }
        .map { frozen -> buildSticker(sessionId, zone, frozen) }
        .flowOn(io)

    /** [stickerBase] with the journey's day (T4) and the picked milestone. */
    val stickerContent: StateFlow<StickerContent?> = combine(
        stickerBase,
        sessions.observeSession(sessionId).map { it?.startTimeMillis }.distinctUntilChanged(),
        journey,
        milestones,
        milestonePick,
    ) { base, start, journey, cards, pick ->
        base?.copy(
            journey = start?.let { journeyStamp(journey, it) },
            milestone = cards.firstOrNull { it.key == pick } ?: cards.firstOrNull(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Layout and ink: the last ones picked (stored in DataStore, so the next session starts with
     * them), or the Milestone layout while one of this session's milestones is picked (never stored).
     */
    val stickerStyle: StateFlow<Pair<StickerLayout, StickerInk>> = combine(settings.settings, milestonePick, milestones) { saved, pick, cards ->
        val milestone = pick != null && cards.any { it.key == pick }
        val stored = saved.stickerLayout.takeIf { it != StickerLayout.Milestone } ?: StickerLayout.DEFAULT
        (if (milestone) StickerLayout.Milestone else stored) to saved.stickerInk
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StickerLayout.DEFAULT to StickerInk.Light)

    fun pickStickerLayout(layout: StickerLayout) {
        if (_share.value is ShareUi.Saved || _share.value == ShareUi.SharedIn720) _share.value = ShareUi.Idle
        if (layout == StickerLayout.Milestone) {
            savedState[KEY_MILESTONE] = milestonePick.value?.takeIf { key -> milestones.value.any { it.key == key } }
                ?: milestones.value.firstOrNull()?.key
            return
        }
        savedState[KEY_MILESTONE] = null
        appScope.launch { settings.setSticker(layout, stickerStyle.value.second) }
    }

    fun pickStickerInk(ink: StickerInk) {
        if (_share.value is ShareUi.Saved || _share.value == ShareUi.SharedIn720) _share.value = ShareUi.Idle
        appScope.launch {
            val stored = settings.settings.first().stickerLayout.takeIf { it != StickerLayout.Milestone } ?: StickerLayout.DEFAULT
            settings.setSticker(stored, ink)
        }
    }

    private val _editor = MutableStateFlow<StickerEditorUi?>(null)
    val editor: StateFlow<StickerEditorUi?> = _editor.asStateFlow()

    fun openEditor() {
        _share.value = ShareUi.Idle
        _editor.value = StickerEditorUi()
    }

    fun closeEditor() {
        _share.value = ShareUi.Idle
        _editor.value = null
    }

    /** A photo or video from the picker or the camera ([video] from its MIME type). */
    fun pickBackground(uri: String, video: Boolean) {
        _share.value = ShareUi.Idle
        _editor.value = (_editor.value ?: StickerEditorUi()).copy(
            background = if (video) StickerBackground.Video(uri) else StickerBackground.Image(uri),
        )
    }

    fun pickFrame(frame: StickerFrame) {
        _share.value = ShareUi.Idle
        _editor.value = _editor.value?.copy(frame = frame)
    }

    fun moveSticker(dx: Float, dy: Float, zoom: Float, turn: Float) {
        _editor.value = _editor.value?.let { it.copy(placement = it.placement.moved(dx, dy, zoom, turn)) }
    }

    /** The editor's photo, decoded once per photo off the main thread (videos play in the preview instead). */
    val editorPhoto: StateFlow<ImageBitmap?> = _editor
        .map { (it?.background as? StickerBackground.Image)?.uri }
        .distinctUntilChanged()
        .map { uri -> uri?.let { runCatching { UserMedia.decodeImage(context, Uri.parse(it), maxSide = 1440)?.asImageBitmap() }.getOrNull() } }
        .flowOn(io)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The user's own title (T3); blank brings back the automatic one. */
    fun setTitle(title: String) {
        if (_share.value is ShareUi.Saved || _share.value == ShareUi.SharedIn720) _share.value = ShareUi.Idle
        appScope.launch { review.setTitle(sessionId, title, zone) }
    }

    /** The session's note (T3); blank removes it. */
    fun setNote(note: String) {
        if (_share.value is ShareUi.Saved || _share.value == ShareUi.SharedIn720) _share.value = ShareUi.Idle
        appScope.launch { review.setNote(sessionId, note) }
    }

    fun pickCategory(category: String) {
        if (_share.value is ShareUi.Saved || _share.value == ShareUi.SharedIn720) _share.value = ShareUi.Idle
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
        stickerRequest()?.let { sticker ->
            shareJob = viewModelScope.launch {
                _share.value = ShareUi.Making(0f)
                val outcome = shareStory.shareFile(sessionId, sticker.sessionStartMillis, sticker.extension, zone) { path ->
                    stickerMaker.make(sticker, path) { p -> _share.value = ShareUi.Making(p) }
                }
                when (outcome) {
                    is ShareOutcome.Ready -> {
                        _share.value = ShareUi.Idle
                        _shareIntents.send(shareIntents.forFile(outcome.path, target))
                    }
                    ShareOutcome.Failed -> _share.value = ShareUi.Failed
                }
            }
            return
        }
        val request = storyRequest() ?: return
        shareJob = viewModelScope.launch {
            _share.value = ShareUi.Making(0f)
            when (val outcome = shareStory(request, zone) { p -> _share.value = ShareUi.Making(p) }) {
                is ShareOutcome.Ready -> {
                    _share.value = if (outcome.in720) ShareUi.SharedIn720 else ShareUi.Idle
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
        stickerRequest()?.let { sticker ->
            shareJob = viewModelScope.launch {
                _share.value = ShareUi.Making(0f)
                val outcome = saveStory.saveFile(sessionId, sticker.sessionStartMillis, sticker.extension, zone) { path ->
                    stickerMaker.make(sticker, path) { p -> _share.value = ShareUi.Making(p) }
                }
                _share.value = when (outcome) {
                    is SaveOutcome.Saved -> ShareUi.Saved(outcome.location)
                    SaveOutcome.NeedsPermission -> ShareUi.NeedsPermission
                    SaveOutcome.Failed -> ShareUi.Failed
                }
            }
            return
        }
        val request = storyRequest() ?: return
        shareJob = viewModelScope.launch {
            _share.value = ShareUi.Making(0f)
            _share.value = when (val outcome = saveStory(request, zone) { p -> _share.value = ShareUi.Making(p) }) {
                is SaveOutcome.Saved -> ShareUi.Saved(outcome.location, outcome.in720)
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

    /**
     * The sticker to make, when the Sticker tab is showing: alone (see-through PNG), or in the editor
     * over the picked photo/video. Null on the Video and Photo post tabs.
     */
    private fun stickerRequest(): StickerRequest? {
        val ready = state.value as? TimelapseStudioUiState.Ready ?: return null
        if (ready.tab != StudioTab.Sticker) return null
        val content = stickerContent.value ?: return null
        val (layout, ink) = stickerStyle.value
        val editing = _editor.value
        return StickerRequest(
            sessionId = sessionId,
            sessionStartMillis = ready.sessionStartMillis,
            layout = layout,
            ink = ink,
            content = content,
            background = editing?.background ?: StickerBackground.None,
            frame = editing?.frame ?: StickerFrame.Story,
            placement = editing?.placement ?: StickerPlacement(),
        )
    }

    private fun storyRequest(): StoryRequest? {
        val ready = state.value as? TimelapseStudioUiState.Ready ?: return null
        val done = ready.timelapse as? TimelapseUi.Done ?: return null
        return StoryRequest(
            sessionId = sessionId,
            timelapsePath = done.path,
            format = when (ready.tab) {
                StudioTab.Post -> StoryFormat.Post(ready.postTemplate)
                else -> StoryFormat.Video(ready.template)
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
        const val KEY_MILESTONE = "milestone"
        const val KEY_CELEBRATED = "celebrated"
        const val RECENT_CATEGORIES = 8
    }
}
