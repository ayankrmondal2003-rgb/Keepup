package com.ayan.keepup.feature.studio

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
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
import com.ayan.keepup.core.designsystem.component.stoic.FitText
import com.ayan.keepup.core.designsystem.component.stoic.RoundIconButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.sageFill
import com.ayan.keepup.core.designsystem.component.stoic.sheetSurface
import com.ayan.keepup.core.designsystem.icon.KitFill
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.DarkColorSet
import com.ayan.keepup.core.designsystem.theme.DarkLook
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.data.share.ShareTarget
import com.ayan.keepup.data.timelapse.TemplatePainter
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.VideoTemplate
import java.io.File

// ---- The studio's head ---------------------------------------------------------------------

/**
 * The top of the Time-lapse studio and of Creating (drawings 04b, 04c): a round glass back
 * button, "Time-lapse studio" with the session's [subtitle], and the clip's length on the right.
 */
@Composable
fun StudioHead(subtitle: String, onBack: () -> Unit, modifier: Modifier = Modifier, title: String = "Time-lapse studio", pill: String? = null) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(StoicIcons.kit(KitIcon.Back, 22f, 1.6f), "Back", onBack)
        Column(Modifier.weight(1f)) {
            FitText(title, style = StoicType.StudioTitle, color = StoicColors.Ink)
            Text(subtitle, style = StoicType.BodySmall, color = StoicColors.Soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (pill != null) {
            Text(
                pill,
                style = StoicType.LabelMedium,
                color = StoicColors.Ink,
                softWrap = false,
                modifier = Modifier
                    .height(32.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicColors.PillFill)
                    .wrapContentHeight()
                    .padding(horizontal = 13.dp),
            )
        }
    }
}

/** A 64 dp play mark: dark glass, a light ring, a sage triangle (the Latest card, a paused preview). */
@Composable
internal fun PlayMark(modifier: Modifier = Modifier) {
    // Always on a photo or a video: the dark colours in both looks (light README 1).
    val colors = DarkColorSet
    Box(
        modifier
            .size(64.dp)
            .clip(StoicShapes.Pill)
            .background(colors.PlayFill)
            .border(1.5.dp, colors.PlayRing, StoicShapes.Pill),
        contentAlignment = Alignment.Center,
    ) {
        Icon(StoicIcons.kitFilled(KitFill.Play, 28f), contentDescription = null, tint = colors.Accent)
    }
}

// ---- Template preview ------------------------------------------------------------------

/**
 * The player in the middle of the carousel: the time-lapse playing full-bleed, muted and looping,
 * with the template drawn over it live. Tap to pause or play. The video stops while the app is in
 * the background and is released with the screen. The caller gives the size and the shape.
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
            .background(DarkColorSet.TintStage)
            .semantics { contentDescription = "${template.label} template preview of your time-lapse" }
            .clickable(
                remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = if (userPaused) "Play" else "Pause",
            ) { userPaused = !userPaused },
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
        if (userPaused) PlayMark(Modifier.align(Alignment.Center))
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

/** A still of a video template (the carousel's sides): the session's photo with the template over it. */
@Composable
fun TemplateStill(thumbnailPath: String?, template: VideoTemplate, content: TemplateContent, modifier: Modifier = Modifier) {
    Box(modifier.background(DarkColorSet.TintStage)) {
        SessionPhoto(thumbnailPath, Modifier.fillMaxSize(), showPlaceholder = false)
        TemplateOverlay(template, content, Modifier.fillMaxSize())
    }
}

// ---- The template carousel (04c) ----------------------------------------------------------

/** The video player's size in the carousel (drawing 04c); its stills beside it are 168 wide. */
val VIDEO_CENTRE = DpSize(206.dp, 366.dp)
/** Photo posts (4:5) and stickers in the carousel. */
val POST_CENTRE = DpSize(256.dp, 320.dp)
/** The stills beside the middle, as a share of its size (168 / 206). */
const val CAROUSEL_SIDE_SCALE = 168f / 206f

/**
 * The carousel (drawing 04c): one big middle choice ([centre], the only player) with a 2 dp sage
 * ring, a faint ring round that and a deep shadow, and the previous and next choices as
 * see-through stills at the sides, cut by the screen's edges. Swipe sideways to change; TalkBack
 * gets "Previous" and "Next" actions (the chips under it pick any one too).
 */
