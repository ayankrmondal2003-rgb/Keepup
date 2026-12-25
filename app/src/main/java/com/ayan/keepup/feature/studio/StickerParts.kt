package com.ayan.keepup.feature.studio

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.DarkColorSet
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.data.timelapse.StickerPainter
import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerFrame
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.domain.model.StickerPlacement
import java.io.File

/** The layouts' names on their tiles. */
val StickerLayout.label: String
    get() = when (this) {
        StickerLayout.Stats -> "Stats"
        StickerLayout.Line -> "Line"
        StickerLayout.DayCount -> "Day count"
        StickerLayout.Compact -> "Compact"
        StickerLayout.FocusChart -> "Focus chart"
        StickerLayout.WeekChart -> "Week chart"
        StickerLayout.Milestone -> "Milestone"
        StickerLayout.Totals -> "Totals"
    }

/**
 * The sticker alone, scaled to fit the box (keeping its shape) and centred; drawn by the same
 * painter as the exported PNG. [fill] = the share of the box's width it may take.
 */
@Composable
fun StickerPicture(layout: StickerLayout, ink: StickerInk, content: StickerContent, modifier: Modifier = Modifier, fill: Float = 0.82f) {
    val context = LocalContext.current
    val painter = remember { StickerPainter(context) }
    Canvas(modifier) {
        val (w, h) = painter.size(layout, content)
        val width = minOf(size.width * fill, size.height * fill * w / h)
        val height = width * h / w
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            native.translate((size.width - width) / 2, (size.height - height) / 2)
            painter.draw(native, layout, ink, content, width)
            native.restore()
        }
    }
}

/**
 * A sticker in the Sticker tab's carousel: light ink over the session's photo (as it would look
 * over a picture), dark ink over the pale sage colour (a dark-ink sticker needs a light backdrop).
 * The caller gives the size and the shape. A preview of the sticker itself, so its backdrops are the
 * dark look's in both looks (in the light set they would turn pale and deep green: the wrong way round).
 */
@Composable
fun StickerStage(photo: ImageBitmap?, layout: StickerLayout, ink: StickerInk, content: StickerContent?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(if (ink == StickerInk.Light) DarkColorSet.TintStage else DarkColorSet.AccentPale)
            .semantics { contentDescription = "${layout.label} sticker preview" },
    ) {
        if (ink == StickerInk.Light && photo != null) {
            Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (content != null) StickerPicture(layout, ink, content, Modifier.fillMaxSize())
    }
}

/** The sticker editor's two ways to a background: the system photo picker and the camera app. */
class BackgroundPickers(val pickMedia: () -> Unit, val takePhoto: () -> Unit)

/**
 * The launchers behind [BackgroundPickers] (the studio's and the recap's editor, T2 / T9). The photo
 * picker needs no permission. The camera app writes into `cache/capture` through the FileProvider;
 * Stoic declares the camera permission, so Android only lets the camera app open once it's granted,
 * and it is asked first. [onPicked] gets the picture's address and whether it is a video.
 */
@Composable
fun rememberBackgroundPickers(onPicked: (uri: String, video: Boolean) -> Unit): BackgroundPickers {
    val context = LocalContext.current
    val picked = rememberUpdatedState(onPicked)
    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) picked.value(uri.toString(), context.contentResolver.getType(uri)?.startsWith("video") == true)
    }
    var captureUri by rememberSaveable { mutableStateOf<String?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = captureUri
        if (saved && uri != null) picked.value(uri, false)
    }
    val startCamera = {
        val uri = newCaptureUri(context)
        captureUri = uri.toString()
        try {
            takePhoto.launch(uri)
        } catch (e: ActivityNotFoundException) {
            captureUri = null // no camera app
        }
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera()
    }
    return BackgroundPickers(
        pickMedia = { pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
        takePhoto = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
            else askCamera.launch(Manifest.permission.CAMERA)
        },
    )
}

/** A new file for the camera app's photo; only the newest photo is ever needed, so older ones go. */
private fun newCaptureUri(context: Context): Uri {
    val dir = File(context.cacheDir, "capture").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}

/**
 * The sticker editor (not drawn; in the Time-lapse studio's look): the studio's head with a back
 * button, Story / Post, the picked photo or video in a 9:16 or 4:5 frame with the sticker on it,
 * then the buttons. One finger drags the sticker, two fingers resize and turn it.
 */
