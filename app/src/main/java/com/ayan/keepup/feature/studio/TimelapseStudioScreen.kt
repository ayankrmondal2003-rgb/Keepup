package com.ayan.keepup.feature.studio

import com.ayan.keepup.core.designsystem.component.stoic.StoicToggle
import androidx.compose.foundation.selection.toggleable
import android.Manifest
import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.ChoiceChip
import com.ayan.keepup.core.designsystem.component.stoic.RoundIconButton
import com.ayan.keepup.core.designsystem.component.stoic.ScoreRing
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextInputDialog
import com.ayan.keepup.core.designsystem.component.stoic.stoicCard
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.KitFill
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.LightBarIconsWhileShown
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.domain.usecase.ReviewSession
import kotlinx.coroutines.launch

/**
 * The Time-lapse studio of one session (drawings 04b–04f), opened after Stop and from the Studio
 * tab. While the time-lapse is being made it shows "Creating your time-lapse" (04b); then the
 * carousel of templates, the session's numbers, the category and "Share video", which opens the
 * share sheet (04e). A session that was just recorded may first show the celebration (04f).
 */
@Composable
fun TimelapseStudioScreen(onLeave: () -> Unit, onOpenJourney: () -> Unit, viewModel: TimelapseStudioViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val milestones by viewModel.milestones.collectAsStateWithLifecycle()
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    val share by viewModel.share.collectAsStateWithLifecycle()
    val postPhoto by viewModel.postPhoto.collectAsStateWithLifecycle()
    val stickerContent by viewModel.stickerContent.collectAsStateWithLifecycle()
    val stickerStyle by viewModel.stickerStyle.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val editorPhoto by viewModel.editorPhoto.collectAsStateWithLifecycle()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    // Android 8–9 only: saving into the gallery needs the storage permission, asked on Save MP4.
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.save() else viewModel.storagePermissionDenied()
    }
    LaunchedEffect(share) {
        if (share == ShareUi.NeedsPermission) askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
    // Start what the view model prepared; if that app can't be opened after all, the share sheet.
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.shareRequests.collect { intent ->
            try {
                context.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                context.startActivity(viewModel.chooser(intent))
            }
        }
    }

    // Sticker editor backgrounds: the system photo picker (no permission needed) or the camera app.
    val pickers = rememberBackgroundPickers(viewModel::pickBackground)
    val onTakePhoto = pickers.takePhoto
    val onPickMedia = pickers.pickMedia

    BackHandler {
        when {
            sheetOpen -> sheetOpen = false
            editor != null -> viewModel.closeEditor()
            else -> viewModel.leave(onLeave)
        }
    }

    Box(Modifier.fillMaxSize().stoicPage()) {
        when (val s = state) {
            TimelapseStudioUiState.Loading -> Unit
            TimelapseStudioUiState.Missing -> LaunchedEffect(Unit) { onLeave() } // it was discarded
            is TimelapseStudioUiState.Ready -> when (val t = s.timelapse) {
                is TimelapseUi.Done -> StudioContent(
                    state = s,
                    timelapsePath = t.path,
                    postPhoto = postPhoto,
                    share = share,
                    stickerContent = stickerContent,
                    stickerLayout = stickerStyle.first,
                    stickerInk = stickerStyle.second,
                    onPickStickerLayout = viewModel::pickStickerLayout,
                    onPickStickerInk = viewModel::pickStickerInk,
                    onSave = viewModel::save,
                    onOpenEditor = viewModel::openEditor,
                    onSetTitle = viewModel::setTitle,
                    onSetNote = viewModel::setNote,
                    onShareWithFollowers = viewModel::setShareWithFollowers,
                    milestones = milestones,
                    onMilestoneSticker = viewModel::useMilestoneSticker,
                    onOpenJourney = onOpenJourney,
                    onPickTab = viewModel::pickTab,
                    onPickTemplate = viewModel::pickTemplate,
                    onPickPostTemplate = viewModel::pickPostTemplate,
                    onPickCategory = viewModel::pickCategory,
                    onShare = { sheetOpen = true },
                    onDiscard = { confirmDiscard = true },
                    onBack = { viewModel.leave(onLeave) },
                )
                is TimelapseUi.Making -> CreatingPage(s.subtitle, onBack = { viewModel.leave(onLeave) }) {
                    CreatingTimelapse(
                        title = "Creating your time-lapse",
                        line = s.creatingLine,
                        // Before the export starts (waiting for another one): nothing made yet.
                        progress = t.progress ?: 0f,
                        note = "Keep Stoic open while it's made. Your recording stays private until you share.",
                        thumbnailPath = s.thumbnailPath,
                        footer = { DiscardLink({ confirmDiscard = true }) },
                    )
                }
                is TimelapseUi.Failed -> CreatingPage(s.subtitle, onBack = { viewModel.leave(onLeave) }) {
                    CreatingTimelapse(
                        title = "Couldn't make your time-lapse",
                        line = s.creatingLine,
                        progress = null,
                        note = t.message,
                        thumbnailPath = s.thumbnailPath,
                        action = "Try again" to viewModel::retryTimelapse,
                        footer = { DiscardLink({ confirmDiscard = true }) },
                    )
                }
                TimelapseUi.NoVideo -> CreatingPage(s.subtitle, onBack = { viewModel.leave(onLeave) }) {
                    CreatingTimelapse(
                        title = "No video to share",
                        line = s.creatingLine,
                        progress = null,
                        note = "No video of this session was saved, but every minute still counts.",
                        thumbnailPath = s.thumbnailPath,
                        action = "Done" to { viewModel.leave(onLeave) },
                        footer = { DiscardLink({ confirmDiscard = true }) },
                    )
                }
            }
        }

        val ready = state as? TimelapseStudioUiState.Ready
        val editing = editor
        if (editing != null && ready != null && ready.timelapse is TimelapseUi.Done) {
            StickerEditor(
                editor = editing,
                photo = editorPhoto,
                layout = stickerStyle.first,
                ink = stickerStyle.second,
                content = stickerContent,
                shareMessage = shareMessage(share),
                busy = share is ShareUi.Making,
                onPickMedia = onPickMedia,
                onTakePhoto = onTakePhoto,
                onPickFrame = viewModel::pickFrame,
                onMove = viewModel::moveSticker,
                onShare = { sheetOpen = true },
                onClose = viewModel::closeEditor,
            )
        }
        // The share sheet: scrim fades, sheet slides up from the bottom.
        AnimatedVisibility(sheetOpen && ready != null, enter = fadeIn(), exit = fadeOut()) {
            LightBarIconsWhileShown(bottomSheet = true)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(StoicColors.ScrimShare)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { sheetOpen = false },
            )
        }
        AnimatedVisibility(
            sheetOpen && ready != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            if (ready != null) {
                val sticker = editor
                val post = if (sticker != null) sticker.background !is StickerBackground.Video else ready.tab == StudioTab.Post
                ShareSheet(
                    title = when {
                        sticker != null -> "Share with your sticker"
                        post -> "Share your post"
                        else -> "Share your time-lapse"
                    },
                    subtitle = when {
                        sticker != null -> "${ready.content.title} · ${if (post) "PNG" else "MP4"} · ${sticker.frame.label.substringAfter("· ")}"
                        post -> "${ready.content.title} · PNG · 4:5"
                        else -> "${ready.content.title} · MP4 · 9:16 · ${ready.clipSeconds}s"
                    },
                    destinations = if (post) POST_DESTINATIONS else VIDEO_DESTINATIONS,
                    onPick = { target ->
                        sheetOpen = false
                        viewModel.shareTo(target)
                    },
                    onSave = {
                        sheetOpen = false
                        viewModel.save()
                    },
                    onClose = { sheetOpen = false },
                )
            }
        }

        // What a session that was just recorded reached (T6), once, when the studio itself shows
        // (after "Creating your time-lapse"), so "Make a sticker" can open the Sticker tab.
        if (celebration.isNotEmpty() && ready?.timelapse is TimelapseUi.Done) {
            CelebrationDialog(
                cards = celebration,
                onMakeSticker = { viewModel.dismissCelebration(makeSticker = true) },
                onDismiss = { viewModel.dismissCelebration(makeSticker = false) },
            )
        }

        if (confirmDiscard && ready != null) {
            StoicConfirmDialog(
                title = "Discard this session?",
                message = "Its video and ${durationPhrase(ready.creditedSeconds)} of focus time will be deleted. This can't be undone.",
                confirmText = "Discard",
                dismissText = "Keep it",
                onConfirm = {
                    confirmDiscard = false
                    viewModel.discard(onLeave)
                },
                onDismiss = { confirmDiscard = false },
            )
        }
    }
}

