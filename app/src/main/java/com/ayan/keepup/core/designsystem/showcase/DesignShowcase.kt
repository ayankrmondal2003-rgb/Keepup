package com.ayan.keepup.core.designsystem.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.component.AvatarCircle
import com.ayan.keepup.core.designsystem.component.AvatarStack
import com.ayan.keepup.core.designsystem.component.CalendarDay
import com.ayan.keepup.core.designsystem.component.ChipToggle
import com.ayan.keepup.core.designsystem.component.ChipToggleStyle
import com.ayan.keepup.core.designsystem.component.DayLevel
import com.ayan.keepup.core.designsystem.component.DotState
import com.ayan.keepup.core.designsystem.component.FieldLabel
import com.ayan.keepup.core.designsystem.component.FloatingPillNavBar
import com.ayan.keepup.core.designsystem.component.FocusCard
import com.ayan.keepup.core.designsystem.component.FrameSwatch
import com.ayan.keepup.core.designsystem.component.IconCircleButton
import com.ayan.keepup.core.designsystem.component.KeepupNavItems
import com.ayan.keepup.core.designsystem.component.PastelStatCard
import com.ayan.keepup.core.designsystem.component.PastelTag
import com.ayan.keepup.core.designsystem.component.PastelTagSize
import com.ayan.keepup.core.designsystem.component.PhotoPlaceholder
import com.ayan.keepup.core.designsystem.component.PillButton
import com.ayan.keepup.core.designsystem.component.PillButtonSize
import com.ayan.keepup.core.designsystem.component.PillButtonVariant
import com.ayan.keepup.core.designsystem.component.PolaroidCard
import com.ayan.keepup.core.designsystem.component.ProgressDots
import com.ayan.keepup.core.designsystem.component.ProgressRing
import com.ayan.keepup.core.designsystem.component.RecordingIndicator
import com.ayan.keepup.core.designsystem.component.RecordingRoundButton
import com.ayan.keepup.core.designsystem.component.RecordingStopButton
import com.ayan.keepup.core.designsystem.component.RecordingTimerText
import com.ayan.keepup.core.designsystem.component.SectionHeader
import com.ayan.keepup.core.designsystem.component.SegmentedGoalBar
import com.ayan.keepup.core.designsystem.component.SoundTile
import com.ayan.keepup.core.designsystem.component.StatusChip
import com.ayan.keepup.core.designsystem.component.StickyNote
import com.ayan.keepup.core.designsystem.component.TapeSpec
import com.ayan.keepup.core.designsystem.component.TintedCard
import com.ayan.keepup.core.designsystem.component.TodoRow
import com.ayan.keepup.core.designsystem.component.WarningCard
import com.ayan.keepup.core.designsystem.component.WeekBar
import com.ayan.keepup.core.designsystem.component.WeekBarChart
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.designsystem.theme.RecordingColors

/**
 * TEMPORARY (step 2): each mockup rebuilt from design-system components with the
 * mockups' sample data, one after another, to compare with the PNGs in `ui design/`.
 * Real screens replace this from step 4.
 */
@Composable
fun DesignShowcase(onStartSession: () -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FocusColors.Background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        SampleLabel("01 · Home")
        HomeSample(onStartSession)
        SampleLabel("02 · Set the mood")
        SetupSample()
        SampleLabel("03 · Recording (dimmed)")
        RecordingSample()
        SampleLabel("04 · Recap and share")
        RecapSample()
        SampleLabel("05 · Journal")
        JournalSample()
        SampleLabel("06 · Study circle")
        CircleSample()
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun SampleLabel(text: String) {
    Text(
        text,
        style = FocusType.Caption,
        color = FocusColors.Muted,
        modifier = Modifier
            .fillMaxWidth()
            .background(FocusColors.Border)
            .padding(vertical = 6.dp, horizontal = 20.dp),
    )
}

/** Tab screens leave room for the floating nav bar (64 + 14) below their content. */
@Composable
private fun TabScreenSample(selectedTab: Int, content: @Composable () -> Unit) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = FocusSpacing.ScreenTopTab)) {
        content()
    }
    FloatingPillNavBar(
        KeepupNavItems, selectedTab, {},
        Modifier.padding(start = 12.dp, end = 12.dp, top = 24.dp, bottom = 14.dp),
    )
}

