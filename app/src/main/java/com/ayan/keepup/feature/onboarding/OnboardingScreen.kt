package com.ayan.keepup.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.StepDots
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogo
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogoSize
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import kotlinx.coroutines.launch

/** One onboarding page (Figma "Onboarding 01–04"). */
private data class OnboardingPage(
    val overline: String,
    val title: String,
    val body: String,
    val illustration: @Composable BoxScope.() -> Unit,
)

private val Pages = listOf(
    OnboardingPage(
        "RECORDING", "Record at your\nown pace.",
        "Start when you’re ready and stop when you’re done. There’s no preset session length.",
    ) { RecordingIllustration() },
    OnboardingPage(
        "TIME-LAPSES", "Turn focus into\na time-lapse.",
        "Choose a template for your session, then save your clip or share it to your Story.",
    ) { TimelapseIllustration() },
    OnboardingPage(
        "LEADERBOARDS", "See how your\ngroup is doing.",
        "Compare focus time in your study group, or see how you rank globally.",
    ) { LeaderboardIllustration() },
    OnboardingPage(
        "PROGRESS", "See your focus\nadd up.",
        "Track hours, active days, and streaks to see how your habits change over time.",
    ) { ProgressIllustration() },
)

/**
 * First-launch introduction (Figma 38:6 / 38:10 / 38:14 / 38:18), shown once. Swipe or "Next"
 * moves between the pages; Back goes one page back. Figma's Skip goes to Log in, which comes
 * with accounts (Part C), so for now Skip and the last page's button open the app.
 * The last page says "Get started" instead of Figma's "Next" (nothing comes after it).
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit, startOnLastPage: Boolean = false) {
    val pager = rememberPagerState(initialPage = if (startOnLastPage) Pages.lastIndex else 0) { Pages.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val last = page == Pages.lastIndex
    BackHandler(enabled = page > 0) { scope.launch { pager.animateScrollToPage(page - 1) } }

    Column(
        Modifier
            .fillMaxSize()
            .stoicPage()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = StoicSpacing.ScreenHorizontal, end = StoicSpacing.ScreenHorizontal, top = StoicSpacing.ScreenTop),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StoicLogo(size = StoicLogoSize.Onboarding, modifier = Modifier.weight(1f))
            Text("%02d / %02d".format(page + 1, Pages.size), style = StoicType.StepCounter, color = StoicColors.Accent)
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { index ->
            PageContent(Pages[index])
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = StoicSpacing.ScreenHorizontal).padding(top = 12.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            StepDots(Pages.size, page)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StoicButton(
                    "Skip", onDone, Modifier.width(94.dp),
                    color = StoicButtonColor.Dark, height = 52.dp, textStyle = StoicType.ButtonSmall, shape = StoicShapes.ButtonLarge,
                )
                StoicButton(
                    if (last) "Get started" else "Next",
                    onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(page + 1) } },
                    modifier = Modifier.weight(1f),
                    color = StoicButtonColor.Sage, height = 52.dp, textStyle = StoicType.ButtonSmall, shape = StoicShapes.ButtonLarge,
                    trailingIcon = StoicIcons.Arrow,
                )
            }
        }
    }
}

@Composable
private fun PageContent(page: OnboardingPage) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()) // small phones / large fonts
            .padding(horizontal = StoicSpacing.ScreenHorizontal)
            .padding(top = 23.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(23.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(304.dp).clip(StoicShapes.Illustration).background(StoicColors.Tint),
            contentAlignment = Alignment.Center,
        ) {
            // Figma's illustrations are 338×304 with absolute positions, centred in the panel.
            Box(Modifier.size(338.dp, 304.dp), content = page.illustration)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(page.overline, style = StoicType.OverlineWide, color = StoicColors.Accent)
            Text(page.title, style = StoicType.OnboardingTitle, color = StoicColors.Ink, modifier = Modifier.semantics { heading() })
            Text(page.body, style = StoicType.OnboardingBody, color = StoicColors.Muted)
        }
    }
}

// ---- Illustrations (positions in Figma's 338×304 box) -----------------------------------------

private fun Modifier.at(x: Dp, y: Dp) = this.offset(x, y)

/** A card with Figma's 1 dp illustration border. */
private fun Modifier.card(x: Dp, y: Dp, w: Dp, h: Dp, shape: androidx.compose.ui.graphics.Shape, fill: androidx.compose.ui.graphics.Color) =
    this.at(x, y).size(w, h).clip(shape).background(fill).border(1.dp, StoicColors.IllustrationBorder, shape)