@Composable
fun TemplateCarousel(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    centreSize: DpSize,
    label: String,
    modifier: Modifier = Modifier,
    centreRadius: Dp = 24.dp,
    side: @Composable (index: Int, modifier: Modifier) -> Unit,
    centre: @Composable (modifier: Modifier) -> Unit,
) {
    val select by rememberUpdatedState(onSelect)
    val previous = carouselNeighbour(selected, count, -1)
    val next = carouselNeighbour(selected, count, +1)
    var drag by remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(CAROUSEL_HEIGHT)
            .clipToBounds()
            .pointerInput(count, selected) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        val enough = SWIPE_DISTANCE.toPx()
                        if (drag <= -enough && next != null) select(next) else if (drag >= enough && previous != null) select(previous)
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { change, amount ->
                    change.consume()
                    drag += amount
                }
            }
            .semantics {
                contentDescription = "$label, swipe to change"
                customActions = listOfNotNull(
                    previous?.let { CustomAccessibilityAction("Previous") { select(it); true } },
                    next?.let { CustomAccessibilityAction("Next") { select(it); true } },
                )
            },
    ) {
        val centreLeft = (maxWidth - centreSize.width) / 2
        val sideSize = DpSize(centreSize.width * CAROUSEL_SIDE_SCALE, centreSize.height * CAROUSEL_SIDE_SCALE)
        val sideTop = (CAROUSEL_HEIGHT - sideSize.height) / 2
        // The templates' own corner: 9.5% of their width (16 dp on a 168 dp still).
        val sideShape = RoundedCornerShape(sideSize.width * 0.095f)
        // The stills tuck 2 dp under the middle one, as in the drawing.
        listOfNotNull(
            previous?.let { it to centreLeft + 2.dp - sideSize.width },
            next?.takeIf { it != previous }?.let { it to centreLeft + centreSize.width - 2.dp },
        ).forEach { (index, x) ->
            side(
                index,
                Modifier
                    .offset(x, sideTop)
                    .size(sideSize)
                    .alpha(StoicSurfaces.CAROUSEL_SIDE_ALPHA)
                    .clip(sideShape)
                    // Only a glimpse: TalkBack skips it (the chips and the actions above pick it).
                    .clearAndSetSemantics {},
            )
        }
        val shape = RoundedCornerShape(centreRadius)
        val templateRing = StoicColors.TemplateRing
        val accent = StoicColors.Accent
        centre(
            Modifier
                .offset(centreLeft, (CAROUSEL_HEIGHT - centreSize.height) / 2)
                .size(centreSize)
                .dropShadow(shape, Shadow(radius = 50.dp, color = StoicSurfaces.PlayerShadow, offset = DpOffset(0.dp, 20.dp)))
                .drawBehind {
                    // The two rings outside the picture: 5 dp faint sage, then 2 dp sage.
                    fun ring(outset: Dp, color: Color) {
                        val o = outset.toPx()
                        drawRoundRect(color, Offset(-o, -o), Size(size.width + o * 2, size.height + o * 2), CornerRadius(centreRadius.toPx() + o))
                    }
                    ring(7.dp, templateRing)
                    ring(2.dp, accent)
                }
                .clip(shape),
        )
    }
}

/** The choice [step] away from [selected] among [count], going round; null when there is no other. */
fun carouselNeighbour(selected: Int, count: Int, step: Int): Int? =
    if (count < 2) null else ((selected + step) % count + count) % count

private val CAROUSEL_HEIGHT = 372.dp
private val SWIPE_DISTANCE = 48.dp

// ---- Photo posts ----------------------------------------------------------------------------

/**
 * A photo post: [photo] (the time-lapse's middle frame) filling a 4:5 box, cropped, with
 * the post template over it, drawn by the same painter as the saved PNG.
 */
@Composable
fun PostPicture(photo: ImageBitmap?, template: PostTemplate, content: TemplateContent, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val painter = remember { TemplatePainter(context) }
    Box(modifier.background(DarkColorSet.TintStage)) {
        if (photo != null) Image(photo, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas -> painter.drawPost(canvas.nativeCanvas, template, content, size.width) }
        }
    }
}

// ---- Creating your time-lapse (04b) -------------------------------------------------------

