package com.ayan.keepup.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.component.stoic.SectionCard
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicToggle
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.core.util.formatGoal
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.StorageUsage
import com.ayan.keepup.domain.usecase.CleanupResult
import com.ayan.keepup.feature.signin.accountCardBody
import com.ayan.keepup.feature.signin.accountInitial
import com.ayan.keepup.feature.signin.accountNote
import com.ayan.keepup.feature.signin.syncStatusText

/**
 * Settings, opened from the gear on Profile (decision 10; no Figma frame, the Stoic cards and chips):
 * - Daily goal: 1 / 2 / 3 / 4 / 6 / 8 h, for "Today · 2h 00m" on Progress.
 * - Weekly streak (T7): focus days a week that keep it going, 1–6 (default 3).
 * - Full recordings: how long a session's full video stays (1 / 3 / 7 days / forever). A full
 *   video only goes once its time-lapse is made; a new choice applies at once.
 * - Storage: what Stoic takes up, free space, and "Clean up now".
 * - Study groups (Part C step 15b, signed in): "Show when I'm focusing", on by default.
 * - Crash reports (B12): on by default; the privacy policy points here ("Profile → Settings → Crash reports").
 * - About Stoic (version, privacy, sound credits).
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenAbout: () -> Unit, onSignIn: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    SettingsContent(
        state, onBack, onSignIn, viewModel::signOut, viewModel::pickDailyGoal, viewModel::pickWeeklyTarget, viewModel::pickKeep,
        viewModel::cleanUpNow, viewModel::setCrashReports, onOpenAbout, viewModel::setShowFocusing,
    )
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onPickGoal: (Int) -> Unit,
    onPickWeekly: (Int) -> Unit,
    onPickKeep: (KeepFullRecordings) -> Unit,
    onCleanUp: () -> Unit,
    onCrashReports: (Boolean) -> Unit,
    onOpenAbout: () -> Unit,
    onShowFocusing: (Boolean) -> Unit = {},
) {
    StoicPushedPage("Settings", onBack) {
        // Part C step 13: the optional account. Signing in opens the sign-in screen; signing out
        // needs no confirmation (nothing on the phone changes).
        SectionCard {
            CardHeading("Account", accountCardBody(state.account))
            state.account?.let { AccountRow(it) }
            if (state.account != null) {
                syncStatusText(state.sync)?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted) }
            }
            when {
                state.account != null ->
                    StoicButton("Sign out", onSignOut, Modifier.fillMaxWidth(), color = StoicButtonColor.Soft, enabled = !state.signingOut)
                state.accountAvailable -> StoicButton("Sign in", onSignIn, Modifier.fillMaxWidth(), color = StoicButtonColor.Soft)
                else -> accountNote(available = false)?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted) }
            }
        }

        if (state.account != null) {
            SectionCard {
                SwitchRow("Show when I'm focusing", SHOW_FOCUSING_BODY, state.showFocusing, onShowFocusing)
            }
        }

        SectionCard {
            CardHeading("Daily goal", "How much focus you aim for each day. Progress shows how close you are.")
            ChoiceGrid(DAILY_GOAL_CHOICES.map(::formatGoal), DAILY_GOAL_CHOICES.indexOf(state.dailyGoalMinutes), perRow = 3) {
                onPickGoal(DAILY_GOAL_CHOICES[it])
            }
        }

        SectionCard {
            CardHeading("Weekly streak", "How many focus days a week keep your weekly streak going. Rest days in between don't break it.")
            ChoiceGrid(WEEKLY_TARGET_CHOICES.map(::weeklyTargetLabel), WEEKLY_TARGET_CHOICES.indexOf(state.weeklyStreakTarget), perRow = 3) {
                onPickWeekly(WEEKLY_TARGET_CHOICES[it])
            }
        }

        SectionCard {
            CardHeading(
                "Full recordings",
                "How long a session's full video stays on your phone. After that only its time-lapse is kept. Your photos and focus time always stay.",
            )
            // Two by two: four chips in one row would cut "forever" short on small phones.
            ChoiceGrid(KeepFullRecordings.entries.map { it.label.replaceFirstChar(Char::uppercase) }, state.keep.ordinal, perRow = 2) {
                onPickKeep(KeepFullRecordings.entries[it])
            }
            waitingMessage(state.waitingForTimelapse)?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted) }
        }

        SectionCard {
            Text("Storage", style = StoicType.RowTitle, color = StoicColors.Ink)
            val usage = state.usage
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UsageRow("Full recordings", usage?.fullRecordingsBytes)
                UsageRow("Time-lapses", usage?.timelapsesBytes)
                UsageRow("Photos", usage?.photosBytes)
                StoicDivider()
                UsageRow("Stoic in total", usage?.totalBytes, strong = true)
                UsageRow("Free on your phone", usage?.freeBytes)
            }
            StoicButton(
                "Clean up now", onCleanUp, Modifier.fillMaxWidth(),
                color = StoicButtonColor.Soft,
                enabled = state.keep != KeepFullRecordings.FOREVER && !state.cleaning,
            )
            cleanupMessage(state.keep, state.cleaning, state.lastCleanup)?.let {
                Text(it, style = StoicType.Label, color = StoicColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }

        SectionCard {
            SwitchRow("Crash reports", CRASH_REPORTS_BODY, state.crashReports, onCrashReports)
            crashReportsNote(state.crashReportsAvailable)?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted) }
        }

        LinkCard("About Stoic", "Version, privacy and sound credits", onClick = onOpenAbout, icon = StoicIcons.StoicSymbol, iconSize = 19.dp)
    }
}

/**
 * A card heading with a switch: the whole row is the switch (one tap target, read as a switch by
 * TalkBack), like the Record preferences; the toggle only draws the state.
 */
