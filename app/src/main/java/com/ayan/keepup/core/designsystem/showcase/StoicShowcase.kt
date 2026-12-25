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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.CalendarDay
import com.ayan.keepup.core.designsystem.component.stoic.CameraScrim
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.FormLink
import com.ayan.keepup.core.designsystem.component.stoic.GoalTube
import com.ayan.keepup.core.designsystem.component.stoic.HeroCard
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.component.stoic.LivePill
import com.ayan.keepup.core.designsystem.component.stoic.MetricsRow
import com.ayan.keepup.core.designsystem.component.stoic.MonthCalendar
import com.ayan.keepup.core.designsystem.component.stoic.OptionTile
import com.ayan.keepup.core.designsystem.component.stoic.OptionsLink
import com.ayan.keepup.core.designsystem.component.stoic.PauseButton
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.PillBadgeColor
import com.ayan.keepup.core.designsystem.component.stoic.PreferenceRow
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeader
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedStyle
import com.ayan.keepup.core.designsystem.component.stoic.SessionRow
import com.ayan.keepup.core.designsystem.component.stoic.StartButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogo
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogoSize
import com.ayan.keepup.core.designsystem.component.stoic.StoicNavBar
import com.ayan.keepup.core.designsystem.component.stoic.StoicSheet
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabs
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextField
import com.ayan.keepup.core.designsystem.component.stoic.StopButton
import com.ayan.keepup.core.designsystem.component.stoic.UnderlineTabs
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Every Stoic token and component on one scrolling page (R1). Debug builds can open it
 * on the phone: `adb shell am start -n com.ayan.keepup/.debug.StoicShowcaseActivity`.
 * Content is sample text from the Figma frames, not real data.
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
                ProductivitySample()
                ShowcaseLabel("Profile pieces")
                ProfileSample()
                ShowcaseLabel("Logo")
                StoicLogo(size = StoicLogoSize.Large)
                StoicLogo(size = StoicLogoSize.Header)
                ShowcaseLabel("Buttons")
                ButtonsSample()
                ShowcaseLabel("Log in form")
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
        text.uppercase(),
        style = StoicType.Overline,
        color = StoicColors.Muted,
        modifier = Modifier.padding(top = 20.dp),
    )
}

/** The top of the Productivity frame, built from the components. */
@Composable
private fun ProductivitySample() {
    var range by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("Productivity", style = StoicType.ScreenTitle, color = StoicColors.Ink)
        Text("A look at the time you made for focus.", style = StoicType.Body, color = StoicColors.Muted)
    }
    SegmentedChips(listOf("Week", "Month", "All time"), range, { range = it })
    HeroCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("FOCUS TIME", style = StoicType.Overline, color = StoicColors.Accent)
            Text("May 18–24", style = StoicType.LabelMedium, color = StoicColors.Muted)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("24h 40m", style = StoicType.HeroNumber, color = StoicColors.Ink)
            Text("18% more than last week", style = StoicType.CaptionStrong, color = StoicColors.Accent)
        }
    }
    MetricsRow(listOf("6" to "Active days", "12" to "Sessions", "6 days" to "Current streak"))
    ContentCard(contentPadding = PaddingValues(11.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(StoicIcons.Check, contentDescription = null, tint = StoicColors.Accent)
            Text("Today · 2h 00m", style = StoicType.RowTitleSmall, color = StoicColors.Ink)
        }
        Text("Daily goal reached", style = StoicType.LabelMedium, color = StoicColors.Accent)
    }
    // The month calendar's cells, one sample week (debug showcase only).
    MonthCalendar(
        days = listOf(0, 2, 1, 3, 4, 1, 2).mapIndexed { i, level -> CalendarDay("${18 + i}", level, isToday = i == 6) },
        firstColumn = 0,
        description = "Sample week",
    )
    GoalTube(0.62f)
}

@Composable
private fun ProfileSample() {
    HeroCard(shape = StoicShapes.ProfileCard, contentPadding = 16.dp, spacing = 16.dp) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Jamie Chen", style = StoicType.Name, color = StoicColors.Ink)
                Text("@jamiefocus", style = StoicType.BodySmall, color = StoicColors.Muted)
            }
            PillBadge("Edit profile", color = PillBadgeColor.OnTint, onClick = {})
        }
        MetricsRow(listOf("108h 25m" to "Focused", "42" to "Sessions", "24" to "Active days"))
    }
    ContentCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("6-day streak", style = StoicType.RowTitle, color = StoicColors.Ink)
            Text("One focus day from a full week", style = StoicType.Label, color = StoicColors.Muted)
        }
        PillBadge("6 / 7")
    }
    SectionHeader("Recent sessions", action = "View all ›", onAction = {})
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        SessionRow("Evening study", "May 24 · Study", "2h 00m", onClick = {})
        StoicDivider()
        SessionRow("Design sprint", "May 23 · Deep work", "2h 40m", onClick = {})
    }
    LinkCard("Night Owls", "Your study group · 18 members", onClick = {})
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ButtonsSample() {
    var studio by remember { mutableIntStateOf(0) }
    var breakIndex by remember { mutableIntStateOf(0) }
    StoicButton("Log in", onClick = {}, height = 54.dp)
    StoicButton("Share video", onClick = {}, icon = StoicIcons.Share)
    StoicButton("Done", onClick = {}, color = StoicButtonColor.Sage)
    StoicButton("Not now", onClick = {}, color = StoicButtonColor.Dark)
    SegmentedChips(listOf("Video", "Photo post"), studio, { studio = it }, style = SegmentedStyle.Solid)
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
    var tab by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.FormSheet)
            .background(StoicColors.Background),
    ) {
        Column(Modifier.padding(StoicSpacing.FormHorizontal), verticalArrangement = Arrangement.spacedBy(40.dp)) {
            StoicLogo(size = StoicLogoSize.Header)
            Text("Welcome back", style = StoicType.Hero, color = StoicColors.Ink)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(StoicShapes.FormSheet)
                .background(StoicColors.Sheet)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            UnderlineTabs(listOf("Log in", "Sign up"), tab, { tab = it })
            StoicTextField(email, { email = it }, label = "Email", placeholder = "you@example.com")
            StoicTextField(password, { password = it }, label = "Password", placeholder = "Enter your password", password = true)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { FormLink("Forgot password?", onClick = {}) }
            StoicButton("Log in", onClick = {}, height = 54.dp)
        }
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
            .requiredWidth(LocalConfiguration.current.screenWidthDp.dp)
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
        "Welcome back" to StoicType.Hero,
        "Productivity" to StoicType.ScreenTitle,
        "Time-lapse studio" to StoicType.StudioTitle,
        "Recording preferences" to StoicType.SheetTitle,
        "24h 40m" to StoicType.HeroNumber,
        "108h 25m" to StoicType.MetricValue,
        "Focus by category" to StoicType.SectionTitle,
        "Do Not Disturb" to StoicType.RowTitle,
        "A look at the time you made for focus." to StoicType.Body,
        "Silence notifications while recording" to StoicType.BodySmall,
        "Active days" to StoicType.Label,
        "FOCUS TIME" to StoicType.Overline,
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
        StoicColors.Grabber, StoicColors.TemplateSelected,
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
