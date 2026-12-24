package com.ayan.keepup.feature.settings

import com.ayan.keepup.R
import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalContext
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.NotificationAccess
import com.ayan.keepup.domain.model.QuietHours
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
 * - Notifications (Part C step 16, signed in): allow them, Cheers / Nudges / Group updates, quiet hours.
 * - Crash reports (B12): on by default; the privacy policy points here ("Profile → Settings → Crash reports").
 * - About Stoic (version, privacy, sound credits).
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenAbout: () -> Unit, onSignIn: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshNotifications() }
    val is24Hour = DateFormat.is24HourFormat(context)
    val notifications = NotificationActions(
        onAllow = {
            val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && when (state.notificationAccess) {
                NotificationAccess.NOT_ASKED -> true
                // Android shows its dialog once more after a first "no"; after that only its settings can.
                NotificationAccess.DENIED -> activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
                else -> false
            }
            if (canAsk) {
                viewModel.notificationsAsked()
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openNotificationSettings(context)
            }
        },
        onChannel = viewModel::setAlertChannel,
        onQuietHours = viewModel::setQuietHours,
        onPickTime = { minutes, onPicked ->
            // Android's own picker, in the Stoic colours (res/values/themes.xml).
            TimePickerDialog(
                context, R.style.Theme_Stoic_TimePicker, { _, hour, minute -> onPicked(hour * 60 + minute) },
                minutes / 60, minutes % 60, is24Hour,
            ).show()
        },
        is24Hour = is24Hour,
    )
    SettingsContent(
        state, onBack, onSignIn, viewModel::signOut, viewModel::pickDailyGoal, viewModel::pickWeeklyTarget, viewModel::pickKeep,
        viewModel::cleanUpNow, viewModel::setCrashReports, onOpenAbout, viewModel::setShowFocusing, notifications,
    )
}

/** Stoic's page in Android's notification settings (MainActivity reads the permission again on return). */
private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    }
}

/** What the Notifications card's rows do (step 16). [onPickTime] opens Android's time picker. */
internal class NotificationActions(
    val onAllow: () -> Unit = {},
    val onChannel: (AlertChannel, Boolean) -> Unit = { _, _ -> },
    val onQuietHours: (QuietHours) -> Unit = {},
    val onPickTime: (minutes: Int, onPicked: (Int) -> Unit) -> Unit = { _, _ -> },
    val is24Hour: Boolean = false,
)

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
    notifications: NotificationActions = NotificationActions(),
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
            NotificationsCard(state, notifications)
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
 * Notifications (Part C step 16): a way to allow them while Android doesn't, a switch for each kind,
 * and quiet hours with their two times (Android's time picker).
 */
@Composable
private fun NotificationsCard(state: SettingsUiState, actions: NotificationActions) {
    SectionCard {
        CardHeading("Notifications", NOTIFICATIONS_BODY)
        notificationsOffText(state.notificationAccess)?.let { off ->
            Text(off, style = StoicType.Label, color = StoicColors.Muted)
            StoicButton(notificationsButtonText(state.notificationAccess), actions.onAllow, Modifier.fillMaxWidth(), color = StoicButtonColor.Soft)
        }
        AlertChannel.entries.forEach { channel ->
            SwitchRow(alertChannelTitle(channel), alertChannelBody(channel), channel in state.alertChannels) { actions.onChannel(channel, it) }
        }
        StoicDivider()
        val quiet = state.quietHours
        SwitchRow("Quiet hours", quietHoursBody(quiet, actions.is24Hour), quiet.on) { actions.onQuietHours(quiet.copy(on = it)) }
        if (quiet.on) {
            // Its own column: the two 48-dp rows sit together, without the card's gap between them.
            Column {
                TimeRow("From", clockText(quiet.fromMinutes, actions.is24Hour)) {
                    actions.onPickTime(quiet.fromMinutes) { actions.onQuietHours(quiet.copy(fromMinutes = it)) }
                }
                TimeRow("Until", clockText(quiet.untilMinutes, actions.is24Hour)) {
                    actions.onPickTime(quiet.untilMinutes) { actions.onQuietHours(quiet.copy(untilMinutes = it)) }
                }
            }
        }
    }
}

/** "From ........ 10:00 pm": the whole row opens the time picker. */
@Composable
private fun TimeRow(label: String, time: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = StoicSpacing.MinTouchTarget)
            .clickable(role = Role.Button, onClickLabel = "Change", onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = StoicType.BodySmall, color = StoicColors.Muted)
        Text(time, style = StoicType.BodySmallStrong, color = StoicColors.Primary)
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
