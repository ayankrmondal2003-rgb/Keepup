package com.ayan.keepup.feature.studio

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.ChoiceChip
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedStyle
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextField
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextInputDialog
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.core.designsystem.component.SessionPhoto
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.ayan.keepup.domain.usecase.ReviewSession
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout

/**
 * The Time-lapse studio of one session (Figma "03 · Templates"), opened after Stop and
 * from the Studio tab. While the time-lapse is being made it shows "Creating your
 * time-lapse" (03a); then the preview, the session's numbers, the four video templates,
 * the category (not in Figma) and "Share video", which opens the share sheet (03c).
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

    Box(Modifier.fillMaxSize().background(StoicColors.Background)) {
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
                    onSaveSticker = viewModel::save,
                    onOpenEditor = viewModel::openEditor,
                    onSetTitle = viewModel::setTitle,
                    onSetNote = viewModel::setNote,
                    milestones = milestones,
                    onMilestoneSticker = viewModel::useMilestoneSticker,
                    onOpenJourney = onOpenJourney,
                    onPickTab = viewModel::pickTab,
                    onPickTemplate = viewModel::pickTemplate,
                    onPickPostTemplate = viewModel::pickPostTemplate,
                    onPickCategory = viewModel::pickCategory,
                    onShare = { sheetOpen = true },
                    onDiscard = { confirmDiscard = true },
                )
                is TimelapseUi.Making -> WithDiscardLink({ confirmDiscard = true }) {
                    CreatingTimelapse(
                        title = "Creating your time-lapse",
                        line = s.creatingLine,
                        // Before the export starts (waiting for another one): an empty bar.
                        progress = t.progress ?: 0f,
                        note = "Keep Stoic open while it's made. Your recording stays private until you share.",
                    )
                }
                is TimelapseUi.Failed -> WithDiscardLink({ confirmDiscard = true }) {
                    CreatingTimelapse(
                        title = "Couldn't make your time-lapse",
                        line = s.creatingLine,
                        progress = null,
                        note = t.message,
                        action = "Try again" to viewModel::retryTimelapse,
                    )
                }
                TimelapseUi.NoVideo -> WithDiscardLink({ confirmDiscard = true }) {
                    CreatingTimelapse(
                        title = "No video to share",
                        line = s.creatingLine,
                        progress = null,
                        note = "No video of this session was saved, but every minute still counts.",
                        action = "Done" to { viewModel.leave(onLeave) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioContent(
    state: TimelapseStudioUiState.Ready,
    timelapsePath: String,
    postPhoto: ImageBitmap?,
    share: ShareUi,
    stickerContent: StickerContent?,
    stickerLayout: StickerLayout,
    stickerInk: StickerInk,
    onPickStickerLayout: (StickerLayout) -> Unit,
    onPickStickerInk: (StickerInk) -> Unit,
    onSaveSticker: () -> Unit,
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
) {
    var addingCategory by rememberSaveable { mutableStateOf(false) }
    var editingTitle by rememberSaveable { mutableStateOf(false) }
    var editingNote by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = StoicSpacing.ScreenHorizontal),
        ) {
            Spacer(Modifier.height(12.dp))
            // Title, subtitle and the "18s clip" pill.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Time-lapse studio", style = StoicType.StudioTitle, color = StoicColors.Ink)
                    Spacer(Modifier.height(3.dp))
                    Text(state.subtitle, style = StoicType.BodySmall, color = StoicColors.MutedForm)
                }
                PillBadge(clipLabel(state.clipSeconds), compact = true)
            }
            Spacer(Modifier.height(12.dp))
            val post = state.tab == StudioTab.Post
            val sticker = state.tab == StudioTab.Sticker
            SegmentedChips(
                listOf("Video", "Photo post", "Sticker"),
                selectedIndex = state.tab.ordinal,
                onSelect = { onPickTab(StudioTab.entries[it]) },
                style = SegmentedStyle.Solid,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().height(340.dp).clip(StoicShapes.Stage).background(StoicColors.TintStage),
                contentAlignment = Alignment.Center,
            ) {
                if (sticker) {
                    StickerStage(postPhoto, stickerLayout, stickerInk, stickerContent, Modifier.size(POST_WIDTH, POST_HEIGHT))
                } else if (post) {
                    PostPicture(
                        postPhoto, state.postTemplate, state.content,
                        Modifier.size(POST_WIDTH, POST_HEIGHT).clip(RoundedCornerShape(14.dp))
                            .semantics { contentDescription = "${state.postTemplate.label} photo post preview" },
                    )
                } else {
                    TemplatePreview(timelapsePath, state.thumbnailPath, state.template, state.content)
                }
            }
            Spacer(Modifier.height(12.dp))
            StatsCard(state)
            state.quality?.let {
                Spacer(Modifier.height(8.dp))
                QualityCard(it)
            }
            if (milestones.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                MilestonesCard(milestones) { key ->
                    onMilestoneSticker(key)
                    scope.launch { scroll.animateScrollTo(0) } // show the sticker on the stage
                }
            }
            Spacer(Modifier.height(8.dp))
            TitleNoteCard(state, onEditTitle = { editingTitle = true }, onEditNote = { editingNote = true }, onEditJourney = onOpenJourney)
            Spacer(Modifier.height(12.dp))
            if (sticker) {
                StickerChoices(stickerContent, stickerLayout, stickerInk, milestones.isNotEmpty(), onPickStickerLayout, onPickStickerInk)
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (post) "Post templates" else "Video templates", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f))
                Text(if (post) "${PostTemplate.entries.size} styles · 4:5" else "${VideoTemplate.entries.size} styles · 9:16", style = StoicType.CaptionMedium, color = StoicColors.MutedForm)
            }
            if (!sticker) Spacer(Modifier.height(7.dp))
            if (!sticker) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (post) {
                    PostTemplate.entries.forEach { template ->
                        TemplateTile(template.label, template == state.postTemplate, 56.dp, { onPickPostTemplate(template) }, Modifier.weight(1f)) {
                            PostPicture(postPhoto, template, state.content, Modifier.fillMaxSize())
                        }
                    }
                } else {
                    VideoTemplate.entries.forEach { template ->
                        TemplateTile(template.label, template == state.template, 39.4.dp, { onPickTemplate(template) }, Modifier.weight(1f)) {
                            SessionPhoto(state.thumbnailPath, Modifier.fillMaxSize(), showPlaceholder = false)
                            TemplateOverlay(template, state.content, Modifier.fillMaxSize())
                        }
                    }
                }
            }

            // ---- Not in Figma: category (owner's decision 8), warning, discard ----
            Spacer(Modifier.height(21.dp))
            Text("Category", style = StoicType.SectionTitleSmall, color = StoicColors.Ink)
            Spacer(Modifier.height(7.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                state.categories.forEach { name ->
                    ChoiceChip(name, selected = name.equals(state.category, ignoreCase = true), onClick = { onPickCategory(name) })
                }
                ChoiceChip("+ Add", selected = false, onClick = { addingCategory = true })
            }
            state.warning?.let { warning ->
                Spacer(Modifier.height(14.dp))
                Text(
                    warning,
                    style = StoicType.Body,
                    color = StoicColors.Ink,
                    modifier = Modifier.fillMaxWidth().clip(StoicShapes.Card).background(StoicColors.Tint).padding(12.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            DiscardLink(onDiscard, Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(8.dp))
        }

        // Export actions, fixed at the bottom.
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = StoicSpacing.ScreenHorizontal),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            shareMessage(share)?.let { message ->
                Text(message, style = StoicType.Label, color = StoicColors.MutedForm, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(5.dp))
            when (state.tab) {
                StudioTab.Sticker -> {
                    StoicButton("Add to a photo or video", onOpenEditor, icon = StoicIcons.Photo, enabled = stickerContent != null && share !is ShareUi.Making)
                    Spacer(Modifier.height(8.dp))
                    StoicButton("Save sticker (PNG)", onSaveSticker, color = StoicButtonColor.Soft, height = 44.dp, enabled = stickerContent != null && share !is ShareUi.Making)
                }
                StudioTab.Post -> {
                    StoicButton("Share post", onShare, icon = StoicIcons.Share, enabled = share !is ShareUi.Making)
                    Spacer(Modifier.height(10.dp))
                    Text("PNG · 4:5 portrait", style = StoicType.Label, color = StoicColors.MutedForm)
                }
                StudioTab.Video -> {
                    StoicButton("Share video", onShare, icon = StoicIcons.Share, enabled = share !is ShareUi.Making)
                    Spacer(Modifier.height(10.dp))
                    Text("MP4 · 9:16 vertical", style = StoicType.Label, color = StoicColors.MutedForm)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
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
 * The Sticker tab's choices: the layouts as tiles in rows of four (Milestone only when the session
 * reached one, T4; the Focus chart only when it has a timeline, T5), then Light / Dark ink.
 */