/** Creating, failed and no video (drawing 04b): the studio's head above [content]. */
@Composable
internal fun CreatingPage(subtitle: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = StoicSpacing.ScreenHorizontal),
    ) {
        Spacer(Modifier.height(14.dp))
        StudioHead(subtitle, onBack)
        Box(Modifier.weight(1f)) { content() }
    }
}

/**
 * The Time-lapse studio (drawings 04c, 04d): the head with the clip's length, Video / Photo post /
 * Sticker, the carousel of the tab's choices with chips under it, the session's numbers, focus
 * quality, what it reached, title / note / journey, the category and "Discard session"; "Share"
 * and a round "Save to your gallery" button stay at the bottom over a fade.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioContent(
    state: TimelapseStudioUiState.Ready,
    timelapsePath: String,
    postPhoto: ImageBitmap?,
    share: ShareUi,
    stickerContent: StickerContent?,
    stickerLayout: StickerLayout,
    stickerInk: StickerInk,
    onPickStickerLayout: (StickerLayout) -> Unit,
    onPickStickerInk: (StickerInk) -> Unit,
    onSave: () -> Unit,
    onOpenEditor: () -> Unit,
    onSetTitle: (String) -> Unit,
    onSetNote: (String) -> Unit,
    milestones: List<MilestoneCard>,
    onMilestoneSticker: (String) -> Unit,
    onOpenJourney: () -> Unit,
    onPickTab: (StudioTab) -> Unit,
    onPickTemplate: (VideoTemplate) -> Unit,
    onPickPostTemplate: (PostTemplate) -> Unit,
    onPickCategory: (String) -> Unit,
    onShare: () -> Unit,
    onDiscard: () -> Unit,
    onBack: () -> Unit,
    onShareWithFollowers: (Boolean) -> Unit = {},
) {
    var addingCategory by rememberSaveable { mutableStateOf(false) }
    var editingTitle by rememberSaveable { mutableStateOf(false) }
    var editingNote by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    // The Share row: 22 dp from the bottom edge, or 12 dp above the system buttons.
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val actionsBottom = maxOf(navBottom + 12.dp, 22.dp)
    val message = shareMessage(share)
    val layouts = stickerLayouts(stickerContent, milestones.isNotEmpty())

    Box(Modifier.fillMaxSize()) {
        // One scroll below the status bar, as on the other pages.
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(scroll),
        ) {
            Spacer(Modifier.height(14.dp))
            StudioHead(state.subtitle, onBack, Modifier.padding(horizontal = StoicSpacing.ScreenHorizontal), pill = clipLabel(state.clipSeconds))
            Spacer(Modifier.height(16.dp))
            SegmentedChips(
                listOf("Video", "Photo post", "Sticker"),
                selectedIndex = state.tab.ordinal,
                onSelect = { onPickTab(StudioTab.entries[it]) },
                height = 44.dp,
                modifier = Modifier.padding(horizontal = StoicSpacing.ScreenHorizontal),
            )
            Spacer(Modifier.height(14.dp))
            when (state.tab) {
                StudioTab.Video -> TemplateCarousel(
                    count = VideoTemplate.entries.size,
                    selected = state.template.ordinal,
                    onSelect = { onPickTemplate(VideoTemplate.entries[it]) },
                    centreSize = VIDEO_CENTRE,
                    label = "Video templates",
                    side = { i, m -> TemplateStill(state.thumbnailPath, VideoTemplate.entries[i], state.content, m) },
                ) { m -> TemplatePreview(timelapsePath, state.thumbnailPath, state.template, state.content, m) }
                StudioTab.Post -> TemplateCarousel(
                    count = PostTemplate.entries.size,
                    selected = state.postTemplate.ordinal,
                    onSelect = { onPickPostTemplate(PostTemplate.entries[it]) },
                    centreSize = POST_CENTRE,
                    label = "Photo post templates",
                    side = { i, m -> PostPicture(postPhoto, PostTemplate.entries[i], state.content, m) },
                ) { m ->
                    PostPicture(postPhoto, state.postTemplate, state.content, m.semantics { contentDescription = "${state.postTemplate.label} photo post preview" })
                }
                StudioTab.Sticker -> TemplateCarousel(
                    count = layouts.size,
                    selected = layouts.indexOf(stickerLayout).coerceAtLeast(0),
                    onSelect = { onPickStickerLayout(layouts[it]) },
                    centreSize = POST_CENTRE,
                    label = "Sticker layouts",
                    side = { i, m -> StickerStage(postPhoto, layouts[i], stickerInk, stickerContent, m) },
                ) { m -> StickerStage(postPhoto, stickerLayout, stickerInk, stickerContent, m) }
            }
            // Under the clip (video and photo post come from it): why a 1080p session's clip is 720p.
            state.timelapseNote?.takeIf { state.tab != StudioTab.Sticker }?.let { note ->
                Text(
                    note,
                    style = StoicType.Label,
                    color = StoicColors.Soft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StoicSpacing.ScreenHorizontal)
                        .padding(top = 10.dp),
                )
            }
            Column(Modifier.padding(horizontal = StoicSpacing.ScreenHorizontal)) {
                // The chips sit in 48 dp touch areas, so the drawn gaps are 2 dp smaller here.
                Spacer(Modifier.height(6.dp))
                when (state.tab) {
                    StudioTab.Video -> ChipRow(VideoTemplate.entries.map { it.label }, state.template.ordinal) { onPickTemplate(VideoTemplate.entries[it]) }
                    StudioTab.Post -> ChipRow(PostTemplate.entries.map { it.label }, state.postTemplate.ordinal) { onPickPostTemplate(PostTemplate.entries[it]) }
                    StudioTab.Sticker -> StickerChoices(layouts, stickerLayout, stickerInk, onPickStickerLayout, onPickStickerInk)
                }
                Spacer(Modifier.height(14.dp))
                StatsCard(state)
                state.quality?.let {
                    Spacer(Modifier.height(10.dp))
                    QualityCard(it)
                }
                if (milestones.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    MilestonesCard(milestones) { key ->
                        onMilestoneSticker(key)
                        scope.launch { scroll.animateScrollTo(0) } // show the sticker in the carousel
                    }
                }
                Spacer(Modifier.height(10.dp))
                TitleNoteCard(state, onEditTitle = { editingTitle = true }, onEditNote = { editingNote = true }, onEditJourney = onOpenJourney, onShare = onShareWithFollowers)
                state.warning?.let { warning ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        warning,
                        style = StoicType.Body,
                        color = StoicColors.Ink,
                        modifier = Modifier.fillMaxWidth().stoicCard(StoicShapes.Card, rim = true).padding(16.dp),
                    )
                }
                Spacer(Modifier.height(22.dp))
                Text("Category", style = StoicType.CardTitle, color = StoicColors.Ink, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.categories.forEach { name ->
                        ChoiceChip(name, selected = name.equals(state.category, ignoreCase = true), onClick = { onPickCategory(name) })
                    }
                    ChoiceChip("+ Add", selected = false, onClick = { addingCategory = true })
                }
                Spacer(Modifier.height(12.dp))
                DiscardLink(onDiscard, Modifier.align(Alignment.CenterHorizontally))
                // Room for the Share row (and its message) at the bottom.
                // Room for the line above the buttons: 25 dp, and 17 more for its second line.
                val messageSpace = if (message == null) 0.dp else 25.dp + 17.dp * message.count { it == '\n' }
                Spacer(Modifier.height(actionsBottom + 56.dp + 32.dp + messageSpace))
            }
        }

        StudioActions(
            tab = state.tab,
            message = message,
            busy = share is ShareUi.Making,
            canSticker = stickerContent != null,
            bottom = actionsBottom,
            onShare = onShare,
            onSave = onSave,
            onOpenEditor = onOpenEditor,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (editingTitle) {
        StoicTextInputDialog(
            title = "Session title",
            label = "Title",
            placeholder = state.automaticTitle,
            confirmText = "Save",
            maxLength = ReviewSession.MAX_TITLE_LENGTH,
            onConfirm = { title ->
                editingTitle = false
                onSetTitle(title)
            },
            onDismiss = { editingTitle = false },
            initial = if (state.ownTitle) state.title else "",
            allowBlank = true,
            helper = "Leave it empty for “${state.automaticTitle}”.",
        )
    }
    if (editingNote) {
        StoicTextInputDialog(
            title = "Session note",
            label = "Note",
            placeholder = "Finished chapter 4 and two past papers",
            confirmText = "Save",
            maxLength = ReviewSession.MAX_NOTE_LENGTH,
            onConfirm = { note ->
                editingNote = false
                onSetNote(note)
            },
            onDismiss = { editingNote = false },
            initial = state.note.orEmpty(),
            allowBlank = true,
            capitalization = KeyboardCapitalization.Sentences,
            singleLine = false,
            helper = "Shown on your video, photo post and Line sticker.",
        )
    }

    if (addingCategory) {
        AddCategoryDialog(
            onAdd = { name ->
                addingCategory = false
                onPickCategory(name)
            },
            onDismiss = { addingCategory = false },
        )
    }
}

/**
 * The bottom of the studio (drawing 04c): the page fades into the background, then the main button
 * (Sage, 56) and a round 56 dp "Save to your gallery" button (README "New behaviour" 6); a line
 * above them while a file is made or once it is saved.
 */