@Composable
fun StickerEditor(
    editor: StickerEditorUi,
    photo: ImageBitmap?,
    layout: StickerLayout,
    ink: StickerInk,
    content: StickerContent?,
    shareMessage: String?,
    busy: Boolean,
    onPickMedia: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickFrame: (StickerFrame) -> Unit,
    onMove: (dx: Float, dy: Float, zoom: Float, turn: Float) -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .stoicPage()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = StoicSpacing.ScreenHorizontal),
    ) {
        Spacer(Modifier.height(14.dp))
        StudioHead("Over your own photo or video", onClose, title = "Add your sticker")
        Spacer(Modifier.height(16.dp))
        SegmentedChips(
            StickerFrame.entries.map { it.label },
            selectedIndex = editor.frame.ordinal,
            onSelect = { onPickFrame(StickerFrame.entries[it]) },
            height = 44.dp,
        )
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val ratio = editor.frame.width.toFloat() / editor.frame.height
            // As big as fits: limited by the height for a story, often by the width for a post.
            val frameModifier = if (maxWidth / maxHeight > ratio) Modifier.fillMaxSize().aspectRatio(ratio, matchHeightConstraintsFirst = true)
            else Modifier.fillMaxWidth().aspectRatio(ratio)
            val shape = StoicShapes.Card
            Box(frameModifier.clip(shape).background(StoicColors.Surface).border(1.dp, StoicColors.PictureRing, shape)) {
                when (val background = editor.background) {
                    StickerBackground.None -> EmptyBackground(onPickMedia, onTakePhoto)
                    is StickerBackground.Image -> if (photo != null) {
                        Image(photo, contentDescription = "Your photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    is StickerBackground.Video -> BackgroundVideo(background.uri)
                }
                if (editor.background != StickerBackground.None && content != null) {
                    PlacedSticker(layout, ink, content, editor.placement, onMove)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (editor.background == StickerBackground.None) "Pick a photo or video to put your sticker on."
            else "Drag to move · pinch to resize · twist to turn",
            style = StoicType.Label,
            color = StoicColors.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        if (editor.background != StickerBackground.None) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // The longer label gets more of the row, so neither touches its edges.
                StoicButton("Change photo or video", onPickMedia, Modifier.weight(1.3f), color = StoicButtonColor.Dark, height = 48.dp)
                StoicButton("Take a photo", onTakePhoto, Modifier.weight(1f), color = StoicButtonColor.Dark, height = 48.dp, icon = StoicIcons.kit(KitIcon.Camera, 16f, 1.7f))
            }
            Spacer(Modifier.height(10.dp))
        }
        shareMessage?.let {
            Text(it, style = StoicType.Label, color = StoicColors.Soft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(5.dp))
        }
        val video = editor.background is StickerBackground.Video
        StoicButton(
            if (video) "Share video" else "Share photo",
            onShare,
            Modifier.fillMaxWidth(),
            height = 56.dp,
            enabled = editor.background != StickerBackground.None && content != null && !busy,
            leading = { Icon(StoicIcons.kit(KitIcon.Share, 21f, 1.9f), contentDescription = null, tint = StoicColors.OnPrimary) },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (video) "MP4 · ${editor.frame.label} · up to 60 s" else "PNG · ${editor.frame.label}",
            style = StoicType.Label,
            color = StoicColors.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun EmptyBackground(onPickMedia: () -> Unit, onTakePhoto: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StoicButton("Photo or video", onPickMedia, Modifier.fillMaxWidth(), height = 52.dp, icon = StoicIcons.kit(KitIcon.Photo, 16f, 1.7f))
        StoicButton("Take a photo", onTakePhoto, Modifier.fillMaxWidth(), color = StoicButtonColor.Dark, height = 52.dp, icon = StoicIcons.kit(KitIcon.Camera, 16f, 1.7f))
    }
}

/**
 * The sticker where the user put it, drawn by the painter's [StickerPainter.drawPlaced] (the
 * export uses the same call). Gestures anywhere on the frame move it, in fractions of the frame.
 */
@Composable
private fun PlacedSticker(
    layout: StickerLayout,
    ink: StickerInk,
    content: StickerContent,
    placement: StickerPlacement,
    onMove: (Float, Float, Float, Float) -> Unit,
) {
    val context = LocalContext.current
    val painter = remember { StickerPainter(context) }
    val move = rememberUpdatedState(onMove)
    Canvas(
        Modifier
            .fillMaxSize()
            .semantics { contentDescription = "${layout.label} sticker. Drag to move it, pinch to resize." }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    move.value(pan.x / size.width, pan.y / size.height, zoom, rotation)
                }
            },
    ) {
        drawIntoCanvas { canvas ->
            painter.drawPlaced(canvas.nativeCanvas, layout, ink, content, placement, size.width, size.height)
        }
    }
}

/** The picked video, muted and looping, cropped to the frame like the export. */
@OptIn(UnstableApi::class)
@Composable
private fun BackgroundVideo(uri: String) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f // the export has no sound either
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LifecycleStartEffect(player) {
        player.playWhenReady = true
        onStopOrDispose { player.playWhenReady = false }
    }
    ContentFrame(player = player, modifier = Modifier.fillMaxSize(), surfaceType = SURFACE_TYPE_TEXTURE_VIEW, contentScale = ContentScale.Crop)
}
