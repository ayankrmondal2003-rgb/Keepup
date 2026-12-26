package com.ayan.keepup.debug

import com.ayan.keepup.core.designsystem.theme.DarkColorSet
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.ayan.keepup.core.designsystem.component.stoic.LocalTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.StoicNavBar
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabs
import com.ayan.keepup.core.designsystem.component.stoic.rememberTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerFrame
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.domain.usecase.FocusSpan
import com.ayan.keepup.domain.usecase.SpanKind
import com.ayan.keepup.feature.studio.CelebrationDialog
import com.ayan.keepup.feature.studio.StudioSharingUi
import com.ayan.keepup.feature.studio.ClipState
import com.ayan.keepup.feature.studio.CreatingPage
import com.ayan.keepup.feature.studio.CreatingTimelapse
import com.ayan.keepup.feature.studio.FocusQualityUi
import com.ayan.keepup.feature.studio.POST_DESTINATIONS
import com.ayan.keepup.feature.studio.ShareSheet
import com.ayan.keepup.feature.studio.ShareUi
import com.ayan.keepup.feature.studio.StickerEditor
import com.ayan.keepup.feature.studio.StickerEditorUi
import com.ayan.keepup.feature.studio.StudioContent
import com.ayan.keepup.feature.studio.StudioGridContent
import com.ayan.keepup.feature.studio.StudioTab
import com.ayan.keepup.feature.studio.TimelapseStudioUiState
import com.ayan.keepup.feature.studio.TimelapseUi
import com.ayan.keepup.feature.studio.VIDEO_DESTINATIONS
import com.ayan.keepup.feature.studio.sampleStudioSections
import java.io.File

/**
 * Debug builds only (Momentum M5): the Studio tab, Creating, the Time-lapse studio, the share sheet,
 * the celebration and the sticker editor from made-up sessions, with made-up pictures drawn here
 * from the app's own colours (never the design's photos, never the owner's sessions).
 *   adb shell am start -S -n com.ayan.keepup/.debug.StudioStillActivity --es show <state>
 * States: grid, latestmaking, empty, creating, creatingstart, failed, novideo, video, post, sticker,
 * stickerdark, saving, saved, warning, milestones, share, sharepost, celebration, milestone, twocards,
 * editor, editorpost, editorempty.
 * The video player gets a file that doesn't exist, so it keeps showing the made-up picture.
 */
class StudioStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        applyStillWindow()
        super.onCreate(savedInstanceState)
        val show = intent.getStringExtra("show") ?: "grid"
        stillSharing = intent.getStringExtra("sharing")
        val dir = File(cacheDir, "studiostill").apply { mkdirs() }
        val photos = (0 until 6).map { i -> madeUpPhoto(i).also { save(it, File(dir, "photo_$i.jpg")) } }
        val paths = (0 until 6).map { File(dir, "photo_$it.jpg").path }
        setContent { StoicTheme(uiScale = stillUiScale(), light = stillLight()) { Still(show, paths, photos.map { it.asImageBitmap() }) } }
    }

    private fun save(bitmap: Bitmap, file: File) = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
}