@Composable
private fun StudioActions(
    tab: StudioTab,
    message: String?,
    busy: Boolean,
    canSticker: Boolean,
    bottom: Dp,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StoicColors.current
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                // Clear at the top, the page's background from 58 dp down.
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to colors.Background, startY = 0f, endY = 58.dp.toPx()))
            }
            .padding(start = StoicSpacing.ScreenHorizontal, end = StoicSpacing.ScreenHorizontal, top = 48.dp, bottom = bottom),
    ) {
        if (message != null) {
            Text(message, style = StoicType.Label, color = StoicColors.Soft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        val (label, saveLabel) = when (tab) {
            StudioTab.Video -> "Share video" to "Save MP4 to your gallery"
            StudioTab.Post -> "Share post" to "Save PNG to your gallery"
            StudioTab.Sticker -> "Add to a photo or video" to "Save sticker PNG to your gallery"
        }
        val enabled = !busy && (tab != StudioTab.Sticker || canSticker)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            StoicButton(
                label,
                if (tab == StudioTab.Sticker) onOpenEditor else onShare,
                Modifier.weight(1f),
                height = 56.dp,
                enabled = enabled,
                leading = {
                    Icon(
                        if (tab == StudioTab.Sticker) StoicIcons.kit(KitIcon.Photo, 21f, 1.9f) else StoicIcons.kit(KitIcon.Share, 21f, 1.9f),
                        contentDescription = null,
                        tint = StoicColors.OnPrimary,
                    )
                },
            )
            RoundIconButton(StoicIcons.kit(KitIcon.Download, 23f, 1.6f), saveLabel, onSave, size = 56.dp, raised = true, enabled = enabled)
        }
    }
}