// ---- 01_Home.html -----------------------------------------------------------

@Composable
private fun HomeSample(onStartSession: () -> Unit) = TabScreenSample(selectedTab = 0) {
    Column(verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("Saturday · 12 December", style = FocusType.DateLine, color = FocusColors.Muted)
                AccentTitle("Good afternoon, you", "you", FocusType.TitleHome, Modifier.padding(top = 4.dp))
                Text("one page at a time", style = FocusType.HandTagline, color = FocusColors.Muted, modifier = Modifier.padding(top = 2.dp))
            }
            AvatarCircle("u", FocusColors.Lilac, textColor = FocusColors.LilacAvatarInk, borderColor = FocusColors.Card, ringColor = FocusColors.Border)
        }

        TintedCard(FocusColors.SageLight, Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 16.dp, horizontal = 18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(0.76f, "76%", contentDescription = "76 percent of today's goal")
                Column(Modifier.weight(1f)) {
                    Text("today you've studied", style = FocusType.Label, color = FocusColors.SageCardInk)
                    Text("4h 32m", style = FocusType.HeroNumber, color = FocusColors.Ink, modifier = Modifier.padding(top = 2.dp))
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PastelTag("goal 6h")
                        PastelTag("7-day streak")
                    }
                }
            }
        }

        Column {
            SectionHeader("today's pages", actionText = "see journal", modifier = Modifier.padding(bottom = 8.dp))
            HomePolaroidRow()
        }

        // Row with align-items: stretch → both cards get the taller one's height.
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val done = remember { mutableStateListOf(true, true, false) }
            StickyNote(Modifier.weight(1f).fillMaxHeight()) {
                Text("to-do today", style = FocusType.HandHeading, color = FocusColors.Ink, modifier = Modifier.padding(bottom = 4.dp))
                listOf("ch. 7 notes", "20 problems", "revise formulas").forEachIndexed { i, label ->
                    TodoRow(label, done[i], { done[i] = it })
                }
            }
            // "in the library": CSS width 118 + 12 padding each side = 142 dp.
            Column(
                Modifier
                    .width(142.dp)
                    .fillMaxHeight()
                    .clip(FocusShapes.CardSmall)
                    .background(FocusColors.Lilac)
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("in the library", style = FocusType.Label, color = FocusColors.LilacInk)
                AvatarStack(listOf("r" to FocusColors.Blush, "a" to FocusColors.SageLight, "k" to FocusColors.Butter), cardColor = FocusColors.Lilac)
                Text("3 friends studying now", style = FocusType.CardText, color = FocusColors.Ink)
            }
        }

        PillButton("Start a study session", onStartSession, Modifier.fillMaxWidth(), leadingIcon = FocusIcons.Sparkle)
    }
}

/**
 * Three small polaroids: 102 dp content + 2×6 padding + 2 dp border = 116 dp each.
 * Like CSS flexbox, they shrink a little when the row is narrower than 3 × 116.
 */
