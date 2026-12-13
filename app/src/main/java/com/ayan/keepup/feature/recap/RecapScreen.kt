package com.ayan.keepup.feature.recap

import com.ayan.keepup.domain.model.RecapFrame
import com.ayan.keepup.domain.model.RecapStyle
import android.net.Uri
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.component.ChipToggle
import com.ayan.keepup.core.designsystem.component.ChipToggleStyle
import com.ayan.keepup.core.designsystem.component.ConfirmDialog
import com.ayan.keepup.core.designsystem.component.FieldLabel
import com.ayan.keepup.core.designsystem.component.FrameSwatch
import com.ayan.keepup.core.designsystem.component.IconCircleButton
import com.ayan.keepup.core.designsystem.component.PhotoPlaceholder
import com.ayan.keepup.core.designsystem.component.SessionPhoto
import com.ayan.keepup.core.designsystem.component.PillButton
import com.ayan.keepup.core.designsystem.component.PillButtonSize
import com.ayan.keepup.core.designsystem.component.PillButtonVariant
import com.ayan.keepup.core.designsystem.component.PolaroidCard
import com.ayan.keepup.core.designsystem.component.TapeSpec
import com.ayan.keepup.core.designsystem.component.WarningCard
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.designsystem.theme.paperColor
import com.ayan.keepup.core.designsystem.theme.tapeColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import com.ayan.keepup.domain.model.TimelapseLength
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.usecase.MakeTimelapse
import java.io.File
import kotlinx.coroutines.delay

/**
 * Recap and share (04_Recap.html). Shown right after a session ends.
 *
 * - The polaroid plays the session's time-lapse once it is made, and until then the
 *   recording itself (segments back to back, an ExoPlayer playlist). Tap to pause or play.
 * - The time-lapse is made automatically (30 s by default); the chips re-make it at 45 or
 *   60 s. Progress and Retry show under them.
 * - Style and frame are applied to the polaroid on screen and stored with the session.
 * - "Save video" (once the time-lapse is ready) makes the story video with that look and
 *   saves it into the gallery, Movies/Keepup. "Share to story" makes the same video and
 *   hands it to Instagram if installed, else to the Android share sheet.
 * - Back saves the session and returns Home. The trash icon discards it (after asking).
 */