/** A row of equal chips (the four video or post templates under the carousel). */
@Composable
private fun ChipRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            ChoiceChip(label, selected = i == selected, onClick = { onSelect(i) }, modifier = Modifier.weight(1f), fillWidth = true)
        }
    }
}

/**
 * The sticker layouts to offer: Milestone only when the session reached one (T4), the Focus chart
 * only when it has a timeline (T5), never Totals (a recap's sticker, T9).
 */
private fun stickerLayouts(content: StickerContent?, hasMilestone: Boolean): List<StickerLayout> =
    StickerLayout.entries.filter {
        when (it) {
            StickerLayout.Milestone -> hasMilestone
            StickerLayout.FocusChart -> content?.blocks != null
            StickerLayout.Totals -> false
            else -> true
        }
    }

/** The Sticker tab's choices under the carousel (not drawn): the layouts as chips, then Light / Dark ink. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StickerChoices(
    layouts: List<StickerLayout>,
    layout: StickerLayout,
    ink: StickerInk,
    onPickLayout: (StickerLayout) -> Unit,
    onPickInk: (StickerInk) -> Unit,
) {
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        layouts.forEach { choice -> ChoiceChip(choice.label, selected = choice == layout, onClick = { onPickLayout(choice) }) }
    }
    Spacer(Modifier.height(16.dp))
    Text("Ink", style = StoicType.CardTitle, color = StoicColors.Ink, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(8.dp))
    ChipRow(listOf("Light ink", "Dark ink"), ink.ordinal) { onPickInk(StickerInk.entries[it]) }
}

/**
 * The session's title and note (T3) and its journey (T4), drawing 04d: 66 dp rows in a card, a
 * small label over the value and a sage action. Title and note open their dialogs; the journey row
 * opens the journey page.
 */
