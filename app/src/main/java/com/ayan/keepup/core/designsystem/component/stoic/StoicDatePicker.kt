package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Picks a day in the Stoic look (not in Figma; Material's date picker brings its own styling),
 * in the same card as the other dialogs: the title, the month with ‹ › to move through months,
 * a Monday-first grid of days (today ringed, the picked day dark, days outside [allowed] faded),
 * then Cancel and [confirmText].
 */
@Composable
fun StoicDatePickerDialog(
    title: String,
    initial: LocalDate,
    allowed: ClosedRange<LocalDate>,
    today: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    confirmText: String = "Done",
) {
    // Saved as numbers, so the picker survives the activity being recreated.
    var picked by rememberSaveable { mutableLongStateOf(initial.coerceIn(allowed).toEpochDay()) }
    var month by rememberSaveable { mutableLongStateOf(YearMonth.from(initial.coerceIn(allowed)).monthIndex()) }
    val shown = YearMonth.of((month / 12).toInt(), (month % 12).toInt() + 1)
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(StoicShapes.HeroCard).background(StoicColors.Background).padding(20.dp)) {
            Text(title, style = StoicType.SectionTitle, color = StoicColors.Ink)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(MONTH.format(shown), style = StoicType.RowTitle, color = StoicColors.Ink, modifier = Modifier.weight(1f))
                MonthButton("Previous month", enabled = shown > YearMonth.from(allowed.start), mirrored = false) { month -= 1 }
                MonthButton("Next month", enabled = shown < YearMonth.from(allowed.endInclusive), mirrored = true) { month += 1 }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                    Text(day, style = StoicType.Caption, color = StoicColors.MutedForm, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(4.dp))
            // Weeks start on Monday: blank cells before the 1st, then every day of the month.
            val offset = shown.atDay(1).dayOfWeek.value - 1
            val cells = List(offset) { null } + (1..shown.lengthOfMonth()).map { shown.atDay(it) }
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day -> DayCell(day, day?.toEpochDay() == picked, day == today, day != null && day in allowed, Modifier.weight(1f)) { picked = it.toEpochDay() } }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Cancel", onDismiss, Modifier.weight(1f), color = StoicButtonColor.Soft)
                StoicButton(confirmText, { onConfirm(LocalDate.ofEpochDay(picked)) }, Modifier.weight(1f))
            }
        }
    }
}

/** One day: a 36 dp circle in a square cell; dark when picked, ringed when it is today. */
@Composable
private fun DayCell(day: LocalDate?, picked: Boolean, today: Boolean, enabled: Boolean, modifier: Modifier, onPick: (LocalDate) -> Unit) {
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        if (day == null) return@Box
        Box(
            Modifier
                .size(36.dp)
                .clip(StoicShapes.Pill)
                .then(if (picked) Modifier.background(StoicColors.PrimaryDark) else Modifier)
                .then(if (today && !picked) Modifier.border(1.dp, StoicColors.Primary, StoicShapes.Pill) else Modifier)
                .clickable(enabled = enabled, role = Role.Button) { onPick(day) }
                .semantics {
                    contentDescription = DAY.format(day)
                    selected = picked
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.dayOfMonth.toString(),
                style = if (picked || today) StoicType.LabelStrong else StoicType.LabelMedium,
                color = when {
                    picked -> StoicColors.OnPrimary
                    !enabled -> StoicColors.TextFaint
                    else -> StoicColors.Ink
                },
            )
        }
    }
}

/** ‹ or ›: a 40 dp light green circle (48 dp touch area), as the pushed pages' back button. */
@Composable
private fun MonthButton(label: String, enabled: Boolean, mirrored: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(StoicShapes.Pill)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp).clip(StoicShapes.Pill).background(StoicColors.Tint), contentAlignment = Alignment.Center) {
            Icon(
                StoicIcons.Back,
                contentDescription = label,
                tint = StoicColors.Primary,
                modifier = Modifier.size(16.dp).graphicsLayer { if (mirrored) scaleX = -1f },
            )
        }
    }
}

private fun YearMonth.monthIndex(): Long = year * 12L + (monthValue - 1)

private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)

@Preview(widthDp = 360)
@Composable
private fun StoicDatePickerPreview() = StoicPreview {
    StoicDatePickerDialog(
        title = "Exam date",
        initial = LocalDate.of(2027, 3, 15),
        allowed = LocalDate.of(2026, 12, 22)..LocalDate.of(2031, 12, 22),
        today = LocalDate.of(2026, 12, 22),
        onConfirm = {},
        onDismiss = {},
    )
}