@Composable
fun RecapScreen(onLeave: () -> Unit, viewModel: RecapViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val save by viewModel.save.collectAsStateWithLifecycle()
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    // Android 8–9 only: saving into Movies/Keepup needs the storage permission, asked on Save.
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.saveVideo() else viewModel.storagePermissionDenied()
    }
    // Share to story: start what the view model prepared. If Instagram can't be opened after
    // all, fall back to the share sheet.
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.shareRequests.collect { intent ->
            try {
                context.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                context.startActivity(Intent.createChooser(Intent(intent).setPackage(null), "Share your time-lapse"))
            }
        }
    }
    LaunchedEffect(save) {
        if (save == SaveUi.NeedsPermission) askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    BackHandler { viewModel.leave(onLeave) }

    when (val s = state) {
        RecapUiState.Loading -> Box(Modifier.fillMaxSize().background(FocusColors.Background))
        RecapUiState.Missing -> {
            Box(Modifier.fillMaxSize().background(FocusColors.Background))
            LaunchedEffect(Unit) { onLeave() } // nothing to show (it was discarded)
        }
        is RecapUiState.Ready -> RecapContent(
            state = s,
            onDiscard = { confirmDiscard = true },
            onPickStyle = viewModel::pickStyle,
            onPickFrame = viewModel::pickFrame,
            onPickLength = viewModel::pickLength,
            onRetryTimelapse = viewModel::retryTimelapse,
            onShowFullVideo = viewModel::showFullVideo,
            save = save,
            onSave = viewModel::saveVideo,
            onShare = viewModel::shareVideo,
            clockText = viewModel::clockText,
        )
    }

    val ready = state as? RecapUiState.Ready
    if (confirmDiscard && ready != null) {
        ConfirmDialog(
            title = "Discard this session?",
            message = "Its video and ${durationPhrase(ready.creditedSeconds)} of study time will be deleted. This can't be undone.",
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

@Composable
private fun RecapContent(
    state: RecapUiState.Ready,
    onDiscard: () -> Unit,
    onPickStyle: (RecapStyle) -> Unit,
    onPickFrame: (RecapFrame) -> Unit,
    onPickLength: (TimelapseLength) -> Unit,
    onRetryTimelapse: () -> Unit,
    onShowFullVideo: (Boolean) -> Unit,
    save: SaveUi,
    onSave: () -> Unit,
    onShare: () -> Unit,
    clockText: (Long) -> String,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(FocusColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Everything scrolls except the two buttons, which stay at the bottom (margin-top: auto).
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, top = FocusSpacing.ScreenTopPushed),
            verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(state.dateLine, style = FocusType.Label, color = FocusColors.Muted)
                    AccentTitle(state.title.text, state.title.accent, FocusType.TitleRecap, Modifier.padding(top = 2.dp))
                }
                IconCircleButton(
                    FocusIcons.Trash, "Discard recording", onDiscard,
                    iconSize = 19.dp, iconTint = FocusColors.Muted, modifier = Modifier.offset(x = 10.dp),
                )
            }

            BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                PolaroidCard(
                    contentWidth = (maxWidth - 22.dp).coerceAtMost(268.dp),
                    rotationDegrees = 1.5f,
                    tape = TapeSpec.large(state.frame.tapeColor(), 104.dp, 4f),
                    paperColor = state.frame.paperColor(),
                    captionPadding = PaddingValues(top = 6.dp, bottom = 10.dp),
                    captionContent = {
                        Text(
                            state.caption, style = FocusType.HandCaptionLarge, color = FocusColors.Ink,
                            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                ) {
                    Box(Modifier.fillMaxWidth().height(270.dp).clipToBounds()) {
                        val timelapsePath = state.timelapse.path.takeUnless { state.showFullVideo }
                        when {
                            // Once made, the polaroid shows the time-lapse (what gets saved and shared).
                            timelapsePath != null -> VideoLoop(
                                listOf(timelapsePath), state.style, state.thumbnailPath, clockText,
                                description = "Time-lapse of this session",
                            ) { _, position, duration -> timelapseWallClock(state.sessionStartMillis, state.segments, position, duration) }
                            state.segments.isEmpty() -> PhotoPlaceholder(Modifier.fillMaxSize(), "no video was saved")
                            else -> VideoLoop(
                                state.segments.map { it.filePath }, state.style, state.thumbnailPath, clockText,
                                description = "Video of this session",
                            ) { index, position, _ -> wallClockAt(state.sessionStartMillis, state.segments, index, position) }
                        }
                        StyleOverlay(state)
                    }
                }
            }

            // Which video the polaroid plays: only offered while both exist.
            if (state.canSwitchVideo) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    ChipToggle("time-lapse", !state.showFullVideo, { onShowFullVideo(false) }, style = ChipToggleStyle.Ink)
                    ChipToggle("full video", state.showFullVideo, { onShowFullVideo(true) }, style = ChipToggleStyle.Ink)
                }
            }

            state.warning?.let { WarningCard(it, icon = FocusIcons.Info) }

            if (state.timelapse.canMake || state.timelapse.path != null) {
                TimelapseSection(state.timelapse, onPickLength, onRetryTimelapse)
            }

            Column {
                FieldLabel("style", Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecapStyle.entries.forEach { style ->
                        ChipToggle(style.label, state.style == style, { onPickStyle(style) }, Modifier.weight(1f), ChipToggleStyle.Ink)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                FieldLabel("frame")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecapFrame.entries.forEach { frame ->
                        FrameSwatch(frame.paperColor(), state.frame == frame, "${frame.label} frame", { onPickFrame(frame) })
                    }
                }
            }
        }

        // How saving goes (not in the mockup: one small line above the buttons).
        saveMessage(save)?.let { message ->
            Text(
                message, style = FocusType.Label, color = FocusColors.Muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, top = 10.dp),
            )
        }
        // Both need the finished time-lapse, and make one video at a time.
        Row(
            Modifier.padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, top = 10.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                "Save video", onSave, Modifier.weight(1f), PillButtonVariant.Secondary, PillButtonSize.Medium,
                enabled = state.timelapse.path != null && save !is SaveUi.Saving,
            )
            PillButton(
                "Share to story", onShare, Modifier.weight(1.4f), size = PillButtonSize.Medium,
                enabled = state.timelapse.path != null && save !is SaveUi.Saving,
            )
        }
    }
}

