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
import androidx.compose.foundation.selection.selectable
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
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedStyle
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextField
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.core.designsystem.component.SessionPhoto
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.ayan.keepup.domain.usecase.ReviewSession

/**
 * The Time-lapse studio of one session (Figma "03 · Templates"), opened after Stop and
 * from the Studio tab. While the time-lapse is being made it shows "Creating your
 * time-lapse" (03a); then the preview, the session's numbers, the four video templates,
 * the category (not in Figma) and "Share video", which opens the share sheet (03c).
 */
@Composable
fun TimelapseStudioScreen(onLeave: () -> Unit, viewModel: TimelapseStudioViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val share by viewModel.share.collectAsStateWithLifecycle()
    val postPhoto by viewModel.postPhoto.collectAsStateWithLifecycle()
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

    BackHandler { if (sheetOpen) sheetOpen = false else viewModel.leave(onLeave) }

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
                val post = ready.tab == StudioTab.Post
                ShareSheet(
                    title = if (post) "Share your post" else "Share your time-lapse",
                    subtitle = if (post) "${ready.content.sessionLabel} · PNG · 4:5" else "${ready.content.sessionLabel} · MP4 · 9:16 · ${ready.clipSeconds}s",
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
    onPickTab: (StudioTab) -> Unit,
    onPickTemplate: (VideoTemplate) -> Unit,
    onPickPostTemplate: (PostTemplate) -> Unit,
    onPickCategory: (String) -> Unit,
    onShare: () -> Unit,
    onDiscard: () -> Unit,
) {
    var addingCategory by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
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
            SegmentedChips(
                listOf("Video", "Photo post"),
                selectedIndex = state.tab.ordinal,
                onSelect = { onPickTab(StudioTab.entries[it]) },
                style = SegmentedStyle.Solid,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().height(340.dp).clip(StoicShapes.Stage).background(StoicColors.TintStage),
                contentAlignment = Alignment.Center,
            ) {
                if (post) {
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
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (post) "Post templates" else "Video templates", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f))
                Text(if (post) "${PostTemplate.entries.size} styles · 4:5" else "${VideoTemplate.entries.size} styles · 9:16", style = StoicType.CaptionMedium, color = StoicColors.MutedForm)
            }
            Spacer(Modifier.height(7.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    CategoryChip(name, selected = name.equals(state.category, ignoreCase = true), onClick = { onPickCategory(name) })
                }
                CategoryChip("+ Add", selected = false, onClick = { addingCategory = true })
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
            val post = state.tab == StudioTab.Post
            StoicButton(if (post) "Share post" else "Share video", onShare, icon = StoicIcons.Share, enabled = share !is ShareUi.Making)
            Spacer(Modifier.height(10.dp))
            Text(if (post) "PNG · 4:5 portrait" else "MP4 · 9:16 vertical", style = StoicType.Label, color = StoicColors.MutedForm)
            Spacer(Modifier.height(10.dp))
        }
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
 * A category choice (not in Figma), in the Week/Month chip look: 36 dp tall (48 dp touch
 * area), radius 11, light green with a sage border when selected.
 */
@Composable
private fun CategoryChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (selected) StoicType.ChipSelected else StoicType.Chip,
            color = if (selected) StoicColors.Primary else StoicColors.Muted,
            modifier = Modifier
                .clip(StoicShapes.Chip)
                .background(if (selected) StoicColors.Tint else StoicColors.Surface)
                .border(1.dp, if (selected) StoicColors.BorderSelected else StoicColors.Border, StoicShapes.Chip)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun AddCategoryDialog(onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val ok = name.isNotBlank()
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(StoicShapes.HeroCard).background(StoicColors.Background).padding(20.dp),
        ) {
            Text("New category", style = StoicType.SectionTitle, color = StoicColors.Ink)
            Spacer(Modifier.height(14.dp))
            StoicTextField(
                value = name,
                onValueChange = { name = it.take(ReviewSession.MAX_CATEGORY_LENGTH) },
                label = "Name",
                placeholder = "e.g. Physics",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (ok) onAdd(name) }),
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Cancel", onDismiss, Modifier.weight(1f), color = StoicButtonColor.Soft)
                StoicButton("Add", { onAdd(name) }, Modifier.weight(1f), enabled = ok)
            }
        }
    }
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

private fun shareMessage(share: ShareUi): String? = when (share) {
    ShareUi.Idle, ShareUi.NeedsPermission -> null
    is ShareUi.Making -> "Making it… ${(share.progress * 100).toInt()}% · keep Stoic open"
    is ShareUi.Saved -> "Saved to ${share.location} ✓"
    ShareUi.PermissionDenied -> "Stoic needs storage access to save into your gallery."
    ShareUi.Failed -> "Couldn't make the video. Please try again."
}