/** 01: a recording card with a viewfinder, a camera badge and the shutter. */
@Composable
private fun RecordingIllustration() {
    Box(Modifier.card(44.dp, 45.dp, 250.dp, 210.dp, StoicShapes.Illustration, StoicColors.IllustrationCard)) {
        Box(Modifier.at(14.dp, 14.dp).size(220.dp, 126.dp).clip(StoicShapes.IllustrationInner).background(StoicColors.IllustrationFill)) {
            Icon(StoicIcons.Crop, null, tint = StoicColors.IllustrationCrop, modifier = Modifier.at(60.dp, 13.dp).size(100.dp))
            Box(Modifier.at(10.dp, 10.dp).size(31.dp, 24.dp).clip(StoicShapes.IllustrationTile).background(StoicColors.IllustrationBadge)) {
                Icon(StoicIcons.VideoCamera, null, tint = StoicColors.Accent, modifier = Modifier.at(7.dp, 3.dp).size(17.dp))
            }
        }
        Text("Start recording", style = StoicType.CaptionMedium, color = StoicColors.Accent, modifier = Modifier.at(13.dp, 163.dp))
        Box(Modifier.at(105.dp, 149.dp).size(38.dp).border(1.4.dp, StoicColors.Accent, StoicShapes.Pill))
        Box(Modifier.at(110.dp, 154.dp).size(28.dp).clip(StoicShapes.Pill).background(StoicColors.Accent))
    }
}

/** 02: a 9:16 story card in front of a tilted second one. */
@Composable
private fun TimelapseIllustration() {
    // The back card: 114×176 turned −10° inside its 142.8×193.1 bounds at (65, 39.2).
    Box(Modifier.at(65.dp, 39.2.dp).size(142.83.dp, 193.12.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.rotate(-10f).size(114.dp, 176.dp).clip(StoicShapes.IllustrationInner)
                .background(StoicColors.IllustrationFill).border(1.dp, StoicColors.IllustrationBorder, StoicShapes.IllustrationInner),
        )
    }
    Box(Modifier.card(119.dp, 40.dp, 126.dp, 212.dp, StoicShapes.GroupCard, StoicColors.Surface)) {
        Box(Modifier.at(8.dp, 8.dp).size(108.dp, 159.dp).clip(StoicShapes.IllustrationStory).background(StoicColors.StorySky)) {
            Box(Modifier.at(0.dp, 106.dp).size(108.dp, 53.dp).background(StoicColors.StoryHorizon))
            Box(Modifier.at(0.dp, 129.dp).size(108.dp, 30.dp).background(StoicColors.StoryGround))
            Box(Modifier.at(36.dp, 49.dp).size(36.dp).clip(StoicShapes.Pill).background(StoicColors.StoryPlay), contentAlignment = Alignment.Center) {
                Icon(StoicIcons.Play, null, tint = StoicColors.Accent, modifier = Modifier.size(16.dp))
            }
            Text("Evening study", style = StoicType.CaptionStrong, color = StoicColors.StoryInk, modifier = Modifier.at(20.dp, 113.dp))
            Text("2h 00m", style = StoicType.IllustrationValue, color = StoicColors.StoryInk, modifier = Modifier.at(24.dp, 129.dp))
        }
        Text("9:16 Story", style = StoicType.CaptionStrong, color = StoicColors.Accent, modifier = Modifier.at(11.dp, 182.dp))
        Icon(StoicIcons.ShareSmall, null, tint = StoicColors.Accent, modifier = Modifier.at(98.dp, 180.dp).size(15.dp))
    }
}

