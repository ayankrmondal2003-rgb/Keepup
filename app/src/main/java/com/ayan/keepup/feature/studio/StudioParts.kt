package com.ayan.keepup.feature.studio

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.ayan.keepup.core.designsystem.component.SessionPhoto
import com.ayan.keepup.core.designsystem.component.stoic.CloseButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.data.share.ShareTarget
import com.ayan.keepup.data.timelapse.TemplatePainter
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.VideoTemplate
import java.io.File

// ---- Template preview ------------------------------------------------------------------

/**
 * The big preview on the stage (188×334, radius 14): the time-lapse playing full-bleed,
 * muted and looping, with the template drawn over it live. Tap to pause or play. The
 * video stops while the app is in the background and is released with the screen.
 */
@OptIn(UnstableApi::class) // ContentFrame (video + crop scaling) is still marked unstable in Media3.
@Composable
fun TemplatePreview(
    timelapsePath: String,
    thumbnailPath: String?,
    template: VideoTemplate,
    content: TemplateContent,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(timelapsePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(timelapsePath))))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f // time-lapses have no sound; this just makes sure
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

    Box(
        modifier
            .size(PREVIEW_WIDTH, PREVIEW_HEIGHT)
            .clip(PreviewShape)
            .background(StoicCameraColors.TemplateBase)
            .semantics { contentDescription = "${template.label} template preview of your time-lapse" }
            .clickable(remember { MutableInteractionSource() }, indication = null) { userPaused = !userPaused },
    ) {
        // TextureView (not SurfaceView) so the video is clipped to the rounded corners.
        ContentFrame(
            player = player,
            modifier = Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = ContentScale.Crop,
            // Until the first video frame is drawn: the session's thumbnail.
            shutter = { SessionPhoto(thumbnailPath, Modifier.fillMaxSize(), showPlaceholder = false) },
        )
        TemplateOverlay(template, content, Modifier.fillMaxSize())
        if (userPaused) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicCameraColors.PauseFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(StoicIcons.Resume, contentDescription = "Play", tint = StoicCameraColors.Text, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** The template alone, drawn by the same painter as the exported video, so they match. */
@Composable
fun TemplateOverlay(template: VideoTemplate, content: TemplateContent, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val painter = remember { TemplatePainter(context) }
    Canvas(modifier) {
        drawIntoCanvas { canvas -> painter.draw(canvas.nativeCanvas, template, content, size.width) }
    }
}

/**
 * One template choice: a 78×72 tile (radius 9) holding a small preview ([previewWidth]×70,
 * radius 4) with the label under it. The selected one has a 2 dp outline and a check badge.
 */
@Composable
fun TemplateTile(
    label: String,
    selected: Boolean,
    previewWidth: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable BoxScope.() -> Unit,
) {
    Column(
        modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(StoicShapes.Thumbnail)
                .background(StoicColors.TintTile)
                .then(if (selected) Modifier.border(2.dp, StoicColors.TemplateSelected, StoicShapes.Thumbnail) else Modifier),
        ) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(previewWidth, 70.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(StoicCameraColors.TemplateBase),
                content = preview,
            )
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 5.dp)
                        .size(15.dp)
                        .clip(StoicShapes.Pill)
                        .background(StoicColors.PrimaryDark),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(StoicIcons.CheckSmall, contentDescription = null, tint = StoicColors.OnPrimary, modifier = Modifier.size(10.dp))
                }
            }
        }
        Text(label, style = StoicType.LabelStrong, color = StoicColors.PrimaryDark, maxLines = 1, softWrap = false)
    }
}

// ---- Photo posts (03b) --------------------------------------------------------------------

/**
 * A photo post: [photo] (the time-lapse's middle frame) filling a 4:5 box, cropped, with
 * the post template over it, drawn by the same painter as the saved PNG.
 */
@Composable
fun PostPicture(photo: ImageBitmap?, template: PostTemplate, content: TemplateContent, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val painter = remember { TemplatePainter(context) }
    Box(modifier.background(StoicCameraColors.TemplateBase)) {
        if (photo != null) Image(photo, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas -> painter.drawPost(canvas.nativeCanvas, template, content, size.width) }
        }
    }
}

// ---- Creating your time-lapse (03a) -------------------------------------------------------

/**
 * Figma 03a: a 66 dp clip tile, "Creating your time-lapse", the session line, a 176×5
 * progress bar and the privacy note, centred. Also used (with other words and a button)
 * when making it failed or there is no video.
 */