@Composable
private fun StickerChoices(
    content: StickerContent?,
    layout: StickerLayout,
    ink: StickerInk,
    hasMilestone: Boolean,
    onPickLayout: (StickerLayout) -> Unit,
    onPickInk: (StickerInk) -> Unit,
) {
    val layouts = StickerLayout.entries.filter {
        when (it) {
            StickerLayout.Milestone -> hasMilestone
            StickerLayout.FocusChart -> content?.blocks != null
            StickerLayout.Totals -> false // a recap's sticker (T9)
            else -> true
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Sticker layouts", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f))
        Text("${layouts.size} styles · see-through", style = StoicType.CaptionMedium, color = StoicColors.MutedForm)
    }
    Spacer(Modifier.height(7.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        layouts.chunked(TILES_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { choice ->
                    TemplateTile(choice.label, choice == layout, 56.dp, { onPickLayout(choice) }, Modifier.weight(1f)) {
                        // Tiles sit on the dark template base, so they always show the light ink.
                        if (content != null) StickerPicture(choice, StickerInk.Light, content, Modifier.fillMaxSize(), fill = 0.9f)
                    }
                }
                // A short last row keeps the tiles the same width as above.
                repeat(TILES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Text("Ink", style = StoicType.SectionTitleSmall, color = StoicColors.Ink)
    Spacer(Modifier.height(7.dp))
    SegmentedChips(
        listOf("Light ink", "Dark ink"),
        selectedIndex = ink.ordinal,
        onSelect = { onPickInk(StickerInk.entries[it]) },
    )
}

/**
 * The session's title and note (T3; not in Figma, approved as a phone still) and its journey (T4):
 * rows in the stats card's style. Tapping title or note opens its dialog; the journey row opens the
 * journey page.
 */
@Composable
private fun TitleNoteCard(state: TimelapseStudioUiState.Ready, onEditTitle: () -> Unit, onEditNote: () -> Unit, onEditJourney: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.BorderStudio, StoicShapes.Card),
    ) {
        EditRow(
            label = if (state.ownTitle) "Title" else "Title · automatic",
            value = state.title,
            valueStyle = StoicType.RowTitle,
            valueColor = StoicColors.Ink,
            action = "Edit",
            onClick = onEditTitle,
        )
        StoicDivider(Modifier.padding(horizontal = 14.dp), color = StoicColors.BorderStudio)
        EditRow(
            label = "Note",
            value = state.note ?: "What did you get done?",
            valueStyle = StoicType.BodySmall,
            valueColor = if (state.note == null) StoicColors.MutedForm else StoicColors.Ink,
            action = if (state.note == null) "Add" else "Edit",
            onClick = onEditNote,
        )
        StoicDivider(Modifier.padding(horizontal = 14.dp), color = StoicColors.BorderStudio)
        EditRow(
            label = "Journey",
            value = state.journeyLine ?: state.journeyName?.let { "Not part of $it" } ?: "Count the days to an exam or goal",
            valueStyle = StoicType.BodySmall,
            valueColor = if (state.journeyLine == null) StoicColors.MutedForm else StoicColors.Ink,
            action = if (state.journeyName == null) "Set up" else "Edit",
            onClick = onEditJourney,
        )
    }
}

/**
 * What the session reached (T4; not in Figma, shown to the owner as a phone still): one row per
 * milestone or new record on the light green card, its badge in a ringed circle ("2h", a star
 * for a record). Tapping a row makes it the sticker.
 */
@Composable
private fun MilestonesCard(cards: List<MilestoneCard>, onSticker: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(StoicShapes.Card).background(StoicColors.Tint)) {
        cards.forEachIndexed { i, card ->
            if (i > 0) StoicDivider(Modifier.padding(horizontal = 14.dp), color = StoicColors.BorderSelected)
            val record = card.kind == MilestoneCard.Kind.RECORD
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(role = Role.Button, onClickLabel = "Make a sticker of ${card.title}") { onSticker(card.key) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(StoicShapes.Pill)
                        .background(StoicColors.Surface)
                        .border(1.5.dp, StoicColors.Primary, StoicShapes.Pill),
                    contentAlignment = Alignment.Center,
                ) {
                    if (record) Icon(StoicIcons.Star, contentDescription = null, tint = StoicColors.Primary, modifier = Modifier.size(18.dp))
                    else Text(card.badge, style = StoicType.RowTitleSmall, color = StoicColors.Primary, maxLines = 1)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (record) "New record" else "Milestone", style = StoicType.Caption, color = StoicColors.Primary)
                    Text(card.title, style = StoicType.RowTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(card.detail, style = StoicType.Caption, color = StoicColors.MutedForm, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text("Sticker", style = StoicType.LinkSmall, color = StoicColors.Primary)
            }
        }
    }
}

@Composable
private fun EditRow(label: String, value: String, valueStyle: TextStyle, valueColor: Color, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClickLabel = "$action $label", onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = StoicType.Caption, color = StoicColors.MutedForm)
            Text(value, style = valueStyle, color = valueColor, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Text(action, style = StoicType.LinkSmall, color = StoicColors.Primary)
    }
}

/** The white card with focus time, pauses and break minutes (Figma "Session stats"). */
@Composable
private fun StatsCard(state: TimelapseStudioUiState.Ready) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.BorderStudio, StoicShapes.Card)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(
            state.content.focusShort to "Focus time",
            state.content.pauses.toString() to "Pauses",
            state.content.breakMinutes.toString() to "Break time (min)",
        ).forEach { (value, label) ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(value, style = StoicType.StatValue, color = StoicColors.PrimaryDark)
                Text(label, style = StoicType.Caption, color = StoicColors.MutedForm)
            }
        }
    }
}