/** The "Minimal" and "Journal" decorations (the "Clock" one lives with the player). */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.StyleOverlay(state: RecapUiState.Ready) {
    when (state.style) {
        RecapStyle.Minimal -> Text(
            state.minimalText,
            // A soft shadow keeps the white time readable on bright photos (same as the export).
            style = FocusType.OverlayNumber.copy(shadow = Shadow(FocusColors.Ink.copy(alpha = 0.45f), Offset(0f, 2f), blurRadius = 12f)),
            color = FocusColors.White, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
        )
        RecapStyle.Journal -> Text(
            state.journalText,
            style = FocusType.HandCaption.copy(fontSize = FocusType.HandNoteLight.fontSize),
            color = FocusColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .rotate(-3f)
                .background(FocusColors.Butter)
                .padding(vertical = 6.dp, horizontal = 10.dp),
        )
        RecapStyle.Clock, RecapStyle.None -> Unit
    }
}

/**
 * Time-lapse length chips (30/45/60 s) and how making it is going. Not in the mockup:
 * same label and chip style as "style" just below. Once the storage setting removed the
 * full video, a new length can't be made: only the made length's chip is shown.
 */
@Composable
private fun TimelapseSection(timelapse: TimelapseUi, onPickLength: (TimelapseLength) -> Unit, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("time-lapse")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val lengths = if (timelapse.canMake) TimelapseLength.entries else listOf(timelapse.length)
            lengths.forEach { length ->
                ChipToggle(
                    "${length.seconds}s", timelapse.length == length, { if (timelapse.canMake) onPickLength(length) },
                    Modifier.weight(1f), ChipToggleStyle.Ink,
                )
            }
            // Keep the one chip the same width as in the row of three.
            repeat(TimelapseLength.entries.size - lengths.size) { Spacer(Modifier.weight(1f)) }
        }
        when (timelapse.status) {
            TimelapseStatus.MAKING -> {
                val progress = timelapse.progress
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (progress == null) "getting your time-lapse ready…" else "making your time-lapse…",
                        style = FocusType.Label, color = FocusColors.Ink, modifier = Modifier.weight(1f),
                    )
                    if (progress != null) Text("${(progress * 100).toInt()}%", style = FocusType.Label, color = FocusColors.Muted)
                }
                ProgressLine(progress ?: 0f)
                Text("keep Keepup open while your time-lapse is being made", style = FocusType.Label, color = FocusColors.Muted)
            }
            TimelapseStatus.FAILED -> Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    timelapseFailureText(timelapse.error),
                    style = FocusType.Label, color = FocusColors.Ink, modifier = Modifier.weight(1f),
                )
                if (timelapse.canMake) PillButton("Try again", onRetry, variant = PillButtonVariant.Secondary, size = PillButtonSize.Small)
            }
            TimelapseStatus.DONE -> Text(
                "your ${timelapse.length.seconds}s time-lapse is ready · " +
                    if (timelapse.canMake) "your full video is kept" else "the full video was removed to save space",
                style = FocusType.Label, color = FocusColors.Muted, modifier = Modifier.padding(top = 2.dp),
            )
            TimelapseStatus.NONE -> Unit
        }
    }
}