@Composable
fun CreatingTimelapse(
    title: String,
    line: String,
    progress: Float?,
    note: String,
    modifier: Modifier = Modifier,
    action: Pair<String, () -> Unit>? = null,
) {
    Column(
        modifier.fillMaxSize().padding(horizontal = StoicSpacing.ScreenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(17.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(66.dp).clip(RoundedCornerShape(20.dp)).background(StoicColors.Tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(StoicIcons.Clip, contentDescription = null, tint = StoicColors.Primary, modifier = Modifier.size(29.dp))
        }
        Text(title, style = StoicType.StudioSheetTitle, color = StoicColors.Ink, textAlign = TextAlign.Center)
        Text(line, style = StoicType.BodyTight, color = StoicColors.MutedForm, textAlign = TextAlign.Center)
        if (progress != null) ProgressBar(progress)
        Text(note, style = StoicType.Label, color = StoicColors.MutedForm, textAlign = TextAlign.Center)
        if (action != null) {
            StoicButton(action.first, action.second, Modifier.width(200.dp), color = StoicButtonColor.Dark)
        }
    }
}

/** 176×5, radius 3: pale track, sage fill. */
@Composable
private fun ProgressBar(fraction: Float) {
    Box(Modifier.width(176.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(StoicColors.ProgressTrack)) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(StoicColors.ProgressFill),
        )
    }
}

// ---- Share your time-lapse (03c) ----------------------------------------------------------

/** One row of a share sheet: a [ShareTarget], or Save (null). */
data class Destination(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val tile: Color,
    val ink: Color,
    val target: ShareTarget?,
)

/** Figma 03c (video). */
val VIDEO_DESTINATIONS = listOf(
    Destination("Instagram Story", "Full-screen story", StoicIcons.Camera, StoicColors.ShareInstagramTile, StoicColors.ShareInstagramInk, ShareTarget.InstagramStory),
    Destination("Instagram Reel", "Vertical video", StoicIcons.Clip, StoicColors.ShareInstagramTile, StoicColors.ShareInstagramInk, ShareTarget.InstagramReel),
    Destination("WhatsApp Status", "Share to your status", StoicIcons.Message, StoicColors.ShareWhatsAppTile, StoicColors.ShareWhatsAppInk, ShareTarget.WhatsAppStatus),
    Destination("More apps", "Open device sharing options", StoicIcons.More, StoicColors.ShareNeutralTile, StoicColors.PrimaryDark, ShareTarget.MoreApps),
    Destination("Save MP4", "Save a copy to your device", StoicIcons.Download, StoicColors.ShareNeutralTile, StoicColors.PrimaryDark, null),
)

/** Figma 03d (photo post). */
val POST_DESTINATIONS = listOf(
    Destination("Instagram Post", "Share to your feed", StoicIcons.Camera, StoicColors.ShareInstagramTile, StoicColors.ShareInstagramInk, ShareTarget.InstagramPost),
    Destination("Instagram Story", "Share your session card", StoicIcons.Photo, StoicColors.ShareInstagramTile, StoicColors.ShareInstagramInk, ShareTarget.InstagramStory),
    Destination("WhatsApp Status", "Share to your status", StoicIcons.Message, StoicColors.ShareWhatsAppTile, StoicColors.ShareWhatsAppInk, ShareTarget.WhatsAppStatus),
    Destination("More apps", "Open device sharing options", StoicIcons.More, StoicColors.ShareNeutralTile, StoicColors.PrimaryDark, ShareTarget.MoreApps),
    Destination("Save PNG", "Save a copy to your device", StoicIcons.Download, StoicColors.ShareNeutralTile, StoicColors.PrimaryDark, null),
)

/**
 * Figma 03c / 03d: grabber 39×4, [title] ("Share your time-lapse" / "Share your post") with
 * [subtitle] ("Evening study · MP4 · 9:16 · 18s") and a 42 dp close button, then five 57 dp
 * rows split by dividers. The caller puts it at the bottom over [StoicColors.ScrimShare].
 */
@Composable
fun ShareSheet(
    title: String,
    subtitle: String,
    destinations: List<Destination>,
    onPick: (ShareTarget) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(StoicShapes.Sheet)
            .background(StoicColors.Background)
            // Swallow taps so they don't reach the scrim (which closes the sheet).
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(39.dp, 4.dp).clip(RoundedCornerShape(3.dp)).background(StoicColors.ShareGrabber))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = StoicSpacing.SheetHorizontal, end = StoicSpacing.SheetHorizontal - 2.dp, top = 15.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f).padding(top = 3.dp)) {
                Text(title, style = StoicType.StudioSheetTitle, color = StoicColors.Ink)
                Spacer(Modifier.height(7.dp))
                Text(subtitle, style = StoicType.BodySmall, color = StoicColors.MutedForm)
            }
            CloseButton(onClick = onClose, size = 42.dp)
        }
        Spacer(Modifier.height(9.dp))
        Column(Modifier.padding(horizontal = StoicSpacing.SheetHorizontal).padding(bottom = 16.dp)) {
            destinations.forEachIndexed { index, d ->
                if (index > 0) StoicDivider(color = StoicColors.ShareDivider)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(57.dp)
                        .clickable(role = Role.Button) { if (d.target != null) onPick(d.target) else onSave() },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(36.dp).clip(StoicShapes.Tab).background(d.tile), contentAlignment = Alignment.Center) {
                        Icon(d.icon, contentDescription = null, tint = d.ink, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(d.title, style = StoicType.ShareRowTitle, color = StoicColors.Ink)
                        Text(d.description, style = StoicType.Label, color = StoicColors.MutedForm)
                    }
                    Icon(StoicIcons.Next, contentDescription = null, tint = StoicColors.Primary, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

val PREVIEW_WIDTH = 188.dp
val PREVIEW_HEIGHT = 334.dp
private val PreviewShape = RoundedCornerShape(14.dp)
val POST_WIDTH = 256.dp
val POST_HEIGHT = 320.dp
