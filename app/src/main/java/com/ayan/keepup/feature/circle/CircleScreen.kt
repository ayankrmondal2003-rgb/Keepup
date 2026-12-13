package com.ayan.keepup.feature.circle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.component.AvatarCircle
import com.ayan.keepup.core.designsystem.component.FocusCard
import com.ayan.keepup.core.designsystem.component.PhotoPlaceholder
import com.ayan.keepup.core.designsystem.component.PillButton
import com.ayan.keepup.core.designsystem.component.PillButtonSize
import com.ayan.keepup.core.designsystem.component.PillButtonVariant
import com.ayan.keepup.core.designsystem.component.PolaroidCard
import com.ayan.keepup.core.designsystem.component.SegmentedGoalBar
import com.ayan.keepup.core.designsystem.component.TintedCard
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.core.designsystem.theme.FocusType

/**
 * Study circle (06_StudyCircle.html), showing [data] (fake for now, see [FakeCircle]).
 * Only Cheer reacts (it toggles, as in the mockup); Invite, notes and nudge have
 * nothing behind them until there are accounts.
 *
 * @param contentPadding keeps the content clear of the floating nav bar.
 */
@Composable
fun CircleScreen(contentPadding: PaddingValues, data: CircleData = FakeCircle.data) {
    var cheered by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(contentPadding)
            .padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, top = FocusSpacing.ScreenTopTab),
        verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                AccentTitle(
                    "Study circle", "circle", FocusType.TitleHome.copy(lineHeight = FocusType.TitleRecap.lineHeight),
                    accentColor = FocusColors.CircleAccent,
                )
                Text(data.groupLine, style = FocusType.Label, color = FocusColors.Muted, modifier = Modifier.padding(top = 2.dp))
            }
            PillButton("Invite", {}, variant = PillButtonVariant.Secondary, size = PillButtonSize.Small)
        }

        GoalCard(data)
        StudyingNowCard(data.studyingNow)
        PostCard(data.post, cheered, onCheer = { cheered = !cheered })
        NudgeCard(data.nudge)
    }
}

@Composable
private fun GoalCard(data: CircleData) {
    TintedCard(FocusColors.Lilac, Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column {
            Text("our goal this week", style = FocusType.Label, color = FocusColors.LilacInk)
            Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${data.goalDoneHours}h", style = FocusType.GoalNumber, color = FocusColors.Ink, modifier = Modifier.alignByBaseline())
                Text("of ${data.goalHours}h together", style = FocusType.GoalSuffix, color = FocusColors.LilacInk, modifier = Modifier.alignByBaseline())
            }
            SegmentedGoalBar(data.goalParts, Modifier.padding(top = 12.dp))
            Text(data.goalNote, style = FocusType.HandNoteLight, color = FocusColors.LilacInk, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun StudyingNowCard(friends: List<CircleFriend>) {
    FocusCard(contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("in the library now", style = FocusType.CardTitleSmall, color = FocusColors.Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(FocusColors.Sage))
                Text("${friends.size} studying", style = FocusType.Label, color = FocusColors.SageDark)
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            friends.forEach { friend ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AvatarCircle(
                        friend.initial, friend.color, diameter = 48.dp,
                        borderColor = FocusColors.Card, ringColor = FocusColors.SageBorder, ringWidth = 2.dp,
                    )
                    Text(friend.name, style = FocusType.Label, color = FocusColors.Ink)
                    Text(friend.studyingFor, style = FocusType.Caption, color = FocusColors.Muted)
                }
            }
        }
    }
}

@Composable
private fun PostCard(post: CirclePost, cheered: Boolean, onCheer: () -> Unit) {
    FocusCard(contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PolaroidCard(
                contentWidth = 80.dp, caption = post.duration, framePadding = 5.dp, rotationDegrees = -2f,
                captionStyle = FocusType.HandCaptionTiny, captionPadding = PaddingValues(top = 2.dp, bottom = 3.dp),
            ) { PhotoPlaceholder(Modifier.size(80.dp, 88.dp)) }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FocusType.LabelStrong.fontWeight, color = FocusColors.Ink)) { append(post.author) }
                        append(" · ${post.subject} · ${post.whenText}")
                    },
                    style = FocusType.Label, color = FocusColors.Muted,
                )
                Text(post.title, style = FocusType.PostTitle, color = FocusColors.Ink)
                Spacer(Modifier.weight(1f)) // buttons sit at the bottom (margin-top: auto)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        if (cheered) "Cheered · ${post.cheers + 1}" else "Cheer · ${post.cheers}", onCheer,
                        variant = if (cheered) PillButtonVariant.Terracotta else PillButtonVariant.Blush, size = PillButtonSize.Tiny,
                    )
                    PillButton("${post.notes} notes", {}, variant = PillButtonVariant.Outline, size = PillButtonSize.Tiny)
                }
            }
        }
    }
}

@Composable
private fun NudgeCard(nudge: CircleNudge) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(FocusShapes.CardSmall)
            .background(FocusColors.Butter)
            .padding(vertical = 12.dp, horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarCircle(nudge.initial, FocusColors.Card, diameter = 36.dp, fontSizeSp = 15f)
        Text(nudge.text, style = FocusType.BodyRelaxed, color = FocusColors.Ink, modifier = Modifier.weight(1f))
        PillButton("Send a nudge", {}, variant = PillButtonVariant.Dark, size = PillButtonSize.Compact)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun CircleScreenPreview() = FocusTheme { CircleScreen(PaddingValues(bottom = 94.dp)) }
