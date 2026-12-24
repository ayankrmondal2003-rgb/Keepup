package com.ayan.keepup.feature.recap

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.data.share.ShareTarget
import com.ayan.keepup.data.share.StoryShareIntents
import com.ayan.keepup.data.timelapse.UserMedia
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.RecapCard
import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerFrame
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.domain.model.StickerPlacement
import com.ayan.keepup.domain.model.StickerRequest
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import com.ayan.keepup.domain.repository.RecapCardMaker
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.WrapNotifier
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.StickerMaker
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import com.ayan.keepup.domain.usecase.GroupWeekRecorder
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.RecapCalculator
import com.ayan.keepup.domain.usecase.RecapPeriod
import com.ayan.keepup.domain.usecase.SaveOutcome
import com.ayan.keepup.domain.usecase.SaveStory
import com.ayan.keepup.domain.usecase.ShareOutcome
import com.ayan.keepup.domain.usecase.ShareStory
import com.ayan.keepup.feature.studio.ShareUi
import com.ayan.keepup.feature.studio.StickerEditorUi
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One recap's page. */
sealed interface RecapUi {
    data object Loading : RecapUi

    /** Nothing to recap (every session of the period was discarded meanwhile). */
    data class Empty(val title: String) : RecapUi

    data class Ready(
        /** "December 2026" / "Year in Focus 2026". */
        val title: String,
        /** "Dec 1 – 23, 2026 · so far". */
        val subtitle: String,
        val cards: List<RecapCard>,
        /** The totals sticker's words and bars. */
        val sticker: StickerContent,
    ) : RecapUi
}

/**
 * A weekly wrap (Part C step 19), monthly recap or Year in Focus (Phase 4 T9): its story cards
 * (shared or saved one at a time as 1080×1920 PNGs) and its totals sticker, alone (see-through PNG)
 * or in the sticker editor over the user's own photo or video, as in the studio's Sticker tab. A
 * week's wrap adds a card per study group from the weeks saved on the phone, and opening this or
 * last week's saves the groups' week again first.
 */