private fun saveMessage(save: SaveUi): String? = when (save) {
    SaveUi.Idle, SaveUi.NeedsPermission -> null
    is SaveUi.Saving -> "making your video… ${(save.progress * 100).toInt()}% · keep Keepup open"
    is SaveUi.Saved -> "saved to ${save.location} ✓"
    SaveUi.PermissionDenied -> "Keepup needs storage access to save into your gallery."
    SaveUi.Failed -> "Couldn't save the video. Please try again."
    SaveUi.ShareFailed -> "Couldn't make the video to share. Please try again."
}

/** A thin pill-shaped progress bar: sage on pale sage. */
@Composable
private fun ProgressLine(fraction: Float) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(FocusShapes.Pill).background(FocusColors.SageLight)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(FocusShapes.Pill).background(FocusColors.Sage))
    }
}

private fun timelapseFailureText(error: String?): String = when (error) {
    MakeTimelapse.LOW_STORAGE -> "Not enough free space for the time-lapse. Free some up, then try again."
    MakeTimelapse.NO_VIDEO -> "There's no video left to make a time-lapse from."
    else -> "The time-lapse didn't work out. Your full video is safe."
}

/**
 * Plays [paths] one after another, muted, looping, cropped to fill the square.
 * It pauses when the app goes to the background and is released when the screen closes.
 * [clockAt] gives the time of day shown by the Clock style for (file index, position, file length).
 */
@OptIn(UnstableApi::class) // ContentFrame (video + crop scaling) is still marked unstable in Media3.
@Composable
private fun androidx.compose.foundation.layout.BoxScope.VideoLoop(
    paths: List<String>,
    style: RecapStyle,
    thumbnailPath: String?,
    clockText: (Long) -> String,
    description: String,
    clockAt: (index: Int, positionMs: Long, durationMs: Long) -> Long,
) {
    val context = LocalContext.current
    val player = remember(paths) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItems(paths.map { MediaItem.fromUri(Uri.fromFile(File(it))) })
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f // recordings have no sound; this just makes sure
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }

    // The user's choice; the player also stops while the app is in the background.
    var userPaused by rememberSaveable { mutableStateOf(false) }
    LifecycleStartEffect(player, userPaused) {
        player.playWhenReady = !userPaused
        onStopOrDispose { player.playWhenReady = false }
    }

    // TextureView (not SurfaceView) so the video turns with the tilted polaroid.
    ContentFrame(
        player = player,
        modifier = Modifier
            .matchParentSize()
            .semantics { contentDescription = description }
            .clickable(remember { MutableInteractionSource() }, indication = null) { userPaused = !userPaused },
        surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
        contentScale = ContentScale.Crop,
        // Until the first video frame is drawn: the session's thumbnail (or the placeholder).
        shutter = { SessionPhoto(thumbnailPath, Modifier.fillMaxSize()) },
    )

    if (userPaused) {
        IconCircleButton(
            FocusIcons.Play, "Play", { userPaused = false },
            background = FocusColors.Card.copy(alpha = 0.9f),
            modifier = Modifier.align(Alignment.Center),
        )
    }

    if (style == RecapStyle.Clock) {
        // Time of day of the frame on screen: re-read twice a second while visible.
        val wall by produceState(clockAt(0, 0, 0), player) {
            while (true) {
                value = clockAt(player.currentMediaItemIndex, player.currentPosition, player.duration.coerceAtLeast(0))
                delay(500)
            }
        }
        Text(
            clockText(wall), style = FocusType.OverlayClock, color = FocusColors.Ink,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(FocusShapes.Pill)
                .background(FocusColors.Card.copy(alpha = 0xE6 / 255f))
                .padding(vertical = 4.dp, horizontal = 10.dp),
        )
    }
}
