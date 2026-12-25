package com.ayan.keepup.core.designsystem.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.CalendarDay
import com.ayan.keepup.core.designsystem.component.stoic.CameraScrim
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.FormLink
import com.ayan.keepup.core.designsystem.component.stoic.GoalTube
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.component.stoic.LivePill
import com.ayan.keepup.core.designsystem.component.stoic.MonthCalendar
import com.ayan.keepup.core.designsystem.component.stoic.OptionTile
import com.ayan.keepup.core.designsystem.component.stoic.OptionsLink
import com.ayan.keepup.core.designsystem.component.stoic.PauseButton
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.PillBadgeColor
import com.ayan.keepup.core.designsystem.component.stoic.PreferenceRow
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.SessionRow
import com.ayan.keepup.core.designsystem.component.stoic.StartButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogo
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogoSize
import com.ayan.keepup.core.designsystem.component.stoic.StoicNavBar
import com.ayan.keepup.core.designsystem.component.stoic.StoicSheet
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabs
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextField
import com.ayan.keepup.core.designsystem.component.stoic.StopButton
import com.ayan.keepup.core.designsystem.component.stoic.sheetSurface
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * The shared Stoic parts and tokens on one scrolling page. Debug builds can open it on the phone:
 * `adb shell am start -n com.ayan.keepup/.debug.StoicShowcaseActivity`. Made-up sample text (never
 * the drawings' sample names), not real data.
 */
@Composable
fun StoicShowcase() {
    StoicTheme {
        var tab by remember { mutableIntStateOf(0) }
        Column(Modifier.fillMaxSize().stoicPage()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = StoicSpacing.ScreenHorizontal)
                    .padding(top = StoicSpacing.ScreenTop, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                ShowcaseLabel("Cards and charts")
                CardsSample()
                ShowcaseLabel("Logo")
                StoicLogo(size = StoicLogoSize.Large)
                StoicLogo(size = StoicLogoSize.Header)
                ShowcaseLabel("Buttons")
                ButtonsSample()
                ShowcaseLabel("Text field")
                FormSample()
                ShowcaseLabel("Preferences sheet")
                SheetSample()
                ShowcaseLabel("Camera controls")
                CameraSample()
                ShowcaseLabel("Type scale")
                TypeSample()
                ShowcaseLabel("Colours")
                ColourSample()
            }
            StoicNavBar(StoicTabs, tab, { tab = it })
        }
    }
}

@Composable
private fun ShowcaseLabel(text: String) {
    Text(
        text,
        style = StoicType.SectionTitleSmall,
        color = StoicColors.Muted,
        modifier = Modifier.padding(top = 20.dp),
    )
}

/** Cards and charts with made-up numbers. */
@Composable
private fun CardsSample() {
    var range by remember { mutableIntStateOf(0) }
    ScreenHeader("Progress", subtitle = "A look at the time you made for focus.")
    SegmentedChips(listOf("Week", "Month", "All time"), range, { range = it })
    StoicCard(tinted = true, rim = true) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Focus time", style = StoicType.SectionTitleSmall, color = StoicColors.Ink)
            Text("Dec 21–27", style = StoicType.LabelMedium, color = StoicColors.Muted)
        }
        Text("24h 40m", style = StoicType.HeroNumber, color = StoicColors.Ink)
        GoalTube(0.62f)
    }
    ContentCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("6-day streak", style = StoicType.RowTitle, color = StoicColors.Ink)
            Text("One focus day from a full week", style = StoicType.Label, color = StoicColors.Muted)
        }
        PillBadge("6 / 7", color = PillBadgeColor.OnTint)
    }
    // The month calendar's cells, one sample week (debug showcase only).
    MonthCalendar(
        days = listOf(0, 2, 1, 3, 4, 1, 2).mapIndexed { i, level -> CalendarDay("${21 + i}", level, isToday = i == 6) },
        firstColumn = 0,
        description = "Sample week",
    )
    StoicCard {
        SessionRow("Evening Study", "Dec 24 · Study", "2h 00m", onClick = {})
        StoicDivider()
        SessionRow("Morning Reading", "Dec 23 · Reading", "1h 40m", onClick = {})
    }
    LinkCard("Study groups", "Sample Group · 4 members", onClick = {})
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ButtonsSample() {
    var studio by remember { mutableIntStateOf(0) }
    var breakIndex by remember { mutableIntStateOf(0) }
    StoicButton("Share video", onClick = {}, icon = StoicIcons.Share)
    StoicButton("Done", onClick = {}, color = StoicButtonColor.Sage)
    StoicButton("Not now", onClick = {}, color = StoicButtonColor.Dark)
    SegmentedChips(listOf("Video", "Photo post"), studio, { studio = it })
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(5, 10, 15).forEachIndexed { i, minutes ->
            OptionTile(minutes, selected = i == breakIndex, onClick = { breakIndex = i }, modifier = Modifier.weight(1f))
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PillBadge("6 / 7")
        PillBadge("18s clip", compact = true)
    }
}