@HiltViewModel
class RecapViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    sessions: SessionRepository,
    freezes: StreakFreezeRepository,
    calculator: RecapCalculator,
    private val cardMaker: RecapCardMaker,
    private val stickerMaker: StickerMaker,
    private val saveStory: SaveStory,
    private val shareStory: ShareStory,
    private val shareIntents: StoryShareIntents,
    @param:ApplicationContext private val context: Context,
    private val time: TimeSource,
    accounts: AccountRepository,
    memory: GroupMemoryRepository,
    recorder: GroupWeekRecorder,
    settings: SettingsRepository,
    wrapNotifier: WrapNotifier,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    /** From the route `RecapRoute(year, month, week)`: a week (its Monday, yyyymmdd), else month 0 = the whole year. */
    val period: RecapPeriod = run {
        val year = checkNotNull(savedState.get<Int>("year")) { "RecapRoute needs a year" }
        val month = savedState.get<Int>("month") ?: 0
        val week = (savedState.get<Int>("week") ?: 0).let(GroupWeeks::date)
        when {
            week != null -> RecapPeriod.Week(GroupWeeks.monday(week))
            month == 0 -> RecapPeriod.Year(year)
            else -> RecapPeriod.Month(YearMonth.of(year, month))
        }
    }

    private val zone: ZoneId = ZoneId.systemDefault()

    /** Today, checked once a minute: a wrap opened on Sunday evening stops saying "so far" at midnight. */
    private val today = flow {
        while (true) {
            emit(Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate())
            delay(60_000)
        }
    }.distinctUntilChanged()

    /** A week's study groups as saved on the phone for the signed-in account (step 19). */
    private val groupWeeks = combine(accounts.account, memory.groupWeeks) { account, weeks ->
        val week = (period as? RecapPeriod.Week)?.let { GroupWeeks.number(it.monday) }
        if (account == null || week == null) emptyList() else weeks.filter { it.uid == account.uid && it.monday == week }
    }

    val state: StateFlow<RecapUi> = combine(
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        freezes.observeFrozenDays(),
        groupWeeks,
        today,
    ) { history, frozen, groups, today ->
        val recap = calculator.of(history, period, today, zone, frozen)
        if (recap == null) RecapUi.Empty(recapTitle(period))
        else RecapUi.Ready(
            title = recapTitle(period),
            subtitle = recapSpan(period, recap.through) + if (recap.inProgress) " · so far" else "",
            cards = recapCards(recap, zone, groups),
            sticker = totalsSticker(recap),
        )
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecapUi.Loading)

    init {
        (period as? RecapPeriod.Week)?.let { week ->
            viewModelScope.launch {
                val monday = week.monday
                val number = GroupWeeks.number(monday)
                // Opened: Progress stops offering it, and its notification goes.
                val s = settings.settings.first()
                if (number > s.wrapSeenWeek) settings.setWrapSeenWeek(number)
                if (number == s.wrapNotifiedWeek) wrapNotifier.cancel()
                // This week's or last week's groups, read again (a server read; nothing without a connection).
                val thisMonday = GroupWeeks.monday(Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate())
                if (monday == thisMonday || monday == thisMonday.minusDays(7)) recorder.refresh(monday, zone)
            }
        }
    }

    /** The sticker's ink, kept like the page's other choices across a rotation or process death. */
    val ink: StateFlow<StickerInk> = savedState.getStateFlow(KEY_INK, StickerInk.Light.name)
        .map { name -> StickerInk.entries.firstOrNull { it.name == name } ?: StickerInk.Light }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StickerInk.Light)

    fun pickInk(ink: StickerInk) {
        clearSaved()
        savedState[KEY_INK] = ink.name
    }

    // ---- sticker editor (the studio's, over the user's own photo or video) ----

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

    // ---- sharing and saving (one at a time) ----

    private val _share = MutableStateFlow<ShareUi>(ShareUi.Idle)
    val share: StateFlow<ShareUi> = _share.asStateFlow()
    private var job: Job? = null

    /** What Save was asked to make, to retry once Android 8–9 grants the storage permission. */
    private var pendingSave: (() -> Unit)? = null

    private val _shareIntents = Channel<Intent>(Channel.BUFFERED)

    /** One-off: the screen starts each of these (Instagram, WhatsApp or the share sheet). */
    val shareRequests: Flow<Intent> = _shareIntents.receiveAsFlow()

    fun shareCard(index: Int, target: ShareTarget) {
        val card = cardAt(index) ?: return
        share(recapFileName(period, "${index + 1}", "png"), target) { path -> cardMaker.make(card, path) }
    }

    fun saveCard(index: Int) {
        val card = cardAt(index) ?: return
        save({ saveCard(index) }, recapFileName(period, "${index + 1}", "png")) { path -> cardMaker.make(card, path) }
    }

    /** The sticker alone (see-through PNG) or, in the editor, over the picked photo or video. */
    fun shareSticker(target: ShareTarget) {
        val request = stickerRequest() ?: return
        share(recapFileName(period, "sticker", request.extension), target) { path -> stickerMaker.make(request, path, ::progress) }
    }

    fun saveSticker() {
        val request = stickerRequest() ?: return
        save(::saveSticker, recapFileName(period, "sticker", request.extension)) { path -> stickerMaker.make(request, path, ::progress) }
    }

    /** Android 8–9: the storage permission was granted, so the Save that asked for it runs again. */
    fun retrySave() {
        pendingSave?.invoke()
    }

    fun storagePermissionDenied() {
        _share.value = ShareUi.PermissionDenied
    }

    /** The share sheet's fallback when the chosen app can't be opened after all. */
    fun chooser(intent: Intent): Intent = shareIntents.chooser(intent)

    /** A "Saved to Pictures/Stoic ✓" line goes away once something else is picked. */
    fun clearSaved() {
        if (_share.value is ShareUi.Saved) _share.value = ShareUi.Idle
    }

    private fun progress(p: Float) {
        _share.value = ShareUi.Making(p)
    }

    private fun share(name: String, target: ShareTarget, make: suspend (String) -> Unit) {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _share.value = ShareUi.Making(0f)
            when (val outcome = shareStory.shareNamed(name, make)) {
                is ShareOutcome.Ready -> {
                    _share.value = ShareUi.Idle
                    _shareIntents.send(shareIntents.forFile(outcome.path, target))
                }
                ShareOutcome.Failed -> _share.value = ShareUi.Failed
            }
        }
    }

    private fun save(again: () -> Unit, name: String, make: suspend (String) -> Unit) {
        if (job?.isActive == true) return
        pendingSave = again
        job = viewModelScope.launch {
            _share.value = ShareUi.Making(0f)
            _share.value = when (val outcome = saveStory.saveNamed(name, make)) {
                is SaveOutcome.Saved -> ShareUi.Saved(outcome.location)
                SaveOutcome.NeedsPermission -> ShareUi.NeedsPermission
                SaveOutcome.Failed -> ShareUi.Failed
            }
        }
    }

    private fun cardAt(index: Int): RecapCard? = (state.value as? RecapUi.Ready)?.cards?.getOrNull(index)

    private fun stickerRequest(): StickerRequest? {
        val ready = state.value as? RecapUi.Ready ?: return null
        val editing = _editor.value
        return StickerRequest(
            // Not one session's sticker: the file names come from the recap instead.
            sessionId = 0,
            sessionStartMillis = 0,
            layout = StickerLayout.Totals,
            ink = ink.value,
            content = ready.sticker,
            background = editing?.background ?: StickerBackground.None,
            frame = editing?.frame ?: StickerFrame.Story,
            placement = editing?.placement ?: StickerPlacement(),
        )
    }

    private companion object {
        const val KEY_INK = "sticker_ink"
    }
}
