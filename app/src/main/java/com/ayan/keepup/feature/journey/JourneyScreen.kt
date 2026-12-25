package com.ayan.keepup.feature.journey

import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.cssLinearGradient
import com.ayan.keepup.core.designsystem.component.stoic.SectionCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicDatePickerDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextField
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.JourneyStamp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The journey page (Phase 4 T4; not in Figma, shown to the owner as a phone still), opened from
 * Profile's journey card or the studio's Journey row: the name, when it started, an optional
 * exam date for the countdown, and a preview of today ("Day 22 of JEE prep · 83 days to go").
 */
@Composable
fun JourneyScreen(onBack: () -> Unit, viewModel: JourneyViewModel = hiltViewModel()) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    StoicPushedPage("Your journey", onBack) {
        val state = ui ?: return@StoicPushedPage
        JourneyContent(
            ui = state,
            canSave = state.valid && viewModel.hasChanges(state),
            onName = viewModel::setName,
            onStart = viewModel::setStart,
            onExam = viewModel::setExam,
            onSave = { viewModel.save(onBack) },
            onEnd = { viewModel.end(onBack) },
        )
    }
}

@Composable
internal fun ColumnScope.JourneyContent(
    ui: JourneyUi,
    canSave: Boolean,
    onName: (String) -> Unit,
    onStart: (LocalDate) -> Unit,
    onExam: (LocalDate?) -> Unit,
    onSave: () -> Unit,
    onEnd: () -> Unit,
) {
    val surfaces = StoicSurfaces.current
    var pickingStart by rememberSaveable { mutableStateOf(false) }
    var pickingExam by rememberSaveable { mutableStateOf(false) }
    var confirmEnd by rememberSaveable { mutableStateOf(false) }

    Text(
        "Name what you're working towards, like an exam. Your videos, posts and stickers show which day of it each session was, and how many days are left.",
        style = StoicType.Body,
        color = StoicColors.Soft,
        modifier = Modifier.padding(bottom = 4.dp),
    )

    // Today in the journey, as the templates will say it: the pale card, as on Profile.
    val (day, left) = ui.todayStamp
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .drawBehind {
                drawRect(cssLinearGradient(surfaces.JourneyCard, 150f, size))
                drawRect(surfaces.JourneyCardRing, size = Size(size.width, 1.dp.toPx()))
            }
            .padding(18.dp),
    ) {
        Text("Today · day", style = StoicType.BodySmallMedium, color = StoicColors.OnPale)
        Text(day.toString(), style = StoicType.BigNumber, color = StoicColors.OnPrimary)
        Text(
            "of ${ui.cleanName.ifEmpty { "your journey" }}",
            style = StoicType.SectionTitleSmall,
            color = StoicColors.OnPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(
            left?.let(JourneyStamp::countdownText) ?: "No exam date: add one for a countdown",
            style = StoicType.LabelMedium,
            color = StoicColors.OnPale,
            modifier = Modifier.padding(top = 3.dp),
        )
    }

    SectionCard {
        StoicTextField(
            value = ui.name,
            onValueChange = onName,
            label = "Name",
            placeholder = "e.g. Exam prep",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
    }

    SectionCard(spacing = 0.dp) {
        DateRow(
            label = "Started",
            value = dateText(ui.start, ui.today),
            actions = listOf("Change" to { pickingStart = true }),
        )
        StoicDivider()
        val exam = ui.exam
        DateRow(
            label = "Exam or deadline",
            value = exam?.let { "${dateText(it, ui.today)} · ${JourneyStamp.countdownText(maxOf(0, it.toEpochDay().minus(ui.today.toEpochDay()).toInt()))}" }
                ?: "Optional: adds a countdown",
            faded = exam == null,
            actions = if (exam == null) listOf("Add" to { pickingExam = true })
            else listOf("Remove" to { onExam(null) }, "Change" to { pickingExam = true }),
        )
    }

    StoicButton(if (ui.editing) "Save changes" else "Start journey", onSave, Modifier.fillMaxWidth().padding(top = 8.dp), height = 56.dp, enabled = canSave)
    if (ui.editing) {
        Text(
            "End this journey",
            style = StoicType.LinkSmall,
            color = StoicColors.Muted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .heightIn(min = StoicSpacing.MinTouchTarget)
                .clickable(role = Role.Button) { confirmEnd = true }
                .padding(horizontal = 12.dp, vertical = 14.dp),
        )
    }

    if (pickingStart) {
        StoicDatePickerDialog(
            title = "When did it start?",
            initial = ui.start,
            allowed = ui.today.minusYears(YEARS)..ui.today,
            today = ui.today,
            onConfirm = { onStart(it); pickingStart = false },
            onDismiss = { pickingStart = false },
        )
    }
    if (pickingExam) {
        StoicDatePickerDialog(
            title = "Exam or deadline",
            initial = ui.exam ?: maxOf(ui.today, ui.start).plusMonths(3),
            allowed = maxOf(ui.today, ui.start)..ui.today.plusYears(YEARS),
            today = ui.today,
            onConfirm = { onExam(it); pickingExam = false },
            onDismiss = { pickingExam = false },
        )
    }
    if (confirmEnd) {
        StoicConfirmDialog(
            title = "End this journey?",
            message = "Your videos, posts and stickers stop showing its day count. Your sessions stay as they are.",
            confirmText = "End journey",
            dismissText = "Keep it",
            onConfirm = { confirmEnd = false; onEnd() },
            onDismiss = { confirmEnd = false },
        )
    }
}

/** "Started · Dec 1, 2026" with its actions on the right ("Change", or "Remove" + "Change"). */
@Composable
private fun DateRow(label: String, value: String, actions: List<Pair<String, () -> Unit>>, faded: Boolean = false) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = StoicType.Caption, color = StoicColors.Soft)
            Text(value, style = StoicType.RowTitle, color = if (faded) StoicColors.Soft else StoicColors.Ink)
        }
        actions.forEach { (text, onClick) ->
            Text(
                text,
                style = StoicType.LinkSmall,
                color = StoicColors.Accent,
                modifier = Modifier
                    .heightIn(min = StoicSpacing.MinTouchTarget)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 8.dp, vertical = 15.dp),
            )
        }
    }
}

/** "Today · Dec 22, 2026" or "Dec 1, 2026". */
private fun dateText(day: LocalDate, today: LocalDate): String =
    if (day == today) "Today · ${DATE.format(day)}" else DATE.format(day)

private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
private const val YEARS = 5L

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun JourneyPreview() = StoicTheme {
    StoicPushedPage("Your journey", onBack = {}) {
        JourneyContent(
            JourneyUi(editing = true, name = "JEE prep", start = LocalDate.of(2026, 12, 1), exam = LocalDate.of(2027, 3, 15), today = LocalDate.of(2026, 12, 22)),
            canSave = false, onName = {}, onStart = {}, onExam = {}, onSave = {}, onEnd = {},
        )
    }
}