@Composable
private fun TitleNoteCard(
    state: TimelapseStudioUiState.Ready,
    onEditTitle: () -> Unit,
    onEditNote: () -> Unit,
    onEditJourney: () -> Unit,
    onShare: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth().stoicCard(StoicShapes.Card).padding(horizontal = 16.dp)) {
        EditRow(
            label = if (state.ownTitle) "Title" else "Title · automatic",
            value = state.title,
            placeholder = false,
            action = "Edit",
            onClick = onEditTitle,
        )
        StoicDivider()
        EditRow(
            // S2: the note never goes to followers; say so while the session is shared.
            label = if (state.sharing?.shared == true) "Note · only you see it" else "Note",
            value = state.note ?: "What did you get done?",
            placeholder = state.note == null,
            action = if (state.note == null) "Add" else "Edit",
            onClick = onEditNote,
        )
        StoicDivider()
        EditRow(
            label = "Journey",
            value = state.journeyLine ?: state.journeyName?.let { "Not part of $it" } ?: "Count the days to an exam or goal",
            placeholder = state.journeyLine == null,
            action = if (state.journeyName == null) "Set up" else "Edit",
            onClick = onEditJourney,
        )
        state.sharing?.let { sharing ->
            StoicDivider()
            ShareRow(sharing, onShare)
            // S3: who gave kudos, with the list a tap away (only while the session is shared).
            val kudos = sharing.kudos?.takeIf { sharing.shared && it.people.isNotEmpty() }
            if (kudos != null) {
                var listOpen by rememberSaveable { mutableStateOf(false) }
                StoicDivider()
                com.ayan.keepup.feature.feed.KudosRow(kudos) { listOpen = true }
                if (listOpen) com.ayan.keepup.feature.feed.KudosListDialog(kudos, state.title) { listOpen = false }
            }
        }
    }
}