@Composable
private fun HomePolaroidRow() {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp)) {
        val contentWidth: Dp = ((maxWidth / 3) - 14.dp).coerceAtMost(102.dp)
        val items = listOf(
            Triple("chem · 2h 10m", -3f, TapeSpec.small(FocusColors.Butter, 30.dp, 4f)),
            Triple("dsa · 1h 25m", 2f, TapeSpec.small(FocusColors.Blush, 28.dp, -5f)),
            Triple("reading · 57m", -1.5f, TapeSpec.small(FocusColors.Lilac, 32.dp, 3f)),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            items.forEachIndexed { index, (caption, rotation, tape) ->
                PolaroidCard(
                    contentWidth = contentWidth,
                    caption = caption,
                    framePadding = 6.dp,
                    rotationDegrees = rotation,
                    tape = tape,
                    captionStyle = FocusType.HandCaptionSmall,
                    captionPadding = PaddingValues(top = 3.dp, bottom = 4.dp),
                    modifier = if (index == 1) Modifier.padding(top = 6.dp) else Modifier,
                ) { PhotoPlaceholder(Modifier.size(width = 90.dp.coerceAtMost(contentWidth), height = 86.dp)) }
            }
        }
    }
}

// ---- 02_SetTheMood.html -----------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupSample() {
    var mode by remember { mutableStateOf("Stopwatch") }
    var sound by remember { mutableStateOf("Rain") }
    var hush by remember { mutableStateOf(true) }
    var lock by remember { mutableStateOf(false) }
    var dim by remember { mutableStateOf(true) }
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = FocusSpacing.ScreenTopPushed, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconCircleButton(FocusIcons.Back, "Back", {}, iconSize = 22.dp, modifier = Modifier.offset(x = (-12).dp))
            AccentTitle("Set the mood", "mood", FocusType.TitleSetup, Modifier.offset(x = (-12).dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            PolaroidCard(
                contentWidth = (maxWidth - 22.dp).coerceAtMost(300.dp),
                caption = "frame your desk, then breathe",
                rotationDegrees = -1f,
                tape = TapeSpec.large(FocusColors.SageLight, 120.dp, -3f),
            ) {
                Box(Modifier.fillMaxWidth().height(230.dp)) {
                    PhotoPlaceholder(Modifier.fillMaxSize(), "camera preview")
                    IconCircleButton(
                        FocusIcons.SwitchCamera, "Switch camera", {},
                        background = FocusColors.Card.copy(alpha = 0xE6 / 255f),
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp),
                    )
                }
            }
        }
        Column {
            FieldLabel("timer", Modifier.padding(bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Stopwatch", "Countdown", "Pomodoro").forEach { ChipToggle(it, mode == it, { mode = it }) }
            }
            val details = mapOf(
                "Stopwatch" to "open-ended, stop when you feel done",
                "Countdown" to "3 hours, gently",
                "Pomodoro" to "25 min focus, 5 min rest, 4 rounds",
            )
            Text(details.getValue(mode), style = FocusType.TimerDetail, color = FocusColors.SageCardInk, modifier = Modifier.padding(top = 8.dp))
        }
        Column {
            FieldLabel("background sound", Modifier.padding(bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Silence" to FocusIcons.Silence, "Rain" to FocusIcons.Rain, "Lo-fi" to FocusIcons.LoFi, "Café" to FocusIcons.Cafe)
                    .forEach { (label, icon) -> SoundTile(label, icon, sound == label, { sound = label }, Modifier.weight(1f)) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipToggle("Hush notifications", hush, { hush = !hush }, style = ChipToggleStyle.Check)
            ChipToggle("Lock phone", lock, { lock = !lock }, style = ChipToggleStyle.Check)
            ChipToggle("Dim screen", dim, { dim = !dim }, style = ChipToggleStyle.Check)
        }
        PillButton("Begin quietly", {}, Modifier.fillMaxWidth().padding(top = 16.dp))
    }
}

// ---- 03_Recording.html ------------------------------------------------------

@Composable
private fun RecordingSample() {
    Column(
        Modifier
            .fillMaxWidth()
            .height(844.dp)
            .background(RecordingColors.Background)
            .padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            RecordingIndicator("recording softly")
            StatusChip("rain sounds", icon = FocusIcons.Rain)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("round 2 of 4", style = FocusType.HandRecording, color = RecordingColors.Accent)
            RecordingTimerText("1:42", ":07")
            ProgressDots(listOf(DotState.Done, DotState.Current, DotState.Upcoming, DotState.Upcoming), Modifier.padding(top = 4.dp))
            StickyNote(
                color = RecordingColors.Surface,
                shape = FocusShapes.StickyNoteDark,
                rotationDegrees = -1.5f,
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                maxContentWidth = 280.dp,
                modifier = Modifier.padding(top = 22.dp),
            ) {
                Text("finish ch. 7 and 20 problems. you've got this.", style = FocusType.HandNote, color = RecordingColors.Text, textAlign = TextAlign.Center)
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            StatusChip("notifications hushed · screen resting · battery 64%")
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.CenterVertically) {
                RecordingRoundButton(FocusIcons.Pause, "Pause", {})
                RecordingStopButton({})
                RecordingRoundButton(FocusIcons.Cup, "Take a break", {}, iconSize = 20.dp)
            }
        }
    }
}

// ---- 04_Recap.html ----------------------------------------------------------

@Composable
private fun RecapSample() {
    var style by remember { mutableStateOf("Journal") }
    var frame by remember { mutableIntStateOf(0) }
    val frames = listOf("white" to FocusColors.White, "blush" to FocusColors.Blush, "sage" to FocusColors.SageLight, "lilac" to FocusColors.Lilac)
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = FocusSpacing.ScreenTopPushed, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("sat 12 dec · 2:10 to 4:10 pm", style = FocusType.Label, color = FocusColors.Muted)
                AccentTitle("A lovely two hours", "lovely", FocusType.TitleRecap, Modifier.padding(top = 2.dp))
            }
            IconCircleButton(FocusIcons.Trash, "Discard recording", {}, iconSize = 19.dp, iconTint = FocusColors.Muted, modifier = Modifier.offset(x = 10.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            PolaroidCard(
                contentWidth = (maxWidth - 22.dp).coerceAtMost(268.dp),
                caption = "organic chem, finally",
                rotationDegrees = 1.5f,
                tape = TapeSpec.large(FocusColors.Blush, 104.dp, 4f),
                paperColor = frames[frame].second,
                captionStyle = FocusType.HandCaptionLarge,
                captionPadding = PaddingValues(top = 6.dp, bottom = 10.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(270.dp)) {
                    PhotoPlaceholder(Modifier.fillMaxSize(), "time-lapse frame")
                    when (style) {
                        "Minimal" -> Text("2h 00m", style = FocusType.OverlayNumber, color = FocusColors.White, textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
                        "Clock" -> Text("3:52 pm", style = FocusType.OverlayClock, color = FocusColors.Ink,
                            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(FocusShapes.Pill)
                                .background(FocusColors.Card.copy(alpha = 0xE6 / 255f)).padding(vertical = 4.dp, horizontal = 10.dp))
                        "Journal" -> Text("ch. 7 done ✓", style = FocusType.HandCaption.copy(fontSize = FocusType.HandNoteLight.fontSize),
                            color = FocusColors.Ink,
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).rotate(-3f)
                                .background(FocusColors.Butter).padding(vertical = 6.dp, horizontal = 10.dp))
                    }
                }
            }
        }
        WarningCard("Your phone got warm, so we paused at 2:00. Every saved minute still counts.", icon = FocusIcons.Thermometer)
        Column {
            FieldLabel("style", Modifier.padding(bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Minimal", "Journal", "Clock", "None").forEach {
                    ChipToggle(it, style == it, { style = it }, Modifier.weight(1f), ChipToggleStyle.Ink)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            FieldLabel("frame")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                frames.forEachIndexed { i, (name, color) -> FrameSwatch(color, frame == i, "$name frame", { frame = i }) }
            }
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Save video", {}, Modifier.weight(1f), PillButtonVariant.Secondary, PillButtonSize.Medium, enabled = false)
            PillButton("Share to story", {}, Modifier.weight(1.4f), size = PillButtonSize.Medium, enabled = false)
        }
    }
}

// ---- 05_Journal.html --------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalSample() = TabScreenSample(selectedTab = 1) {
    Column(verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column {
                AccentTitle("My journal", "journal", FocusType.TitleHome.copy(lineHeight = FocusType.TitleRecap.lineHeight))
                Text("128 hours of showing up", style = FocusType.HandCaption, color = FocusColors.Muted, modifier = Modifier.padding(top = 2.dp))
            }
            IconCircleButton(FocusIcons.Settings, "Settings", {}, iconSize = 19.dp, iconTint = FocusColors.InkSoft, background = FocusColors.Card, borderColor = FocusColors.Border)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PastelStatCard("this week", "18h 20m", FocusColors.SageLight, FocusColors.SageCardInkStrong, Modifier.weight(1f))
            PastelStatCard("daily avg", "3h 03m", FocusColors.Blush, FocusColors.BlushInk, Modifier.weight(1f))
            PastelStatCard("longest", "5h 40m", FocusColors.Lilac, FocusColors.LilacInk, Modifier.weight(1f))
        }
        FocusCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text("this week", style = FocusType.CardTitle, color = FocusColors.Ink, modifier = Modifier.alignByBaseline())
                Text("3h more than last week", style = FocusType.HandAside, color = FocusColors.SageDark, modifier = Modifier.alignByBaseline())
            }
            WeekBarChart(
                listOf(
                    WeekBar("M", 2.5f, FocusColors.SageLight), WeekBar("T", 1.2f, FocusColors.Lilac),
                    WeekBar("W", 3.8f, FocusColors.Blush), WeekBar("T", 2.6f, FocusColors.Butter),
                    WeekBar("F", 3.7f, FocusColors.SageLight), WeekBar("S", 4.53f, FocusColors.Sage),
                    WeekBar("S", 0f, FocusColors.Track),
                ),
                Modifier.padding(top = 10.dp),
            )
        }
        FocusCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text("december", style = FocusType.CardTitle, color = FocusColors.Ink, modifier = Modifier.alignByBaseline())
                Text("11 of 12 days", style = FocusType.Caption, color = FocusColors.Muted, modifier = Modifier.alignByBaseline())
            }
            SampleMonthGrid(Modifier.padding(top = 10.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PastelTag("chemistry · 8h 10m", background = FocusColors.SageLight, textColor = FocusColors.SageInk, size = PastelTagSize.Regular)
            PastelTag("coding · 6h 30m", background = FocusColors.Lilac, textColor = FocusColors.LilacInk, size = PastelTagSize.Regular)
            PastelTag("reading · 3h 40m", background = FocusColors.Butter, textColor = FocusColors.ButterInkSoft, size = PastelTagSize.Regular)
        }
    }
}