/**
 * Drawing 04b, under the [StudioHead]: the session's picture filling with colour from the bottom as
 * the time-lapse is made (a sage line where it has got to), "64%", the title and the session line,
 * and the privacy [note] at the bottom with [footer] (Discard) under it. With [progress] null
 * (it failed, or there is no video) the picture stays dim, there is no percent, and [action]
 * ("Try again", "Done") shows under the line.
 */
@Composable
fun CreatingTimelapse(
    title: String,
    line: String,
    progress: Float?,
    note: String,
    thumbnailPath: String?,
    modifier: Modifier = Modifier,
    action: Pair<String, () -> Unit>? = null,
    footer: @Composable () -> Unit = {},
) {
    // The picture and its texts at the top, the note at the bottom, the room left between them; on a
    // short screen the picture shrinks (keeping its shape) before anything is cut.
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
            CreatingTop(title, line, progress, thumbnailPath, action)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Text(
                note,
                style = StoicType.BodySmall,
                color = StoicColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            footer()
        }
    }
}

/** Creating's picture (206 × 366 at most), the percent, the title, the session line and the action. */
@Composable
private fun ColumnScope.CreatingTop(title: String, line: String, progress: Float?, thumbnailPath: String?, action: Pair<String, () -> Unit>?) {
    Spacer(Modifier.height(58.dp))
    Box(Modifier.weight(1f, fill = false)) {
        CreatingPicture(
            thumbnailPath,
            progress,
            Modifier.heightIn(max = VIDEO_CENTRE.height).aspectRatio(VIDEO_CENTRE.width / VIDEO_CENTRE.height, matchHeightConstraintsFirst = true),
        )
    }
    Spacer(Modifier.height(32.dp))
    if (progress != null) {
        val percent = (progress.coerceIn(0f, 1f) * 100).toInt()
        Text(
            "$percent%",
            style = StoicType.BigPercent,
            color = StoicColors.Ink,
            modifier = Modifier.semantics { contentDescription = "$percent percent made" },
        )
        Spacer(Modifier.height(6.dp))
    }
    Text(title, style = StoicType.SheetTitle, color = StoicColors.Ink, textAlign = TextAlign.Center)
    Spacer(Modifier.height(5.dp))
    Text(line, style = StoicType.Body, color = StoicColors.Soft, textAlign = TextAlign.Center)
    if (action != null) {
        Spacer(Modifier.height(20.dp))
        StoicButton(action.first, action.second, Modifier.width(200.dp), color = StoicButtonColor.Sage, height = 52.dp)
    }
}

/**
 * The picture on Creating: dim and greyer above the line, in full colour below it (the part that is
 * made), a 3 dp sage line with a glow between them; without a photo the made part is sage-tinted.
 */
@Composable
private fun CreatingPicture(path: String?, progress: Float?, modifier: Modifier = Modifier) {
    // The picture and its line keep the dark colours in both looks (light drawing 04b: the line stays
    // sage); only its shadow, which falls on the page, follows the look.
    val shadow = StoicSurfaces.PictureShadow
    DarkLook { CreatingPictureDark(path, progress, shadow, modifier) }
}

@Composable
private fun CreatingPictureDark(path: String?, progress: Float?, shadow: Color, modifier: Modifier) {
    val colors = StoicColors.current
    val shape = RoundedCornerShape(26.dp)
    val made = progress?.coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier
            .dropShadow(shape, Shadow(radius = 60.dp, color = shadow, offset = DpOffset(0.dp, 24.dp)))
            .clip(shape)
            .background(StoicColors.TintStage),
    ) {
        SessionPhoto(path, Modifier.fillMaxSize(), showPlaceholder = false, colorFilter = CreatingDim)
        if (made != null) {
            val cut = { h: Float -> h * (1f - made) }
            if (path != null) {
                SessionPhoto(
                    path,
                    Modifier.fillMaxSize().drawWithContent { clipRect(top = cut(size.height)) { this@drawWithContent.drawContent() } },
                    showPlaceholder = false,
                )
            } else {
                Box(Modifier.fillMaxSize().drawBehind { drawRect(colors.Tint, topLeft = Offset(0f, cut(size.height))) })
            }
            Box(
                Modifier
                    .offset(y = maxHeight * (1f - made) - 1.5.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .dropShadow(RectangleShape, Shadow(radius = 22.dp, spread = 7.dp, color = StoicSurfaces.CreatingLineGlow))
                    .background(StoicColors.Accent),
            )
        }
        Box(Modifier.fillMaxSize().border(1.dp, StoicColors.PictureRing, shape))
    }
}

