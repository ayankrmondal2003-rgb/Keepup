package com.ayan.keepup.feature.onboarding

import androidx.compose.foundation.layout.heightIn
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.component.stoic.FocusTubes
import com.ayan.keepup.core.designsystem.component.stoic.PageGlow
import com.ayan.keepup.core.designsystem.component.stoic.Podium
import com.ayan.keepup.core.designsystem.component.stoic.PodiumPlace
import com.ayan.keepup.core.designsystem.component.stoic.StepDots
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogo
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogoSize
import com.ayan.keepup.core.designsystem.component.stoic.TubeData
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.feature.studio.TemplateOverlay
import kotlinx.coroutines.launch

/** One first-launch page: a picture above a sage label, a title and a line of text. */
private data class OnboardingPage(
    val label: String,
    val title: String,
    val body: String,
    val picture: @Composable BoxScope.() -> Unit,
)

private val Pages = listOf(
    OnboardingPage(
        "Recording", "Record at your\nown pace.",
        "Start when you’re ready and stop when you’re done. There’s no preset session length.",
    ) { HourglassPicture() },
    OnboardingPage(
        "Time-lapses", "Turn focus into\na time-lapse.",
        "Choose a template for your session, then save your clip or share it to your Story.",
    ) { TemplatesPicture() },
    OnboardingPage(
        "Leaderboards", "See how your\ngroup is doing.",
        "Compare focus time in your study group, or see how you rank globally.",
    ) { PodiumPicture() },
    OnboardingPage(
        "Progress", "See your focus\nadd up.",
        "Track hours, active days, and streaks to see how your habits change over time.",
    ) { WeekPicture() },
)

/** The drawing's picture box (06b: 400 tall, 16 under the header); it shrinks on short screens, never under this. */
private val PictureTallest = 400.dp
private val PictureLowest = 300.dp
/** The label, title and text under the picture, and the room around them (at the normal font size). */
private val TextRoom = 220.dp

/**
 * First launch (drawing 06b; pages 2–4 not drawn, made from the app's own parts as README 7
 * asks: template cards, the podium, the week's tubes), shown once. Swipe or "Next" moves between
 * the pages; Back goes one page back. Skip and the last page's "Get started" go on (to sign-in when
 * this build can sign in, else into the app). Everything in the pictures is made up for them.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit, startOnLastPage: Boolean = false) =
    OnboardingContent(onDone, firstPage = if (startOnLastPage) Pages.lastIndex else 0)

@Composable
internal fun OnboardingContent(onDone: () -> Unit, firstPage: Int = 0) {
    val pager = rememberPagerState(initialPage = firstPage.coerceIn(0, Pages.lastIndex)) { Pages.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val last = page == Pages.lastIndex
    BackHandler(enabled = page > 0) { scope.launch { pager.animateScrollToPage(page - 1) } }
    // 28 from the bottom in the drawing; with Android's buttons, 12 above them.
    val bottom = max(28.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 12.dp)

    Column(
        Modifier
            .fillMaxSize()
            .stoicPage(PageGlow.FirstLaunch)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = StoicSpacing.FormHorizontal, end = StoicSpacing.FormHorizontal, top = StoicSpacing.ScreenTop)
                .heightIn(min = 30.dp), // the logo keeps its own size (it isn't scaled)
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StoicLogo(size = StoicLogoSize.Onboarding, modifier = Modifier.weight(1f))
            Text("${page + 1} of ${Pages.size}", style = StoicType.StepCounter, color = StoicColors.Soft)
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { index ->
            PageContent(Pages[index])
        }
        Column(Modifier.fillMaxWidth().padding(start = StoicSpacing.FormHorizontal, end = StoicSpacing.FormHorizontal, bottom = bottom)) {
            StepDots(
                Pages.size, page,
                Modifier.semantics { contentDescription = "Page ${page + 1} of ${Pages.size}" },
                currentWidth = 26.dp, height = 7.dp,
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Skip", onDone, Modifier.width(104.dp), color = StoicButtonColor.Dark, height = 56.dp)
                StoicButton(
                    if (last) "Get started" else "Next",
                    onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(page + 1) } },
                    modifier = Modifier.weight(1f),
                    color = StoicButtonColor.Sage,
                    height = 56.dp,
                    trailingIcon = StoicIcons.kit(KitIcon.Forward, 20f, 2.28f),
                )
            }
        }
    }
}

@Composable
private fun PageContent(page: OnboardingPage) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // A large system font needs more room for the text: the picture gives way first (down to
        // 300 dp / the font scale), so the text isn't cut off at the dots (README 8.13).
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val pictureHeight = (maxHeight - TextRoom * fontScale).coerceIn(PictureLowest / fontScale, PictureTallest)
        val pictureLight = StoicSurfaces.FirstLaunchLight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { // short screens, large fonts
            Box(
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .height(pictureHeight)
                    .drawBehind { drawPictureLight(pictureLight) }
                    .clearAndSetSemantics {}, // a picture only: the title says it
                contentAlignment = Alignment.Center,
                content = page.picture,
            )
            Column(Modifier.padding(start = StoicSpacing.FormHorizontal, end = StoicSpacing.FormHorizontal, top = 8.dp, bottom = 16.dp)) {
                Text(page.label, style = StoicType.RowTitleStrong, color = StoicColors.Accent)
                Text(
                    page.title,
                    style = StoicType.OnboardingTitle,
                    color = StoicColors.Ink,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                )
                Text(page.body, style = StoicType.OnboardingBody, color = StoicColors.Soft, modifier = Modifier.padding(top = 14.dp))
            }
        }
    }
}

/** The sage light behind the picture: an ellipse 52% × 46% of the box, a little right of the middle. */
private fun DrawScope.drawPictureLight(stops: List<Pair<Float, androidx.compose.ui.graphics.Color>>) {
    val centre = Offset(size.width * 0.52f, size.height * 0.5f)
    val rx = size.width * 0.52f
    val ry = size.height * 0.46f
    if (rx <= 0f || ry <= 0f) return
    val squeeze = ry / rx
    scale(1f, squeeze, pivot = centre) {
        drawCircle(Brush.radialGradient(*stops.toTypedArray(), center = centre, radius = rx), rx, centre)
    }
}