@Composable
private fun SwitchRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.weight(1f)) { CardHeading(title, body) }
        StoicToggle(checked = checked, onCheckedChange = null)
    }
}

/** The signed-in account: a round initial, the name and (when there is a name) the email. */
@Composable
private fun AccountRow(account: Account) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(36.dp).clip(StoicShapes.Pill).background(StoicColors.Tint), contentAlignment = Alignment.Center) {
            Text(accountInitial(account), style = StoicType.RowTitle, color = StoicColors.Primary)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(account.shownName, style = StoicType.RowTitleSmall, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!account.name.isNullOrBlank() && !account.email.isNullOrBlank()) {
                Text(account.email, style = StoicType.BodySmall, color = StoicColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CardHeading(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = StoicType.RowTitle, color = StoicColors.Ink)
        Text(body, style = StoicType.BodySmall, color = StoicColors.Muted)
    }
}

/** Productivity's Week/Month chips, wrapped into rows of [perRow]; [selected] −1 = none. */
@Composable
private fun ChoiceGrid(labels: List<String>, selected: Int, perRow: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        labels.chunked(perRow).forEachIndexed { row, chunk ->
            val start = row * perRow
            SegmentedChips(chunk, selectedIndex = selected - start, onSelect = { onPick(start + it) })
        }
    }
}

/** "Time-lapses ........ 45 MB" (a dash while it is being measured). */
@Composable
private fun UsageRow(label: String, bytes: Long?, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (strong) StoicType.BodySmallStrong else StoicType.BodySmall, color = if (strong) StoicColors.Ink else StoicColors.Muted)
        Text(bytes?.let(::storageSize) ?: "–", style = StoicType.BodySmallStrong, color = StoicColors.Ink)
    }
}

@Preview(widthDp = 390, heightDp = 1200)
@Composable
private fun SettingsPreview() = StoicTheme {
    SettingsContent(
        SettingsUiState(
            keep = KeepFullRecordings.THREE_DAYS,
            usage = StorageUsage(1_240_000_000, 45_000_000, 800_000, 23_400_000_000),
            waitingForTimelapse = 2,
            lastCleanup = CleanupResult(3, 240_000_000),
        ),
        onBack = {}, onSignIn = {}, onSignOut = {}, onPickGoal = {}, onPickWeekly = {}, onPickKeep = {}, onCleanUp = {}, onCrashReports = {}, onOpenAbout = {},
    )
}