/** S2: "Shared with followers" + when they see it; the whole row is the switch. */
@Composable
private fun ShareRow(sharing: StudioSharingUi, onShare: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .toggleable(value = sharing.shared, role = Role.Switch, onValueChange = onShare)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Shared with followers", style = StoicType.ListValue, color = StoicColors.Ink)
            Text(sharing.line, style = StoicType.Label, color = StoicColors.Soft, modifier = Modifier.padding(top = 2.dp))
        }
        StoicToggle(checked = sharing.shared, onCheckedChange = null)
    }
}

/**
 * What the session reached (T4; not drawn): one row per milestone or new record, its badge in a
 * sage ring ("2h", a star for a record). Tapping a row makes it the sticker.
 */
@Composable
private fun MilestonesCard(cards: List<MilestoneCard>, onSticker: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().stoicCard(StoicShapes.Card, tinted = true, rim = true)) {
        cards.forEachIndexed { i, card ->
            if (i > 0) StoicDivider(Modifier.padding(horizontal = 16.dp))
            val record = card.kind == MilestoneCard.Kind.RECORD
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 66.dp)
                    .clickable(role = Role.Button, onClickLabel = "Make a sticker of ${card.title}") { onSticker(card.key) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(StoicShapes.Pill)
                        .background(StoicColors.BadgeFill)
                        .border(2.dp, StoicColors.Accent, StoicShapes.Pill),
                    contentAlignment = Alignment.Center,
                ) {
                    if (record) Icon(StoicIcons.kitFilled(KitFill.Star, 18f), contentDescription = null, tint = StoicColors.Accent)
                    else Text(card.badge, style = StoicType.LabelStrong, color = StoicColors.Accent, maxLines = 1)
                }
                Column(Modifier.weight(1f)) {
                    Text(if (record) "New record" else "Milestone", style = StoicType.Label, color = StoicColors.Accent)
                    Text(card.title, style = StoicType.RowTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(card.detail, style = StoicType.Label, color = StoicColors.Soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text("Sticker", style = StoicType.LinkSmall, color = StoicColors.Accent)
            }
        }
    }
}