/** 03: an example group leaderboard (illustration only: these people aren't real users). */
@Composable
private fun LeaderboardIllustration() {
    Box(Modifier.card(38.dp, 47.dp, 262.dp, 200.dp, StoicShapes.ProfileCard, StoicColors.Surface)) {
        Text("Night Owls", style = StoicType.SectionTitle, color = StoicColors.Ink, modifier = Modifier.at(15.dp, 15.dp))
        Text("May 18–24", style = StoicType.CaptionMedium, color = StoicColors.Muted, modifier = Modifier.at(190.dp, 22.dp))
        RankRow(52.dp, "01", "Leo", "32h 15m", highlighted = true)
        RankRow(95.dp, "02", "Maya", "30h 10m")
        Box(Modifier.at(19.dp, 134.dp).size(222.dp, 1.dp).background(StoicColors.IllustrationBorder))
        RankRow(138.dp, "03", "Priya", "27h 45m")
        Text("Group leaderboard", style = StoicType.CaptionMedium, color = StoicColors.Muted, modifier = Modifier.at(14.dp, 178.dp))
    }
}

@Composable
private fun RankRow(y: Dp, rank: String, name: String, time: String, highlighted: Boolean = false) {
    Box(
        Modifier.at(11.dp, y).size(238.dp, 37.dp).clip(StoicShapes.IllustrationTile)
            .background(if (highlighted) StoicColors.Tint else androidx.compose.ui.graphics.Color.Transparent),
    ) {
        Text(rank, style = StoicType.CaptionMedium, color = StoicColors.Muted, modifier = Modifier.at(10.dp, 11.dp))
        Text(name, style = StoicType.IllustrationRow, color = StoicColors.Ink, modifier = Modifier.at(39.dp, 10.dp))
        // Figma left-aligns the times at x 177–178; right-aligned at 11 from the edge looks the same.
        Text(time, style = StoicType.IllustrationRowMedium, color = StoicColors.Accent, modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 11.dp))
    }
}

/** 04: an example week of focus (Friday is the best day). */
@Composable
private fun ProgressIllustration() {
    Box(Modifier.card(37.dp, 47.dp, 264.dp, 200.dp, StoicShapes.ProfileCard, StoicColors.Surface)) {
        Text("FOCUS TIME", style = StoicType.IllustrationOverline, color = StoicColors.Accent, modifier = Modifier.at(15.dp, 15.dp))
        Text("24h 40m", style = StoicType.IllustrationNumber, color = StoicColors.Ink, modifier = Modifier.at(14.dp, 31.dp))
        Text("May 18–24", style = StoicType.CaptionMedium, color = StoicColors.Muted, modifier = Modifier.at(190.dp, 20.dp))
        Box(Modifier.at(15.dp, 80.dp).size(232.dp, 97.dp)) {
            listOf(9.dp, 41.dp, 73.dp).forEach { y -> Box(Modifier.at(0.dp, y).size(232.dp, 1.dp).background(StoicColors.IllustrationBorder)) }
            // Bar heights from Figma; all end at y 73.
            val heights = listOf(2f, 32f, 24f, 40f, 64f, 21.36f, 16f)
            heights.forEachIndexed { i, h ->
                val x = (7 + 33 * i).dp
                Box(
                    Modifier.at(x, (73 - h).dp).size(19.dp, h.dp).clip(StoicShapes.StepDot)
                        .background(if (i == 4) StoicColors.Accent else StoicColors.IllustrationBar),
                )
                Box(Modifier.at(x, 80.dp).width(19.dp), contentAlignment = Alignment.TopCenter) {
                    Text("MTWTFSS"[i].toString(), style = StoicType.AxisTall, color = StoicColors.Muted)
                }
            }
        }
        Text("6 active days", style = StoicType.CaptionStrong, color = StoicColors.Accent, modifier = Modifier.at(14.dp, 179.dp))
    }
}

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun OnboardingPreview() = StoicTheme { OnboardingScreen(onDone = {}) }