/**
 * Not in Figma (T8): the session's focus quality, "82" in a ring + "Steady focus" + the facts
 * behind it, in the stats card's look. "How it works" shows one line on how the score is made.
 */
@Composable
private fun QualityCard(quality: FocusQualityUi) {
    var explained by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.BorderStudio, StoicShapes.Card)
            .clickable(role = Role.Button, onClickLabel = if (explained) "Hide how it works" else "How focus quality works") { explained = !explained }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicColors.Tint)
                    .border(1.5.dp, StoicColors.Primary, StoicShapes.Pill),
                contentAlignment = Alignment.Center,
            ) {
                Text(quality.score, style = StoicType.RowTitleSmall, color = StoicColors.Primary, maxLines = 1)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // The link sits beside the small label, so the facts below get the whole width.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Focus quality", style = StoicType.Caption, color = StoicColors.Primary)
                    Text(if (explained) "Hide" else "How it works", style = StoicType.LinkSmall, color = StoicColors.Primary)
                }
                Text(quality.words, style = StoicType.RowTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(quality.detail, style = StoicType.Caption, color = StoicColors.MutedForm, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (explained) {
            Text(QUALITY_EXPLAINER, style = StoicType.Caption, color = StoicColors.MutedForm)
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

/** "Discard session": a quiet link (the old Recap's trash icon; not in Figma). */
@Composable
private fun DiscardLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text("Discard session", style = StoicType.LinkSmall, color = StoicColors.Muted)
    }
}

/** The Creating / failed / no-video screens, with "Discard session" at the bottom. */
@Composable
private fun WithDiscardLink(onDiscard: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        DiscardLink(
            onDiscard,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 16.dp),
        )
    }
}

/** The line above the share button while a file is made or after it is saved (also on the recap page, T9). */
internal fun shareMessage(share: ShareUi): String? = when (share) {
    ShareUi.Idle, ShareUi.NeedsPermission -> null
    is ShareUi.Making -> "Making it… ${(share.progress * 100).toInt()}% · keep Stoic open"
    is ShareUi.Saved -> "Saved to ${share.location} ✓"
    ShareUi.PermissionDenied -> "Stoic needs storage access to save into your gallery."
    ShareUi.Failed -> "Couldn't make the video. Please try again."
}

/** Sticker layout tiles per row, as the four video and post templates. */
private const val TILES_PER_ROW = 4