// ---- Pictures ---------------------------------------------------------------------------------

/** 1 (drawn): the 3D hourglass, 386 × 262 at 390 wide. Decoration, not the logo. */
@Composable
private fun HourglassPicture() {
    Image(
        painterResource(R.drawable.progress_hourglass),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.padding(horizontal = 2.dp).fillMaxWidth().aspectRatio(1084f / 736f),
    )
}

/** Made-up session for the template cards (never a real one). */
private val SampleTemplate = TemplateContent(
    title = "Evening Study", category = "Study", dateLabel = "Nov 14", focusShort = "2h 05m", focusClock = "02:05:00",
    flipHours = "02", flipMinutes = "05", pauses = 1, breakMinutes = 10,
)

/**
 * 2 (not drawn): the time-lapse studio's carousel in small: Halo in the middle with the sage rings,
 * Film and Flip see-through at the sides, all over a made-up evening desk instead of a photo.
 */
@Composable
private fun TemplatesPicture() {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val centreHeight = min(313.dp, maxHeight - 48.dp)
        val centreWidth = centreHeight * 9f / 16f
        val sideHeight = centreHeight * 0.82f
        val sideWidth = centreWidth * 0.82f
        val sideShift = centreWidth / 2 + sideWidth / 2 - 2.dp
        listOf(-1 to VideoTemplate.Film, 1 to VideoTemplate.Flip).forEach { (side, template) ->
            TemplateCard(
                template,
                Modifier
                    .offset(x = sideShift * side)
                    .size(sideWidth, sideHeight)
                    .alpha(StoicSurfaces.CAROUSEL_SIDE_ALPHA)
                    .clip(RoundedCornerShape(20.dp)),
            )
        }
        val shape = RoundedCornerShape(24.dp)
        val templateRing = StoicColors.TemplateRing
        val accent = StoicColors.Accent
        TemplateCard(
            VideoTemplate.Halo,
            Modifier
                .size(centreWidth, centreHeight)
                .dropShadow(shape, Shadow(radius = 50.dp, color = StoicSurfaces.PlayerShadow, offset = DpOffset(0.dp, 20.dp)))
                .drawBehind {
                    // 5 dp faint sage, then 2 dp sage, outside the picture (as the carousel).
                    fun ring(outset: Dp, color: androidx.compose.ui.graphics.Color) {
                        val o = outset.toPx()
                        drawRoundRect(color, Offset(-o, -o), Size(size.width + o * 2, size.height + o * 2), CornerRadius(24.dp.toPx() + o))
                    }
                    ring(7.dp, templateRing)
                    ring(2.dp, accent)
                }
                .clip(shape),
        )
    }
}

/** A template drawn by the export's own painter over the made-up desk. */
@Composable
private fun TemplateCard(template: VideoTemplate, modifier: Modifier) {
    val surfaces = StoicSurfaces.current
    Box(
        modifier
            .background(Brush.verticalGradient(*StoicSurfaces.FirstLaunchScene.toTypedArray()))
            .drawBehind {
                val lamp = Offset(size.width * 0.72f, size.height * 0.2f)
                drawCircle(Brush.radialGradient(*surfaces.FirstLaunchLamp.toTypedArray(), center = lamp, radius = size.width * 0.7f), size.width * 0.7f, lamp)
            },
    ) {
        TemplateOverlay(template, SampleTemplate, Modifier.fillMaxSize())
    }
}

/** 3 (not drawn): Ranks' podium with made-up friends (not the drawings' names); "you" are second, in sage. */
@Composable
private fun PodiumPicture() {
    Podium(
        listOf(
            PodiumPlace("sample-ana", "Ana", "A", "26h 10m", 1, 94_200, false, ""),
            PodiumPlace("sample-you", "You", null, "22h 35m", 2, 81_300, true, ""),
            PodiumPlace("sample-ben", "Ben", "B", "18h 50m", 3, 67_800, false, ""),
        ),
        Modifier.padding(horizontal = StoicSpacing.FormHorizontal),
    )
}

/** 4 (not drawn): a made-up week on Progress's tubes, Friday the best day and picked. */
@Composable
private fun WeekPicture() {
    val hours = listOf(3.08f, 4.17f, 2.17f, 4.42f, 6.33f, 1.67f, 3.0f)
    val times = listOf("3h 05m", "4h 10m", "2h 10m", "4h 25m", "6h 20m", "1h 40m", "3h 00m")
    val tubes = hours.mapIndexed { i, h ->
        TubeData(
            fraction = (h / 6f).coerceAtMost(1f),
            bubble = times[i],
            description = "",
            label = "MTWTFSS"[i].toString(),
            best = i == 4,
            current = i == 6,
        )
    }
    StoicCard(Modifier.padding(horizontal = StoicSpacing.FormHorizontal), tinted = true, rim = true, spacing = 8.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Focus time", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f))
            Text("24h 50m", style = StoicType.MetricValue, color = StoicColors.Accent)
        }
        FocusTubes(tubes, picked = 4, onPick = {}, description = "")
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingPreview() = StoicTheme { OnboardingScreen(onDone = {}) }
