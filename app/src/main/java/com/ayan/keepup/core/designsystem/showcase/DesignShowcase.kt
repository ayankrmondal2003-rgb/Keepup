package com.ayan.keepup.core.designsystem.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.component.FieldLabel
import com.ayan.keepup.core.designsystem.component.IconCircleButton
import com.ayan.keepup.core.designsystem.component.InfoChip
import com.ayan.keepup.core.designsystem.component.InitialAvatar
import com.ayan.keepup.core.designsystem.component.PhotoPlaceholder
import com.ayan.keepup.core.designsystem.component.Polaroid
import com.ayan.keepup.core.designsystem.component.PrimaryPillButton
import com.ayan.keepup.core.designsystem.component.ProgressRing
import com.ayan.keepup.core.designsystem.component.RecordingIndicator
import com.ayan.keepup.core.designsystem.component.RecordingRoundButton
import com.ayan.keepup.core.designsystem.component.RecordingStatusPill
import com.ayan.keepup.core.designsystem.component.RecordingStopButton
import com.ayan.keepup.core.designsystem.component.RecordingTimerText
import com.ayan.keepup.core.designsystem.component.SecondaryPillButton
import com.ayan.keepup.core.designsystem.component.SectionHeader
import com.ayan.keepup.core.designsystem.component.SelectChip
import com.ayan.keepup.core.designsystem.component.StickyNote
import com.ayan.keepup.core.designsystem.component.TapeSpec
import com.ayan.keepup.core.designsystem.component.TintedCard
import com.ayan.keepup.core.designsystem.component.ToggleChip
import com.ayan.keepup.core.designsystem.component.WarningBanner
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.designsystem.theme.RecordingColors

/**
 * TEMPORARY (step 2): every design-system piece rebuilt with the mockup values,
 * so it can be compared side by side with the PNGs in `ui design/`.
 * Replaced by real navigation in step 4.
 */
@Composable
fun DesignShowcase() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FocusColors.Background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        HomeSample()
        SampleDivider()
        SetupSample()
        SampleDivider()
        RecapSample()
        Spacer(Modifier.height(28.dp))
        RecordingSample()
    }
}

@Composable
private fun SampleDivider() {
    HorizontalDivider(Modifier.padding(vertical = 28.dp), color = FocusColors.Border)
}

// ---- 01_Home.html -----------------------------------------------------------

@Composable
private fun HomeSample() {
    Column(
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = FocusSpacing.ScreenTopTab),
        verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("Saturday · 12 December", style = FocusType.DateLine, color = FocusColors.Muted)
                AccentTitle("Good afternoon, you", "you", FocusType.TitleHome, Modifier.padding(top = 4.dp))
                Text("one page at a time", style = FocusType.HandTagline, color = FocusColors.Muted, modifier = Modifier.padding(top = 2.dp))
            }
            InitialAvatar("u")
        }

        TintedCard(
            color = FocusColors.SageLight,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp, horizontal = 18.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(progress = 0.76f, label = "76%", contentDescription = "76 percent of today's goal")
                Column(Modifier.weight(1f)) {
                    Text("today you've studied", style = FocusType.Label, color = FocusColors.SageCardInk)
                    Text("4h 32m", style = FocusType.HeroNumber, color = FocusColors.Ink, modifier = Modifier.padding(top = 2.dp))
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoChip("goal 6h")
                        InfoChip("7-day streak")
                    }
                }
            }
        }

        Column {
            SectionHeader("today's pages", actionText = "see journal", modifier = Modifier.padding(bottom = 8.dp))
            HomePolaroidRow()
        }

        StickyNote(Modifier.widthIn(max = 220.dp)) {
            Text("to-do today", style = FocusType.HandHeading, color = FocusColors.Ink, modifier = Modifier.padding(bottom = 4.dp))
            Text("revise formulas", style = FocusType.Body, color = FocusColors.Ink)
        }

        PrimaryPillButton("Start a study session", onClick = {}, leadingIcon = FocusIcons.Sparkle)
    }
}

/**
 * Three small polaroids. In CSS each is 102 dp of content + 6 dp padding each side
 * + 1 dp border = 116 dp, and flexbox shrinks them slightly when the row is
 * narrower than 3 × 116. We do the same with BoxWithConstraints.
 */
@Composable
private fun HomePolaroidRow() {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp)) {
        val contentWidth: Dp = ((maxWidth / 3) - 14.dp).coerceAtMost(102.dp)
        val items = listOf(
            Triple("chem · 2h 10m", -3f, TapeSpec(FocusColors.tape(FocusColors.Butter), 30.dp, (-8).dp, 42.dp, 14.dp, 4f)),
            Triple("dsa · 1h 25m", 2f, TapeSpec(FocusColors.tape(FocusColors.Blush), 28.dp, (-8).dp, 42.dp, 14.dp, -5f)),
            Triple("reading · 57m", -1.5f, TapeSpec(FocusColors.tape(FocusColors.Lilac), 32.dp, (-8).dp, 42.dp, 14.dp, 3f)),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            items.forEachIndexed { index, (caption, rotation, tape) ->
                Polaroid(
                    contentWidth = contentWidth,
                    caption = caption,
                    framePadding = 6.dp,
                    rotationDegrees = rotation,
                    tape = tape,
                    captionStyle = FocusType.HandCaptionSmall,
                    captionPadding = androidx.compose.foundation.layout.PaddingValues(top = 3.dp, bottom = 4.dp),
                    modifier = if (index == 1) Modifier.padding(top = 6.dp) else Modifier,
                ) {
                    PhotoPlaceholder(Modifier.size(width = 90.dp.coerceAtMost(contentWidth), height = 86.dp))
                }
            }
        }
    }
}