@Composable
private fun FormSample() {
    var name by remember { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxWidth()
            .sheetSurface(StoicShapes.Dialog)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Your name", style = StoicType.SheetTitle, color = StoicColors.Ink)
        StoicTextField(name, { name = it }, label = "Name", placeholder = "Shown in your study groups")
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { FormLink("Privacy policy", onClick = {}) }
        StoicButton("Save", onClick = {}, color = StoicButtonColor.Sage)
    }
}

@Composable
private fun SheetSample() {
    var dnd by remember { mutableStateOf(true) }
    var lock by remember { mutableStateOf(false) }
    var dim by remember { mutableStateOf(true) }
    // Real sheets span the whole screen, so the sample ignores the page's side padding.
    Box(
        Modifier
            // The window's width in this (scaled) density, not Android's own dp.
            .requiredWidth(with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() })
            .background(StoicColors.ScrimSheet)
            .padding(top = 40.dp),
    ) {
        StoicSheet("Recording preferences", onClose = {}) {
            PreferenceRow("Do Not Disturb", "Silence notifications while recording", dnd, { dnd = it })
            StoicDivider(color = StoicColors.DividerSoft)
            PreferenceRow("Lock mode", "Stay on the recording screen", lock, { lock = it })
            StoicDivider(color = StoicColors.DividerSoft)
            PreferenceRow("Dim screen", "Save battery on long sessions", dim, { dim = it })
            Box(Modifier.height(16.dp))
            StoicButton("Done", onClick = {}, color = StoicButtonColor.Sage)
        }
    }
}

@Composable
private fun CameraSample() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(330.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(StoicColors.Surface),
    ) {
        CameraScrim(StoicCameraColors.SessionShade)
        Column(
            Modifier.fillMaxWidth().padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LivePill("Recording", live = true)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Bottom) {
                PauseButton(paused = false, onClick = {})
                StartButton(onClick = {})
                StopButton(onClick = {})
            }
            OptionsLink(onClick = {})
        }
    }
}

@Composable
private fun TypeSample() {
    val styles: List<Pair<String, TextStyle>> = listOf(
        "Record at your own pace." to StoicType.OnboardingTitle,
        "Progress" to StoicType.ScreenTitle,
        "Time-lapse studio" to StoicType.StudioTitle,
        "Recording preferences" to StoicType.SheetTitle,
        "24h 40m" to StoicType.HeroNumber,
        "108h 25m" to StoicType.MetricValue,
        "Focus by category" to StoicType.SectionTitle,
        "Do Not Disturb" to StoicType.RowTitle,
        "A look at the time you made for focus." to StoicType.Body,
        "Silence notifications while recording" to StoicType.BodySmall,
        "Active days" to StoicType.Label,
    )
    styles.forEach { (text, style) -> Text(text, style = style, color = StoicColors.Ink) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColourSample() {
    val swatches = listOf(
        StoicColors.Background, StoicColors.Surface, StoicColors.Sheet, StoicColors.InputFill,
        StoicColors.Ink, StoicColors.Muted, StoicColors.Soft, StoicColors.Accent,
        StoicColors.Accent, StoicColors.Accent, StoicColors.Tint, StoicColors.TintTile,
        StoicColors.Border, StoicColors.BorderForm, StoicColors.BorderSelected, StoicColors.ToggleOff,
        StoicColors.Grabber, StoicColors.TemplateRing,
    ) + StoicColors.ActivityLevels + listOf(
        StoicCameraColors.Glass, StoicCameraColors.ShutterRing, StoicCameraColors.RestingAccent,
        StoicCameraColors.TickOff, StoicColors.ClipPill, StoicColors.PictureRing,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        swatches.forEach { colour ->
            Box(
                Modifier
                    .size(36.dp)
                    .clip(StoicShapes.IconTile)
                    .background(colour)
                    .border(1.dp, StoicColors.Border, StoicShapes.IconTile),
            )
        }
    }
}

@Preview(widthDp = 390, heightDp = 2600)
@Composable
private fun StoicShowcasePreview() = StoicShowcase()