/** CSS's `brightness(.42) saturate(.7)` on the part not made yet. */
private val CreatingDim: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(StoicSurfaces.CREATING_SATURATION)
        val b = StoicSurfaces.CREATING_BRIGHTNESS
        timesAssign(ColorMatrix().apply { setToScale(b, b, b, 1f) })
    },
)

// ---- Share your time-lapse (04e) ----------------------------------------------------------

/** One row of a share sheet: a [ShareTarget], or Save (null). */
data class Destination(
    val title: String,
    val description: String,
    val icon: KitIcon,
    val target: ShareTarget?,
)

/** Drawing 04e (video). The first row is the most likely choice, drawn in sage. */
val VIDEO_DESTINATIONS = listOf(
    Destination("Instagram Story", "Full-screen story", KitIcon.Camera, ShareTarget.InstagramStory),
    Destination("Instagram Reel", "Vertical video", KitIcon.Clip, ShareTarget.InstagramReel),
    Destination("WhatsApp Status", "Share to your status", KitIcon.Chat, ShareTarget.WhatsAppStatus),
    Destination("More apps", "Open device sharing options", KitIcon.More, ShareTarget.MoreApps),
    Destination("Save MP4", "Save a copy to your device", KitIcon.Download, null),
)

/** The photo post's (and a photo sticker's) choices, in the same look. */
val POST_DESTINATIONS = listOf(
    Destination("Instagram Post", "Share to your feed", KitIcon.Camera, ShareTarget.InstagramPost),
    Destination("Instagram Story", "Share your session card", KitIcon.Photo, ShareTarget.InstagramStory),
    Destination("WhatsApp Status", "Share to your status", KitIcon.Chat, ShareTarget.WhatsAppStatus),
    Destination("More apps", "Open device sharing options", KitIcon.More, ShareTarget.MoreApps),
    Destination("Save PNG", "Save a copy to your device", KitIcon.Download, null),
)

/**
 * Drawing 04e: grabber 42×5, [title] ("Share your time-lapse") with [subtitle] ("Evening study · MP4
 * · 9:16 · 30s") and a 44 dp close button, then 68 dp rows split by dividers: a 44 dp icon tile
 * (the first one sage), the name, a line and a chevron. The caller puts it at the bottom over
 * [StoicColors.ScrimShare].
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
            .sheetSurface(StoicShapes.Sheet)
            // Swallow taps so they don't reach the scrim (which closes the sheet).
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = StoicSpacing.SheetHorizontal, end = StoicSpacing.SheetHorizontal, top = 10.dp, bottom = 22.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(42.dp, 5.dp).clip(StoicShapes.Pill).background(StoicColors.Grabber))
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(title, style = StoicType.SheetTitle, color = StoicColors.Ink)
                Text(subtitle, style = StoicType.BodySmall, color = StoicColors.Soft, modifier = Modifier.padding(top = 3.dp))
            }
            CloseButton(onClick = onClose, size = 44.dp)
        }
        Spacer(Modifier.height(14.dp))
        destinations.forEachIndexed { index, d ->
            if (index > 0) StoicDivider()
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clickable(role = Role.Button) { if (d.target != null) onPick(d.target) else onSave() },
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val first = index == 0
                Box(
                    Modifier
                        .size(44.dp)
                        .then(if (first) Modifier.sageFill(StoicShapes.IconTile) else Modifier.clip(StoicShapes.IconTile).background(StoicColors.ShareTile)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        StoicIcons.kit(d.icon, 22f, if (d.icon == KitIcon.More) 3.4f else 1.7f),
                        contentDescription = null,
                        tint = if (first) StoicColors.OnPrimary else StoicColors.Accent,
                    )
                }
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(d.title, style = StoicType.ShareRowTitle, color = StoicColors.Ink)
                    Text(d.description, style = StoicType.Label, color = StoicColors.Muted)
                }
                Icon(StoicIcons.kit(KitIcon.Next, 18f, 1.7f), contentDescription = null, tint = StoicColors.Muted)
            }
        }
    }
}