/** A made-up "desk" picture: a soft glow over a dark room, a desk, a few blocks; [seed] moves things about. */
private fun madeUpPhoto(seed: Int): Bitmap {
    val w = 720f
    val h = 1280f
    val bitmap = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, 0f, h, DarkColorSet.TintStage.toArgb(), DarkColorSet.Raised.toArgb(), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
    val glowX = w * (0.25f + 0.12f * (seed % 5))
    val glowY = h * (0.18f + 0.05f * (seed % 3))
    paint.shader = RadialGradient(glowX, glowY, w * 0.6f, DarkColorSet.AccentPale.copy(alpha = 0.7f).toArgb(), 0, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
    paint.shader = null
    val deskTop = h * (0.6f + 0.03f * (seed % 2))
    paint.color = DarkColorSet.Surface.toArgb()
    canvas.drawRect(0f, deskTop, w, h, paint)
    paint.color = DarkColorSet.Muted.toArgb()
    val laptopX = w * (0.12f + 0.08f * (seed % 4))
    canvas.drawRoundRect(RectF(laptopX, deskTop - 230f, laptopX + 330f, deskTop - 10f), 18f, 18f, paint)
    paint.color = DarkColorSet.Tint.toArgb()
    canvas.drawRoundRect(RectF(laptopX + 14f, deskTop - 216f, laptopX + 316f, deskTop - 24f), 10f, 10f, paint)
    listOf(DarkColorSet.Accent, DarkColorSet.Soft, DarkColorSet.Tint).forEachIndexed { i, colour ->
        paint.color = colour.toArgb()
        val bookX = w * 0.62f - 20f * (seed % 3)
        canvas.drawRoundRect(RectF(bookX, deskTop - 40f * (i + 1), bookX + 200f - 18f * i, deskTop - 40f * i - 4f), 6f, 6f, paint)
    }
    return bitmap
}

private const val MISSING_VIDEO = "/nonexistent/studiostill.mp4"
private val CATEGORIES = listOf("Study", "Reading", "Deep work", "Biology", "Languages")
private val CONTENT = TemplateContent(
    title = "Evening study", category = "Study", dateLabel = "Dec 22", focusShort = "1h 50m", focusClock = "01:50:00",
    flipHours = "01", flipMinutes = "50", pauses = 1, breakMinutes = 5,
)
private val RECORD = MilestoneCard("record_longest_session", MilestoneCard.Kind.RECORD, "", "Longest session yet", "3h 05m · up from 2h 40m")
private val HOURS = MilestoneCard("hours_25", MilestoneCard.Kind.MILESTONE, "25h", "25 hours of focus", "Across 21 sessions since Nov 30")
private val STICKER = run {
    val m = 60_000L
    StickerContent(
        title = "Evening study", focusTime = "1h 50m", category = "Study", dateLabel = "Dec 22", streakDays = 6,
        spans = listOf(FocusSpan(0, 50 * m, SpanKind.FOCUS), FocusSpan(50 * m, 55 * m, SpanKind.BREAK), FocusSpan(55 * m, 115 * m, SpanKind.FOCUS)),
    )
}

/** Tier 2 S2's `--es sharing on|off` (debug stills only). */
private var stillSharing: String? = null

private fun ready(photo: String, tab: StudioTab, warning: String? = null, timelapse: TimelapseUi = TimelapseUi.Done(MISSING_VIDEO)) =
    TimelapseStudioUiState.Ready(
        subtitle = "Evening study · Dec 22",
        creatingLine = "Evening study · 1h 50m focus",
        timelapse = timelapse,
        clipSeconds = 45,
        thumbnailPath = photo,
        tab = tab,
        template = VideoTemplate.DEFAULT,
        postTemplate = PostTemplate.DEFAULT,
        content = CONTENT,
        category = "Study",
        categories = CATEGORIES,
        warning = warning,
        creditedSeconds = 6_600,
        sessionStartMillis = 0,
        title = "Evening study",
        automaticTitle = "Evening study",
        ownTitle = false,
        note = null,
        journeyName = null,
        journeyLine = null,
        quality = FocusQualityUi("94", "Deep focus", "On camera the whole time · 1 pause"),
    )

@Composable
private fun Still(show: String, paths: List<String>, photos: List<ImageBitmap>) {
    when (show) {
        "grid", "latestmaking", "empty" -> TabPage {
            val sections = sampleStudioSections(paths)
            StudioGridContent(
                when (show) {
                    "empty" -> emptyList()
                    "latestmaking" -> sections.mapIndexed { i, s ->
                        if (i == 0) s.copy(clips = s.clips.mapIndexed { j, c -> if (j == 0) c.copy(state = ClipState.Making(57)) else c }) else s
                    }
                    else -> sections
                },
                onOpenSession = {},
            )
        }
        "creating", "creatingstart", "failed", "novideo" -> Box(Modifier.fillMaxSize().stoicPage()) {
            CreatingPage("Evening study · Dec 22", onBack = {}) {
                when (show) {
                    "creating", "creatingstart" -> CreatingTimelapse(
                        title = "Creating your time-lapse",
                        line = "Evening study · 1h 50m focus",
                        progress = if (show == "creating") 0.57f else 0.06f,
                        note = "Keep Stoic open while it's made. Your recording stays private until you share.",
                        thumbnailPath = paths[0],
                    )
                    "failed" -> CreatingTimelapse(
                        title = "Couldn't make your time-lapse",
                        line = "Evening study · 1h 50m focus",
                        progress = null,
                        note = "There isn't enough free space on your phone. Free up some space and try again.",
                        thumbnailPath = paths[0],
                        action = "Try again" to {},
                    )
                    else -> CreatingTimelapse(
                        title = "No video to share",
                        line = "Evening study · 1h 50m focus",
                        progress = null,
                        note = "No video of this session was saved, but every minute still counts.",
                        thumbnailPath = null,
                        action = "Done" to {},
                    )
                }
            }
        }
        "editor", "editorpost", "editorempty" -> Box(Modifier.fillMaxSize().stoicPage()) {
            StickerEditor(
                editor = StickerEditorUi(
                    background = if (show == "editorempty") StickerBackground.None else StickerBackground.Image("made-up"),
                    frame = if (show == "editorpost") StickerFrame.Post else StickerFrame.Story,
                ),
                photo = photos[2],
                layout = StickerLayout.entries.first(),
                ink = StickerInk.Light,
                content = STICKER,
                shareMessage = null,
                busy = false,
                onPickMedia = {}, onTakePhoto = {}, onPickFrame = {}, onMove = { _, _, _, _ -> }, onShare = {}, onClose = {},
            )
        }
        else -> Studio(show, paths, photos)
    }
}

/** The studio itself, with the share sheet or the celebration over it for those states. */
@Composable
private fun Studio(show: String, paths: List<String>, photos: List<ImageBitmap>) {
    val tab = when (show) {
        "post", "sharepost" -> StudioTab.Post
        "sticker", "stickerdark" -> StudioTab.Sticker
        else -> StudioTab.Video
    }
    val share = when (show) {
        "saving" -> ShareUi.Making(0.4f)
        "saved" -> ShareUi.Saved("Movies/Stoic")
        else -> ShareUi.Idle
    }
    val milestones = if (show == "milestones" || show == "warning") listOf(RECORD, HOURS) else emptyList()
    val state = ready(paths[0], tab, warning = if (show == "warning") "This session was cut short when the phone ran low on storage. The time you recorded still counts." else null)
        .let { ready ->
            // Tier 2 S2: --es sharing on|off adds the "Shared with followers" row (scroll down to it).
            when (stillSharing) {
                "on" -> ready.copy(sharing = StudioSharingUi(true, "Followers see it after this evening, without the time"), note = "Finished the circuits worksheet")
                "off" -> ready.copy(sharing = StudioSharingUi(false, "Only you see this session"), note = "Finished the circuits worksheet")
                // S3: --es sharing kudos adds made-up kudos (tap the row for the list).
                "kudos" -> ready.copy(
                    sharing = StudioSharingUi(
                        true,
                        "Followers can see it, without the time",
                        com.ayan.keepup.feature.feed.StudioKudosUi(
                            listOf(
                                com.ayan.keepup.feature.feed.KudosPersonUi("p1", "Ana", "Today"),
                                com.ayan.keepup.feature.feed.KudosPersonUi("p2", "Ben", "Today"),
                                com.ayan.keepup.feature.feed.KudosPersonUi("p3", "Cleo", "Yesterday"),
                                com.ayan.keepup.feature.feed.KudosPersonUi("p4", "Dev", "Monday"),
                            ),
                        ),
                    ),
                    note = "Finished the circuits worksheet",
                )
                else -> ready
            }
        }
    Box(Modifier.fillMaxSize().stoicPage()) {
        StudioContent(
            state = state,
            timelapsePath = MISSING_VIDEO,
            postPhoto = photos[0],
            share = share,
            stickerContent = STICKER.copy(milestone = milestones.firstOrNull()),
            stickerLayout = StickerLayout.entries.first(),
            stickerInk = if (show == "stickerdark") StickerInk.Dark else StickerInk.Light,
            onPickStickerLayout = {}, onPickStickerInk = {}, onSave = {}, onOpenEditor = {}, onSetTitle = {}, onSetNote = {},
            milestones = milestones,
            onMilestoneSticker = {}, onOpenJourney = {}, onPickTab = {}, onPickTemplate = {}, onPickPostTemplate = {}, onPickCategory = {},
            onShare = {}, onDiscard = {}, onBack = {},
        )
        if (show == "share" || show == "sharepost") {
            Box(Modifier.fillMaxSize().background(StoicColors.ScrimShare))
            ShareSheet(
                title = if (tab == StudioTab.Post) "Share your post" else "Share your time-lapse",
                subtitle = if (tab == StudioTab.Post) "Evening study · PNG · 4:5" else "Evening study · MP4 · 9:16 · 45s",
                destinations = if (tab == StudioTab.Post) POST_DESTINATIONS else VIDEO_DESTINATIONS,
                onPick = {}, onSave = {}, onClose = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        when (show) {
            "celebration" -> CelebrationDialog(listOf(RECORD), onMakeSticker = {}, onDismiss = {})
            "milestone" -> CelebrationDialog(listOf(HOURS), onMakeSticker = {}, onDismiss = {})
            "twocards" -> CelebrationDialog(listOf(RECORD, HOURS), onMakeSticker = {}, onDismiss = {})
        }
    }
}

/** A tab page under the floating bar, Studio selected. */
@Composable
private fun TabPage(content: @Composable () -> Unit) {
    val space = rememberTabBarSpace()
    Box(Modifier.fillMaxSize().stoicPage()) {
        CompositionLocalProvider(LocalTabBarSpace provides space.pageSpace) { content() }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(space.fadeHeight)
                .background(Brush.verticalGradient(*StoicSurfaces.NavFade.toTypedArray())),
        )
        StoicNavBar(StoicTabs, 3, {}, Modifier.align(Alignment.BottomCenter), bottom = space.bottom)
    }
}
