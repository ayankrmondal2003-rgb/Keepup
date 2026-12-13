package com.ayan.keepup.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.component.ChipToggle
import com.ayan.keepup.core.designsystem.component.ChipToggleStyle
import com.ayan.keepup.core.designsystem.component.FocusCard
import com.ayan.keepup.core.designsystem.component.IconCircleButton
import com.ayan.keepup.core.designsystem.component.PillButton
import com.ayan.keepup.core.designsystem.component.PillButtonSize
import com.ayan.keepup.core.designsystem.component.PillButtonVariant
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.StorageUsage
import com.ayan.keepup.domain.usecase.CleanupResult

/**
 * Settings, opened from the Journal gear. There is no mockup: it follows the pushed-screen
 * header of "Set the mood" and the content cards and Ink chips of the other screens.
 * - "full recordings": how long a session's full video stays (1 / 3 / 7 days / forever).
 *   A full video only goes once its time-lapse is made; changing this applies at once.
 * - "storage": what Keepup takes up, free space, and "clean up now".
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    SettingsContent(state, onBack, viewModel::pickKeep, viewModel::cleanUpNow)
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onBack: () -> Unit,
    onPickKeep: (KeepFullRecordings) -> Unit,
    onCleanUp: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(FocusColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, top = FocusSpacing.ScreenTopPushed, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
    ) {
        // Same header as Set the mood: the back arrow sits 12 dp into the left padding.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconCircleButton(FocusIcons.Back, "Back", onBack, iconSize = 22.dp, modifier = Modifier.offset(x = (-12).dp))
            AccentTitle("Your settings", "settings", FocusType.TitleSetup, Modifier.offset(x = (-12).dp))
        }

        FocusCard(contentPadding = PaddingValues(vertical = 18.dp, horizontal = 18.dp)) {
            Text("full recordings", style = FocusType.CardTitle, color = FocusColors.Ink)
            Text(
                "How long a session's full video stays on your phone. After that only its time-lapse is kept. Your photos and study time always stay.",
                style = FocusType.BodyRelaxed, color = FocusColors.Muted, modifier = Modifier.padding(top = 6.dp),
            )
            // Two by two: four chips in one row would cut "3 days" and "forever" short.
            Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KeepFullRecordings.entries.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { keep ->
                            ChipToggle(keep.label, state.keep == keep, { onPickKeep(keep) }, Modifier.weight(1f), ChipToggleStyle.Ink)
                        }
                    }
                }
            }
            waitingMessage(state.waitingForTimelapse)?.let {
                Text(it, style = FocusType.Label, color = FocusColors.Muted, modifier = Modifier.padding(top = 12.dp))
            }
        }

        FocusCard(contentPadding = PaddingValues(vertical = 18.dp, horizontal = 18.dp)) {
            Text("storage", style = FocusType.CardTitle, color = FocusColors.Ink)
            val usage = state.usage
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UsageRow("full recordings", usage?.fullRecordingsBytes)
                UsageRow("time-lapses", usage?.timelapsesBytes)
                UsageRow("photos", usage?.photosBytes)
                Box(Modifier.fillMaxWidth().height(1.dp).background(FocusColors.Border))
                UsageRow("Keepup in total", usage?.totalBytes, strong = true)
                UsageRow("free on your phone", usage?.freeBytes)
            }
            PillButton(
                "Clean up now", onCleanUp, Modifier.padding(top = 16.dp).fillMaxWidth(),
                PillButtonVariant.Secondary, PillButtonSize.Medium,
                enabled = state.keep != KeepFullRecordings.FOREVER && !state.cleaning,
            )
            cleanupMessage(state.keep, state.cleaning, state.lastCleanup)?.let {
                Text(
                    it, style = FocusType.Label, color = FocusColors.Muted,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

/** "time-lapses ........ 45 MB" (a dash while it is being measured). */
@Composable
private fun UsageRow(label: String, bytes: Long?, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (strong) FocusType.LabelStrong else FocusType.Body, color = FocusColors.InkSoft)
        Text(bytes?.let(::storageSize) ?: "–", style = if (strong) FocusType.LabelStrong else FocusType.Body, color = FocusColors.Ink)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SettingsPreview() = FocusTheme {
    SettingsContent(
        SettingsUiState(
            keep = KeepFullRecordings.THREE_DAYS,
            usage = StorageUsage(1_240_000_000, 45_000_000, 800_000, 23_400_000_000),
            waitingForTimelapse = 2,
            lastCleanup = CleanupResult(3, 240_000_000),
        ),
        onBack = {}, onPickKeep = {}, onCleanUp = {},
    )
}
