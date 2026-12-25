package com.ayan.keepup.feature.goals

import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.ChoiceChip
import com.ayan.keepup.core.designsystem.component.stoic.GoalTube
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.SectionCard
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicStepper
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.feature.progress.goalCategoryLabel
import com.ayan.keepup.feature.progress.goalPaceLine
import com.ayan.keepup.feature.progress.periodPhrase

private val PERIOD_LABELS = listOf("Week", "Month", "Year")

/**
 * The goal page (Phase 4 T7; not in Figma, in the journey page's style): a preview of the goal
 * ("ALL FOCUS · THIS WEEK / 20h / about 2h 51m a day · 3h 20m so far"), then every week / month /
 * year, which focus counts, and the hours. Save, or delete a saved goal.
 */
@Composable
fun GoalScreen(onBack: () -> Unit, viewModel: GoalViewModel = hiltViewModel()) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    StoicPushedPage(if (ui?.editing == true) "Your goal" else "New goal", onBack) {
        val state = ui ?: return@StoicPushedPage
        GoalContent(
            ui = state,
            onPeriod = viewModel::setPeriod,
            onCategory = viewModel::setCategory,
            onStep = viewModel::step,
            onSave = { viewModel.save(onBack) },
            onDelete = { viewModel.delete(onBack) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.GoalContent(
    ui: GoalUi,
    onPeriod: (GoalPeriod) -> Unit,
    onCategory: (String?) -> Unit,
    onStep: (up: Boolean) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val form = ui.form

    Text(
        "Aim for a number of hours each week, month or year. Progress shows how far along you are.",
        style = StoicType.Body,
        color = StoicColors.Soft,
        modifier = Modifier.padding(bottom = 4.dp),
    )

    // The goal as Progress will show it: the tinted hero card with the hours between − and +, and its tube.
    StoicCard(tinted = true, rim = true, spacing = 2.dp) {
        Text(
            "${goalCategoryLabel(form.category)} · ${periodPhrase(form.period)}".replaceFirstChar { it.uppercaseChar() },
            style = StoicType.StatusStrong,
            color = StoicColors.Accent,
        )
        StoicStepper(
            value = "${form.hours}h",
            onDown = { onStep(false) },
            onUp = { onStep(true) },
            canDown = ui.canDown,
            canUp = ui.canUp,
            downLabel = "Fewer hours",
            upLabel = "More hours",
            modifier = Modifier.padding(vertical = 10.dp),
        )
        GoalTube(
            (ui.soFarSeconds / (form.hours * 3600f)).coerceIn(0f, 1f),
            Modifier.padding(bottom = 10.dp).clearAndSetSemantics {},
            height = 14.dp,
            glow = false,
        )
        Text(
            goalPaceLine(form.hours, ui.daysInPeriod, ui.soFarSeconds),
            style = StoicType.BodySmall,
            color = StoicColors.Soft,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }

    SectionCard {
        Text("Every", style = StoicType.SectionTitleSmall, color = StoicColors.Ink)
        SegmentedChips(PERIOD_LABELS, selectedIndex = form.period.ordinal, onSelect = { onPeriod(GoalPeriod.entries[it]) })
    }

    SectionCard(spacing = 4.dp) {
        Text("Counts", style = StoicType.SectionTitleSmall, color = StoicColors.Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            ChoiceChip("All focus", selected = form.category == null, onClick = { onCategory(null) })
            ui.categories.forEach { name ->
                ChoiceChip(name, selected = name.equals(form.category, ignoreCase = true), onClick = { onCategory(name) })
            }
        }
    }

    StoicButton(if (ui.editing) "Save changes" else "Save goal", onSave, Modifier.fillMaxWidth().padding(top = 8.dp), height = 56.dp, enabled = ui.canSave)
    if (ui.editing) {
        Text(
            "Delete this goal",
            style = StoicType.LinkSmall,
            color = StoicColors.Muted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .heightIn(min = StoicSpacing.MinTouchTarget)
                .clickable(role = Role.Button) { confirmDelete = true }
                .padding(horizontal = 12.dp, vertical = 14.dp),
        )
    }

    if (confirmDelete) {
        StoicConfirmDialog(
            title = "Delete this goal?",
            message = "Progress stops showing it. Your sessions stay as they are.",
            confirmText = "Delete goal",
            dismissText = "Keep it",
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun GoalPreview() = StoicTheme {
    StoicPushedPage("New goal", onBack = {}) {
        GoalContent(
            GoalUi(
                editing = false,
                form = GoalForm(GoalPeriod.WEEK, null, 20),
                categories = listOf("Study", "Deep work", "Reading", "Other", "physics"),
                daysInPeriod = 7,
                soFarSeconds = 3 * 3600 + 20 * 60,
                canDown = true,
                canUp = true,
                canSave = true,
            ),
            onPeriod = {}, onCategory = {}, onStep = {}, onSave = {}, onDelete = {},
        )
    }
}