/** December 2026 starts on a Tuesday; grid starts Monday 30 Nov (blank), 7 columns, 6 dp gaps. */
@Composable
private fun SampleMonthGrid(modifier: Modifier = Modifier) {
    val levels = listOf(2, 3, 1, 0, 2, 3, 3, 1, 2, 3, 3, 3)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, style = FocusType.Micro, color = FocusColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        for (week in 0 until 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (dow in 0 until 7) {
                    val day = week * 7 + dow // index 0 = 30 Nov
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day in 1..31) {
                            val level = if (day <= 12) DayLevel.entries[levels[day - 1]] else DayLevel.None
                            CalendarDay(day, level, isToday = day == 12, isFuture = day > 12)
                        } else {
                            Spacer(Modifier.size(30.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---- 06_StudyCircle.html ----------------------------------------------------

@Composable
private fun CircleSample() = TabScreenSample(selectedTab = 2) {
    var cheered by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column {
                AccentTitle("Study circle", "circle", FocusType.TitleHome.copy(lineHeight = FocusType.TitleRecap.lineHeight), accentColor = FocusColors.CircleAccent)
                Text("jee crew · 12 friends", style = FocusType.Label, color = FocusColors.Muted, modifier = Modifier.padding(top = 2.dp))
            }
            PillButton("Invite", {}, variant = PillButtonVariant.Secondary, size = PillButtonSize.Small)
        }
        TintedCard(FocusColors.Lilac, Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
            Column {
                Text("our goal this week", style = FocusType.Label, color = FocusColors.LilacInk)
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("96h", style = FocusType.GoalNumber, color = FocusColors.Ink, modifier = Modifier.alignByBaseline())
                    Text("of 120h together", style = FocusType.GoalSuffix, color = FocusColors.LilacInk, modifier = Modifier.alignByBaseline())
                }
                SegmentedGoalBar(
                    listOf(
                        0.20f to FocusColors.LilacSelectedBorder, 0.18f to FocusColors.Terracotta, 0.15f to FocusColors.Sage,
                        0.13f to FocusColors.Mustard, 0.14f to FocusColors.LilacMid,
                    ),
                    Modifier.padding(top = 12.dp),
                )
                Text("24 more hours and everyone unlocks the sunday wrap", style = FocusType.HandNoteLight, color = FocusColors.LilacInk, modifier = Modifier.padding(top = 10.dp))
            }
        }
        FocusCard(contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("in the library now", style = FocusType.CardTitleSmall, color = FocusColors.Ink)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(FocusColors.Sage))
                    Text("3 studying", style = FocusType.Label, color = FocusColors.SageDark)
                }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(Triple("r", "riya", "2h 05m") to FocusColors.Blush, Triple("a", "arjun", "1h 32m") to FocusColors.SageLight, Triple("k", "kabir", "18m") to FocusColors.Butter)
                    .forEach { (f, color) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            AvatarCircle(f.first, color, diameter = 48.dp, borderColor = FocusColors.Card, ringColor = FocusColors.SageBorder, ringWidth = 2.dp)
                            Text(f.second, style = FocusType.Label, color = FocusColors.Ink)
                            Text(f.third, style = FocusType.Caption, color = FocusColors.Muted)
                        }
                    }
            }
        }
        FocusCard(contentPadding = PaddingValues(12.dp)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PolaroidCard(
                    contentWidth = 80.dp, caption = "3h 15m", framePadding = 5.dp, rotationDegrees = -2f,
                    captionStyle = FocusType.HandCaptionTiny, captionPadding = PaddingValues(top = 2.dp, bottom = 3.dp),
                ) { PhotoPlaceholder(Modifier.size(80.dp, 88.dp)) }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FocusType.LabelStrong.fontWeight, color = FocusColors.Ink)) { append("riya") }
                            append(" · physics · 1h ago")
                        },
                        style = FocusType.Label, color = FocusColors.Muted,
                    )
                    Text("rotational mechanics, done and dusted", style = FocusType.PostTitle, color = FocusColors.Ink)
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(
                            if (cheered) "Cheered · 15" else "Cheer · 14", { cheered = !cheered },
                            variant = if (cheered) PillButtonVariant.Terracotta else PillButtonVariant.Blush, size = PillButtonSize.Tiny,
                        )
                        PillButton("3 notes", {}, variant = PillButtonVariant.Outline, size = PillButtonSize.Tiny)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(FocusShapes.CardSmall).background(FocusColors.Butter).padding(vertical = 12.dp, horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AvatarCircle("m", FocusColors.Card, diameter = 36.dp, fontSizeSp = 15f)
            Text("meera hasn't opened her books yet today", style = FocusType.BodyRelaxed, color = FocusColors.Ink, modifier = Modifier.weight(1f))
            PillButton("Send a nudge", {}, variant = PillButtonVariant.Dark, size = PillButtonSize.Compact)
        }
    }
}

@Preview(widthDp = 390, heightDp = 5200)
@Composable
private fun DesignShowcasePreview() {
    FocusTheme { DesignShowcase() }
}
