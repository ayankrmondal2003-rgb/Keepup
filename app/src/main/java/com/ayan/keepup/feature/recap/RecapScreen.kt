package com.ayan.keepup.feature.recap

import com.ayan.keepup.domain.model.RecapFrame
import com.ayan.keepup.domain.model.RecapStyle
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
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
import com.ayan.keepup.domain.model.RecordingSegment
import java.io.File
import kotlinx.coroutines.delay

/**
 * Recap and share (04_Recap.html). Shown right after a session ends.
 *
 * - The polaroid plays the session's segments back to back (an ExoPlayer playlist).
 *   Tap the video to pause or play it.
 * - Style and frame are applied to the polaroid on screen; exporting comes later, so
 *   "Save video" and "Share to story" are disabled.
 * - Back saves the session and returns Home. The trash icon discards it (after asking).
 */
@Composable
fun RecapScreen(onLeave: () -> Unit, viewModel: RecapViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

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
                    tape = TapeSpec.large(FocusColors.Blush, 104.dp, 4f),
                    paperColor = state.frame.color(),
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
                        if (state.segments.isEmpty()) {
                            PhotoPlaceholder(Modifier.fillMaxSize(), "no video was saved")
                        } else {
                            SegmentPlaylist(state.segments, state.sessionStartMillis, state.style, state.thumbnailPath, clockText)
                        }
                        StyleOverlay(state)
                    }
                }
            }

            state.warning?.let { WarningCard(it, icon = FocusIcons.Info) }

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
                        FrameSwatch(frame.color(), state.frame == frame, "${frame.label} frame", { onPickFrame(frame) })
                    }
                }
            }
        }

        // Exporting the video comes in a later phase, so these are shown but disabled.
        Row(
            Modifier.padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, top = FocusSpacing.SectionGap, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton("Save video", {}, Modifier.weight(1f), PillButtonVariant.Secondary, PillButtonSize.Medium, enabled = false)
            PillButton("Share to story", {}, Modifier.weight(1.4f), size = PillButtonSize.Medium, enabled = false)
        }
    }
}

/** The "Minimal" and "Journal" decorations (the "Clock" one lives with the player). */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.StyleOverlay(state: RecapUiState.Ready) {
    when (state.style) {
        RecapStyle.Minimal -> Text(
            state.minimalText, style = FocusType.OverlayNumber, color = FocusColors.White, textAlign = TextAlign.Center,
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
 * Plays [segments] one after another, muted, looping, cropped to fill the square.
 * It pauses when the app goes to the background and is released when the screen closes.
 */
@OptIn(UnstableApi::class) // ContentFrame (video + crop scaling) is still marked unstable in Media3.
@Composable
private fun androidx.compose.foundation.layout.BoxScope.SegmentPlaylist(
    segments: List<RecordingSegment>,
    sessionStartMillis: Long,
    style: RecapStyle,
    thumbnailPath: String?,
    clockText: (Long) -> String,
) {
    val context = LocalContext.current
    val paths = segments.map { it.filePath }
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
            .semantics { contentDescription = "Video of this session" }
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
        val wall by produceState(sessionStartMillis, player, segments) {
            while (true) {
                value = wallClockAt(sessionStartMillis, segments, player.currentMediaItemIndex, player.currentPosition)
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

private fun RecapFrame.color(): Color = when (this) {
    RecapFrame.White -> FocusColors.PolaroidPaper
    RecapFrame.Blush -> FocusColors.Blush
    RecapFrame.Sage -> FocusColors.SageLight
    RecapFrame.Lilac -> FocusColors.Lilac
}
