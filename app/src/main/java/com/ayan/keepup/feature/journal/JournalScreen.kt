package com.ayan.keepup.feature.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.component.CalendarDay
import com.ayan.keepup.core.designsystem.component.DayLevel
import com.ayan.keepup.core.designsystem.component.FocusCard
import com.ayan.keepup.core.designsystem.component.IconCircleButton
import com.ayan.keepup.core.designsystem.component.PastelStatCard
import com.ayan.keepup.core.designsystem.component.PastelTag
import com.ayan.keepup.core.designsystem.component.PastelTagSize
import com.ayan.keepup.core.designsystem.component.WeekBar
import com.ayan.keepup.core.designsystem.component.WeekBarChart
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.core.designsystem.theme.FocusType

private val WEEKDAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

/**
 * My journal (05_Journal.html), showing [data] (fake for now, see [FakeJournal]).
 * The settings button has nothing to open yet.
 *
 * @param contentPadding keeps the content clear of the floating nav bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalScreen(contentPadding: PaddingValues, data: JournalData = FakeJournal.data) {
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
                AccentTitle("My journal", "journal", FocusType.TitleHome.copy(lineHeight = FocusType.TitleRecap.lineHeight))
                Text(data.tagline, style = FocusType.HandCaption, color = FocusColors.Muted, modifier = Modifier.padding(top = 2.dp))
            }
            IconCircleButton(
                FocusIcons.Settings, "Settings", onClick = {},
                iconSize = 19.dp, iconTint = FocusColors.InkSoft, background = FocusColors.Card, borderColor = FocusColors.Border,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data.stats.forEach { PastelStatCard(it.label, it.value, it.background, it.labelColor, Modifier.weight(1f)) }
        }

        FocusCard {
            CardHeader("this week") {
                Text(data.weekComparison, style = FocusType.HandAside, color = FocusColors.SageDark, modifier = it)
            }
            WeekBarChart(data.week.map { WeekBar(it.letter, it.hours, it.color) }, Modifier.padding(top = 10.dp))
        }

        FocusCard {
            CardHeader(data.month.name) {
                Text(data.month.summary, style = FocusType.Caption, color = FocusColors.Muted, modifier = it)
            }
            MonthGrid(data.month, Modifier.padding(top = 10.dp))
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            data.subjects.forEach { PastelTag(it.text, background = it.background, textColor = it.textColor, size = PastelTagSize.Regular) }
        }
    }
}

/** Italic card title on the left and a note on the right, sharing a baseline. */
@Composable
private fun CardHeader(title: String, trailing: @Composable (Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Text(title, style = FocusType.CardTitle, color = FocusColors.Ink, modifier = Modifier.alignByBaseline())
        trailing(Modifier.alignByBaseline())
    }
}

/** Weekday letters, then the days in a 7-column grid starting on Monday (6 dp gaps). */
@Composable
private fun MonthGrid(month: JournalMonth, modifier: Modifier = Modifier) {
    val cells = month.firstWeekday + month.daysInMonth
    val weeks = (cells + 6) / 7
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WEEKDAY_LETTERS.forEach {
                Text(it, style = FocusType.Micro, color = FocusColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        for (week in 0 until weeks) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (weekday in 0 until 7) {
                    val day = week * 7 + weekday - month.firstWeekday + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day in 1..month.daysInMonth) {
                            CalendarDay(
                                day,
                                level = month.levels.getOrNull(day - 1) ?: DayLevel.None,
                                isToday = day == month.today,
                                isFuture = day > month.today,
                            )
                        } else {
                            Spacer(Modifier.size(30.dp))
                        }
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun JournalScreenPreview() = FocusTheme { JournalScreen(PaddingValues(bottom = 94.dp)) }
