package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/** One day in the [WeekBarChart]. */
data class WeekBar(val label: String, val hours: Float, val color: Color)

/**
 * Journal "this week" chart, as in the HTML: a 92 dp row of columns (10 dp gap);
 * each bar is a pill up to 30 dp wide whose height is `hours / maxHours × 76 dp`
 * (a day with 0 h shows a 10 dp stub), with an Inter 10 day letter below (5 dp gap).
 * A day with any time is at least 14 dp tall, so it never looks smaller than an empty day.
 */
@Composable
fun WeekBarChart(
    bars: List<WeekBar>,
    modifier: Modifier = Modifier,
    maxHours: Float = 5f,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(92.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { bar ->
            val barHeight = if (bar.hours <= 0f) 10 else ((bar.hours / maxHours) * 76).roundToInt().coerceIn(14, 76)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    Modifier
                        // Order matters: cap at 30 dp first, then fill up to that cap.
                        .widthIn(max = 30.dp)
                        .fillMaxWidth()
                        .height(barHeight.dp)
                        .clip(FocusShapes.Pill)
                        .background(bar.color),
                )
                Text(bar.label, style = FocusType.Micro, color = FocusColors.Muted)
            }
        }
    }
}

/** How much was studied on a calendar day: 0 = nothing … 3 = a lot. */
enum class DayLevel(val fill: Color, val ink: Color) {
    None(Color.Transparent, FocusColors.MutedLight),
    Light(FocusColors.SagePale, FocusColors.Ink),
    Medium(FocusColors.SageBorder, FocusColors.Ink),
    Strong(FocusColors.Sage, FocusColors.White),
}

/**
 * One day in the Journal month grid: a 30 dp circle with an Inter 11 number.
 * Future days are faint with no fill; today gets a 2 dp ink border.
 */
@Composable
fun CalendarDay(
    day: Int,
    level: DayLevel,
    modifier: Modifier = Modifier,
    isToday: Boolean = false,
    isFuture: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (isFuture) Color.Transparent else level.fill)
            .then(if (isToday) Modifier.border(2.dp, FocusColors.Ink, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.toString(),
            style = FocusType.CalendarDay,
            color = if (isFuture) FocusColors.Faint else level.ink,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun JournalChartsPreview() = PreviewSurface {
    FocusCard {
        WeekBarChart(
            listOf(
                WeekBar("M", 2.5f, FocusColors.SageLight), WeekBar("T", 1.2f, FocusColors.Lilac),
                WeekBar("W", 3.8f, FocusColors.Blush), WeekBar("T", 2.6f, FocusColors.Butter),
                WeekBar("F", 3.7f, FocusColors.SageLight), WeekBar("S", 4.53f, FocusColors.Sage),
                WeekBar("S", 0f, FocusColors.Track),
            ),
        )
        Row(horizontalArrangement = Arrangement.SpaceAround, modifier = Modifier.fillMaxWidth()) {
            CalendarDay(3, DayLevel.Light)
            CalendarDay(4, DayLevel.None)
            CalendarDay(5, DayLevel.Medium)
            CalendarDay(11, DayLevel.Strong)
            CalendarDay(12, DayLevel.Strong, isToday = true)
            CalendarDay(13, DayLevel.None, isFuture = true)
        }
    }
}