// ---- 02_SetTheMood.html -----------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupSample() {
    var mode by remember { mutableStateOf("Stopwatch") }
    var subject by remember { mutableStateOf("Chemistry") }
    var dim by remember { mutableStateOf(true) }
    var lock by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconCircleButton(FocusIcons.Back, "Back", onClick = {}, iconSize = 22.dp, modifier = Modifier.offset(x = (-12).dp))
            AccentTitle("Set the mood", "mood", FocusType.TitleSetup, Modifier.offset(x = (-12).dp))
        }

        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val contentWidth = (maxWidth - 22.dp).coerceAtMost(300.dp)
            Polaroid(
                contentWidth = contentWidth,
                caption = "frame your desk, then breathe",
                rotationDegrees = -1f,
                tape = TapeSpec(FocusColors.tape(FocusColors.SageLight), 120.dp, (-9).dp, 60.dp, 18.dp, -3f),
            ) {
                Box(Modifier.fillMaxWidth().height(230.dp)) {
                    PhotoPlaceholder(Modifier.fillMaxSize(), label = "camera preview")
                    IconCircleButton(
                        icon = FocusIcons.SwitchCamera,
                        contentDescription = "Switch camera",
                        onClick = {},
                        background = FocusColors.Card.copy(alpha = 0xE6 / 255f),
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp),
                    )
                }
            }
        }

        Column {
            FieldLabel("timer", Modifier.padding(bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Stopwatch", "Countdown", "Pomodoro").forEach { label ->
                    SelectChip(label, selected = mode == label, onClick = { mode = label })
                }
            }
            Text(
                "open-ended, stop when you feel done",
                style = FocusType.TimerDetail,
                color = FocusColors.SageCardInk,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Column {
            FieldLabel("subject", Modifier.padding(bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Chemistry", "DSA", "Reading", "Maths").forEach { label ->
                    SelectChip(label, selected = subject == label, onClick = { subject = label })
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleChip("Dim screen", checked = dim, onCheckedChange = { dim = it })
            ToggleChip("Lock phone", checked = lock, onCheckedChange = { lock = it })
        }

        PrimaryPillButton("Begin quietly", onClick = {})
    }
}

// ---- 04_Recap.html ----------------------------------------------------------

@Composable
private fun RecapSample() {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("sat 12 dec · 2:10 to 4:10 pm", style = FocusType.Label, color = FocusColors.Muted)
                AccentTitle("A lovely two hours", "lovely", FocusType.TitleRecap, Modifier.padding(top = 2.dp))
            }
            IconCircleButton(
                FocusIcons.Trash, "Discard recording", onClick = {},
                iconSize = 19.dp, iconTint = FocusColors.Muted, modifier = Modifier.offset(x = 10.dp),
            )
        }

        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val contentWidth = (maxWidth - 22.dp).coerceAtMost(268.dp)
            Polaroid(
                contentWidth = contentWidth,
                caption = "organic chem, finally",
                rotationDegrees = 1.5f,
                tape = TapeSpec(FocusColors.tape(FocusColors.Blush), 104.dp, (-9).dp, 60.dp, 18.dp, 4f),
                captionStyle = FocusType.HandCaptionLarge,
                captionPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp, bottom = 10.dp),
            ) {
                PhotoPlaceholder(Modifier.fillMaxWidth().height(270.dp), label = "your recording")
            }
        }

        WarningBanner(
            text = "Your phone got warm, so we paused at 2:00. Every saved minute still counts.",
            icon = FocusIcons.Thermometer,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryPillButton("Save video", onClick = {}, modifier = Modifier.weight(1f))
            PrimaryPillButton(
                "Share to story", onClick = {}, height = 54.dp, textStyle = FocusType.ButtonEmphasis,
                modifier = Modifier.weight(1.4f),
            )
        }
    }
}

// ---- 03_Recording.html ------------------------------------------------------

@Composable
private fun RecordingSample() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 700.dp)
            .background(RecordingColors.Background)
            .padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            RecordingIndicator("recording softly")
        }

        Column(
            Modifier.fillMaxWidth().padding(vertical = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("chemistry", style = FocusType.HandRecording, color = RecordingColors.Accent)
            RecordingTimerText("1:42", ":07")
            StickyNote(
                color = RecordingColors.Surface,
                shape = FocusShapes.StickyNoteDark,
                rotationDegrees = -1.5f,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                maxContentWidth = 280.dp,
                modifier = Modifier.padding(top = 26.dp),
            ) {
                Text(
                    "finish ch. 7 and 20 problems. you've got this.",
                    style = FocusType.HandNote,
                    color = RecordingColors.Text,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            RecordingStatusPill("screen resting · battery 64%")
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.CenterVertically) {
                RecordingRoundButton(FocusIcons.Pause, "Pause", onClick = {})
                RecordingStopButton(onClick = {})
                RecordingRoundButton(FocusIcons.Play, "Resume", onClick = {})
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 2400)
@Composable
private fun DesignShowcasePreview() {
    FocusTheme { DesignShowcase() }
}