@Composable
private fun EditRow(label: String, value: String, placeholder: Boolean, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(role = Role.Button, onClickLabel = "$action $label", onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = StoicType.Label, color = StoicColors.Muted)
            Text(
                value,
                style = StoicType.ListValue,
                color = if (placeholder) StoicColors.Soft else StoicColors.Ink,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(action, style = StoicType.LinkSmall, color = StoicColors.Accent)
    }
}

/** Focus time, pauses and break minutes in three columns with lines between them (drawing 04c). */
@Composable
private fun StatsCard(state: TimelapseStudioUiState.Ready) {
    Row(
        Modifier
            .fillMaxWidth()
            .stoicCard(StoicShapes.Card)
            .height(IntrinsicSize.Min)
            .padding(16.dp),
    ) {
        listOf(
            state.content.focusShort to "Focus time",
            state.content.pauses.toString() to pausesLabel(state.content.pauses),
            state.content.breakMinutes.toString() to "Break (min)",
        ).forEachIndexed { i, (value, label) ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(StoicColors.DividerSoft))
            Column(Modifier.weight(1f).padding(start = if (i > 0) 16.dp else 0.dp)) {
                Text(value, style = StoicType.StatValue, color = StoicColors.Ink, maxLines = 1)
                Text(label, style = StoicType.Label, color = StoicColors.Muted, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/**
 * Focus quality (T8, drawing 04c): the score in a 62 dp ring, "Focus quality" with "How it works",
 * the words and the facts behind them, on a tinted card. "How it works" shows one line on how the
 * score is made.
 */
@Composable
private fun QualityCard(quality: FocusQualityUi) {
    var explained by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .stoicCard(StoicShapes.Card, tinted = true)
            .clickable(role = Role.Button, onClickLabel = if (explained) "Hide how it works" else "How focus quality works") { explained = !explained }
            .padding(15.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(scoreFraction(quality.score)) {
                Text(quality.score, style = StoicType.StudioTitle, color = StoicColors.Ink, maxLines = 1)
            }
            Column(Modifier.weight(1f)) {
                // The link sits beside the small label, so the facts below get the whole width.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Focus quality", style = StoicType.Label, color = StoicColors.Muted)
                    Text(if (explained) "Hide" else "How it works", style = StoicType.LabelMedium, color = StoicColors.Accent)
                }
                Text(quality.words, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                Text(quality.detail, style = StoicType.Label, color = StoicColors.Soft, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
            }
        }
        if (explained) {
            Text(QUALITY_EXPLAINER, style = StoicType.Label, color = StoicColors.Soft, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun AddCategoryDialog(onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    StoicTextInputDialog(
        title = "New category",
        label = "Name",
        placeholder = "e.g. Physics",
        confirmText = "Add",
        maxLength = ReviewSession.MAX_CATEGORY_LENGTH,
        onConfirm = onAdd,
        onDismiss = onDismiss,
        capitalization = KeyboardCapitalization.Sentences,
    )
}

/** "Discard session": a quiet link, 48 dp tall (drawing 04d). */
@Composable
private fun DiscardLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = StoicSpacing.MinTouchTarget).clip(StoicShapes.Pill).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("Discard session", style = StoicType.BodySmallMedium, color = StoicColors.Muted)
    }
}

/** The line above the share button while a file is made or after it is saved (also on the recap page, T9). */
internal fun shareMessage(share: ShareUi): String? = when (share) {
    ShareUi.Idle, ShareUi.NeedsPermission -> null
    is ShareUi.Making -> "Making it… ${(share.progress * 100).toInt()}% · keep Stoic open"
    is ShareUi.Saved -> if (share.in720) "Saved to ${share.location} ✓\n$MADE_IN_720_LINE" else "Saved to ${share.location} ✓"
    ShareUi.SharedIn720 -> MADE_IN_720_LINE
    ShareUi.PermissionDenied -> "Stoic needs storage access to save into your gallery."
    ShareUi.Failed -> "Couldn't make the video. Please try again."
}
