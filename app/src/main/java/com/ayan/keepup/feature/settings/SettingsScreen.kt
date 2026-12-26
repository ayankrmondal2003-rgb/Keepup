package com.ayan.keepup.feature.settings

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.ChoiceGrid
import com.ayan.keepup.core.designsystem.component.stoic.FitText
import com.ayan.keepup.core.designsystem.component.stoic.GoalTube
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.component.stoic.SectionCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicAvatar
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicToggle
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.core.designsystem.theme.timePickerTheme
import com.ayan.keepup.core.util.formatGoal
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.Appearance
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NotificationAccess
import com.ayan.keepup.domain.model.QuietHours
import com.ayan.keepup.domain.model.StorageUsage
import com.ayan.keepup.domain.usecase.CleanupResult
import com.ayan.keepup.feature.ranks.leaveMessage
import com.ayan.keepup.feature.ranks.memberCountText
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
 * - Account: sign in / out, and (Part C step 18) Delete account.
 * - Privacy (Part C step 18, signed in): Private profile, "Show when I'm focusing" (step 15b, on by
 *   default), and the user's study groups, each with Leave.
 * - Notifications (Part C step 16, signed in): allow them, Cheers / Nudges / Group updates, quiet hours.
 * - Crash reports (B12): on by default; the privacy policy points here ("Profile → Settings → Crash reports").
 * - About Stoic (version, privacy, sound credits).
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenAbout: () -> Unit, onSignIn: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lightLook = StoicColors.current.isLight
    val activity = LocalActivity.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshNotifications() }
    val is24Hour = DateFormat.is24HourFormat(context)
    var askKudosNotifications by rememberSaveable { mutableStateOf(false) }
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
        onWeeklyWrap = viewModel::setWeeklyWrapAlert,
        onQuietHours = viewModel::setQuietHours,
        onPickTime = { minutes, onPicked ->
            // Android's own picker, in the look's Stoic colours (res/values/themes.xml).
            TimePickerDialog(
                context, timePickerTheme(lightLook), { _, hour, minute -> onPicked(hour * 60 + minute) },
                minutes / 60, minutes % 60, is24Hour,
            ).show()
        },
        is24Hour = is24Hour,
    )
    val privacy = PrivacyActions(
        onPrivateProfile = viewModel::setPrivateProfile,
        onShowFocusing = viewModel::setShowFocusing,
        onLeave = viewModel::leave,
        onApproveFollowers = viewModel::setApproveFollowers,
        onShareSessions = { on ->
            viewModel.setShareSessions(on)
            // S3: kudos come as notifications; offer them once sharing starts, if Android was never asked.
            if (on && state.notificationAccess == NotificationAccess.NOT_ASKED) askKudosNotifications = true
        },
        // Google's account sheet needs the activity (it confirms it's the signed-in person).
        onDeleteAccount = { activity?.let(viewModel::deleteAccount) },
    )
    SettingsContent(
        state, onBack, onSignIn, viewModel::signOut, viewModel::pickDailyGoal, viewModel::pickWeeklyTarget, viewModel::pickKeep,
        viewModel::cleanUpNow, viewModel::setCrashReports, onOpenAbout, viewModel::setAppearance, privacy, notifications,
    )
    if (askKudosNotifications) {
        // Its own window, which keeps the bar icons light over the dim in both looks.
        com.ayan.keepup.feature.alerts.SheetDialog(onDismiss = { askKudosNotifications = false }) {
            com.ayan.keepup.feature.alerts.NotificationsSheet(
                onAllow = {
                    askKudosNotifications = false
                    notifications.onAllow()
                },
                onNotNow = { askKudosNotifications = false },
                kudos = true,
            )
        }
    }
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

/** What the Privacy card and "Delete account" do (step 18). */
internal class PrivacyActions(
    val onPrivateProfile: (Boolean) -> Unit = {},
    val onShowFocusing: (Boolean) -> Unit = {},
    val onLeave: (Group) -> Unit = {},
    val onDeleteAccount: () -> Unit = {},
    val onApproveFollowers: (Boolean) -> Unit = {},
    val onShareSessions: (Boolean) -> Unit = {},
)

/** What the Notifications card's rows do (step 16). [onPickTime] opens Android's time picker. */
internal class NotificationActions(
    val onAllow: () -> Unit = {},
    val onChannel: (AlertChannel, Boolean) -> Unit = { _, _ -> },
    val onWeeklyWrap: (Boolean) -> Unit = {},
    val onQuietHours: (QuietHours) -> Unit = {},
    val onPickTime: (minutes: Int, onPicked: (Int) -> Unit) -> Unit = { _, _ -> },
    val is24Hour: Boolean = false,
)

@Composable
internal fun SettingsContent(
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
    onPickAppearance: (Appearance) -> Unit = {},
    privacy: PrivacyActions = PrivacyActions(),
    notifications: NotificationActions = NotificationActions(),
) {
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        val groupCount = (state.groups as? Live.Ready)?.value?.size
        StoicConfirmDialog(
            title = "Delete your account?",
            message = deleteAccountMessage(groupCount),
            confirmText = "Delete account",
            dismissText = "Keep it",
            onConfirm = {
                confirmDelete = false
                privacy.onDeleteAccount()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    StoicPushedPage("Settings", onBack) {
        // Part C step 13: the optional account. Signing in opens the sign-in screen; signing out
        // needs no confirmation (nothing on the phone changes).
        // Drawing 05c: the tinted card with the picture, the name over its sync line, and Sign out.
        SectionCard(tinted = true) {
            val account = state.account
            if (account != null) {
                AccountRow(account, syncStatusText(state.sync), onSignOut, enabled = !state.signingOut && !state.deleting)
                Text(accountCardBody(account), style = StoicType.BodySmall, color = StoicColors.Muted)
            } else {
                CardHeading("Account", accountCardBody(null))
                if (state.accountAvailable) {
                    StoicButton("Sign in", onSignIn, Modifier.fillMaxWidth(), color = StoicButtonColor.Dark, height = 48.dp)
                } else {
                    accountNote(available = false)?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted) }
                }
            }
            // Part C step 18: a quiet link under Sign out; the dialog says what goes and what stays.
            if (state.account != null) {
                TextAction("Delete account", enabled = !state.deleting && !state.signingOut) { confirmDelete = true }
            }
            deleteStatusText(state.deleting, state.deleted && state.account == null, state.deleteProblem, state.account?.email)?.let {
                Text(it, style = StoicType.Label, color = StoicColors.Muted)
            }
        }

        // Light Momentum (L1): three pills like the other choices; the change shows at once.
        SectionCard {
            CardHeading("Appearance", "Dark is Stoic's own look. Same as phone follows your phone's dark mode. Recording always stays dark.")
            ChoiceGrid(
                Appearance.entries.map { it.label }, state.appearance.ordinal, { onPickAppearance(Appearance.entries[it]) },
                columns = 3, modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (state.account != null) PrivacyCard(state, privacy)
        // Signed in: group news and the weekly wrap; signed out: the weekly wrap alone (step 19).
        NotificationsCard(state, notifications)

        SectionCard {
            CardHeading("Daily goal", "How much focus you aim for each day. Progress shows how close you are.")
            ChoiceGrid(
                DAILY_GOAL_CHOICES.map(::formatGoal), DAILY_GOAL_CHOICES.indexOf(state.dailyGoalMinutes), { onPickGoal(DAILY_GOAL_CHOICES[it]) },
                columns = 3, modifier = Modifier.padding(top = 4.dp),
            )
        }

        SectionCard {
            CardHeading("Weekly streak", "How many focus days a week keep your weekly streak going. Rest days in between don't break it.")
            ChoiceGrid(
                WEEKLY_TARGET_CHOICES.map(::weeklyTargetLabel), WEEKLY_TARGET_CHOICES.indexOf(state.weeklyStreakTarget), { onPickWeekly(WEEKLY_TARGET_CHOICES[it]) },
                columns = 3, modifier = Modifier.padding(top = 4.dp),
            )
        }

        SectionCard {
            CardHeading(
                "Full recordings",
                "How long a session's full video stays on your phone. After that only its time-lapse is kept. Your photos and focus time always stay.",
            )
            // Two by two: four chips in one row would cut "forever" short on small phones.
            ChoiceGrid(
                KeepFullRecordings.entries.map { it.label.replaceFirstChar(Char::uppercase) }, state.keep.ordinal, { onPickKeep(KeepFullRecordings.entries[it]) },
                columns = 2, modifier = Modifier.padding(top = 4.dp),
            )
            waitingMessage(state.waitingForTimelapse)?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted) }
        }

        // Drawing 05c: "3.4 GB used", a tube of Stoic's share of the space it could use, the parts, Clean up now.
        SectionCard(spacing = 0.dp) {
            val usage = state.usage
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Storage", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f).semantics { heading() })
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = StoicColors.Ink, fontWeight = FontWeight.SemiBold)) { append(usage?.totalBytes?.let(::storageSize) ?: "–") }
                        append(" used")
                    },
                    style = StoicType.BodySmall,
                    color = StoicColors.Muted,
                )
            }
            GoalTube(
                storageShare(usage),
                Modifier.padding(top = 13.dp, bottom = 3.dp).clearAndSetSemantics {},
                height = 14.dp,
                glow = false,
            )
            UsageRow("Full recordings", usage?.fullRecordingsBytes)
            UsageRow("Time-lapses", usage?.timelapsesBytes)
            UsageRow("Photos", usage?.photosBytes)
            UsageRow("Free on your phone", usage?.freeBytes)
            StoicButton(
                "Clean up now", onCleanUp, Modifier.fillMaxWidth().padding(top = 15.dp),
                color = StoicButtonColor.Dark,
                height = 48.dp,
                contentColor = StoicColors.Accent,
                enabled = state.keep != KeepFullRecordings.FOREVER && !state.cleaning,
            )
            cleanupMessage(state.keep, state.cleaning, state.lastCleanup)?.let {
                Text(it, style = StoicType.Label, color = StoicColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            }
        }

        SectionCard {
            SwitchRow("Crash reports", CRASH_REPORTS_BODY, state.crashReports, onChange = onCrashReports)
            crashReportsNote(state.crashReportsAvailable)?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted) }
        }

        LinkCard("About Stoic", "Version, privacy and credits", onClick = onOpenAbout, icon = StoicIcons.StoicSymbol, iconSize = 19.dp)
    }
}

/**
 * Notifications (Part C step 16): a way to allow them while Android doesn't, a switch for each kind
 * (the group ones signed in only; the weekly wrap's for everyone, step 19), and quiet hours with
 * their two times (Android's time picker).
 */
@Composable
private fun NotificationsCard(state: SettingsUiState, actions: NotificationActions) {
    val signedIn = state.account != null
    SectionCard {
        CardHeading("Notifications", if (signedIn) NOTIFICATIONS_BODY else NOTIFICATIONS_BODY_SIGNED_OUT)
        notificationsOffText(state.notificationAccess)?.let { off ->
            Text(off, style = StoicType.Label, color = StoicColors.Muted)
            StoicButton(notificationsButtonText(state.notificationAccess), actions.onAllow, Modifier.fillMaxWidth(), color = StoicButtonColor.Dark)
        }
        if (signedIn) {
            AlertChannel.entries.forEach { channel ->
                SwitchRow(alertChannelTitle(channel), alertChannelBody(channel), channel in state.alertChannels) { actions.onChannel(channel, it) }
            }
        }
        SwitchRow(WEEKLY_WRAP_TITLE, WEEKLY_WRAP_BODY, state.weeklyWrapAlert, onChange = actions.onWeeklyWrap)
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

/**
 * Privacy (Part C step 18): what the study groups see, and the groups to leave. Turning the private
 * profile on also turns "focusing now" off (it shows as off and can't be turned on meanwhile).
 */
@Composable
private fun PrivacyCard(state: SettingsUiState, actions: PrivacyActions) {
    var leaving by remember { mutableStateOf<Group?>(null) }
    // S2: opening the sessions to anyone asks first (sharing on without approval, or approval off while sharing).
    var openWarning by remember { mutableStateOf<OpenWarning?>(null) }
    openWarning?.let { warning ->
        ShareOpenDialog(
            warning,
            onConfirm = {
                openWarning = null
                when (warning) {
                    OpenWarning.SHARING_ON -> actions.onShareSessions(true)
                    OpenWarning.APPROVAL_OFF -> actions.onApproveFollowers(false)
                }
            },
            onDismiss = { openWarning = null },
        )
    }
    leaving?.let { group ->
        StoicConfirmDialog(
            title = "Leave ${group.name}?",
            message = leaveMessage(group),
            confirmText = "Leave",
            dismissText = "Stay",
            onConfirm = {
                leaving = null
                actions.onLeave(group)
            },
            onDismiss = { leaving = null },
        )
    }
    SectionCard {
        CardHeading("Privacy", if (state.approveFollowers != null) "What your study groups and followers see, and the groups you're in." else "What your study groups see, and the groups you're in.")
        SwitchRow("Private profile", PRIVATE_PROFILE_BODY, state.privateProfile, onChange = actions.onPrivateProfile)
        SwitchRow(
            "Show when I'm focusing", showFocusingBody(state.privateProfile),
            checked = state.showFocusing && !state.privateProfile, onChange = actions.onShowFocusing, enabled = !state.privateProfile,
        )
        state.approveFollowers?.let { approve ->
            SwitchRow(
                "Approve followers",
                if (approve) {
                    "Each new follower waits for you to accept them. Followers see your name, this week's focus time, your streak and your total hours."
                } else {
                    "Anyone with your follow link or your study group card can follow you at once."
                },
                checked = approve,
                onChange = { on ->
                    if (!on && state.shareSessions == true) openWarning = OpenWarning.APPROVAL_OFF else actions.onApproveFollowers(on)
                },
            )
        }
        state.shareSessions?.let { share ->
            SwitchRow(
                SHARE_SESSIONS_TITLE,
                SHARE_SESSIONS_BODY,
                checked = share,
                onChange = { on ->
                    if (on && state.approveFollowers == false) openWarning = OpenWarning.SHARING_ON else actions.onShareSessions(on)
                },
            )
            if (share && state.approveFollowers == false) WarningNote(SHARE_OPEN_WARNING)
        }
        StoicDivider()
        Text("Your study groups", style = StoicType.RowTitleStrong, color = StoicColors.Ink)
        privacyGroupsNote(state.groups)?.let { Text(it, style = StoicType.BodySmall, color = StoicColors.Muted) }
        (state.groups as? Live.Ready)?.value?.forEach { group ->
            GroupRow(group, enabled = !state.leaving && !state.deleting) { leaving = group }
        }
        state.groupMessage?.let { Text(it, style = StoicType.Label, color = StoicColors.Muted) }
    }
}

internal enum class OpenWarning { SHARING_ON, APPROVAL_OFF }

/** "Anyone can see your sessions" (S2), before sharing is opened to anyone with the link. */
@Composable
internal fun ShareOpenDialog(warning: OpenWarning, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    StoicConfirmDialog(
        title = SHARE_OPEN_TITLE,
        message = if (warning == OpenWarning.SHARING_ON) SHARE_OPEN_ON_MESSAGE else SHARE_OPEN_OFF_MESSAGE,
        confirmText = if (warning == OpenWarning.SHARING_ON) "Share anyway" else "Turn off approval",
        dismissText = "Cancel",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** A warning under a switch: a sage-edged note in Ink (S2's "anyone can follow you"). */
@Composable
private fun WarningNote(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.SmallTile)
            .background(StoicColors.Tint)
            .border(1.dp, StoicColors.BorderSelected, StoicShapes.SmallTile)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(StoicColors.Accent))
        Text(text, style = StoicType.BodySmallMedium, color = StoicColors.Ink, modifier = Modifier.weight(1f))
    }
}

/** "Night Owls / 6 members ........ Leave". */
@Composable
private fun GroupRow(group: Group, enabled: Boolean, onLeave: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = StoicSpacing.MinTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(group.name, style = StoicType.RowTitleSmall, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(memberCountText(group.memberCount), style = StoicType.BodySmall, color = StoicColors.Muted)
        }
        TextAction("Leave", enabled = enabled, color = StoicColors.Accent, onClick = onLeave)
    }
}

/**
 * A text-only action ("Delete account", "Leave") with a touch area of at least 48 × 48 dp. No side
 * padding, so the text lines up with the card's other text.
 */
@Composable
private fun TextAction(label: String, enabled: Boolean, color: androidx.compose.ui.graphics.Color = StoicColors.Muted, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = StoicSpacing.MinTouchTarget)
            .widthIn(min = StoicSpacing.MinTouchTarget)
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(label, style = StoicType.LinkSmall, color = color)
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
        Text(time, style = StoicType.BodySmallStrong, color = StoicColors.Accent)
    }
}

/**
 * A card heading with a switch: the whole row is the switch (one tap target, read as a switch by
 * TalkBack), like the Record preferences; the toggle only draws the state.
 */
@Composable
private fun SwitchRow(title: String, body: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.weight(1f)) { CardHeading(title, body) }
        StoicToggle(checked = checked, onCheckedChange = null)
    }
}

/**
 * The signed-in account (drawing 05c): the picture (48), the name (18/23) over the sync line
 * ("5 sessions synced · up to date") and the email, and a dark "Sign out" (44 tall).
 */
@Composable
private fun AccountRow(account: Account, syncLine: String?, onSignOut: () -> Unit, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StoicAvatar(accountInitial(account), size = 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(account.shownName, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!account.name.isNullOrBlank() && !account.email.isNullOrBlank()) {
                    FitText(account.email, style = StoicType.Label, color = StoicColors.Soft)
                }
            }
            StoicButton("Sign out", onSignOut, color = StoicButtonColor.Dark, height = 44.dp, hug = true, sidePadding = 17.dp, enabled = enabled)
        }
        // Not drawn: how the sync is going, under the row across the card (it can be long).
        syncLine?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).background(StoicColors.Accent, CircleShape))
                Text(it, style = StoicType.LabelMedium, color = StoicColors.Soft)
            }
        }
    }
}

/** A card's title (18/23 600) over what it is for (14/19, muted), as in drawing 05c. */
@Composable
private fun CardHeading(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.semantics { heading() })
        Text(body, style = StoicType.BodySmall, color = StoicColors.Muted)
    }
}

/** "Time-lapses ........ 45 MB" (14/19, soft; a dash while it is being measured), 9 dp below the one before. */
@Composable
private fun UsageRow(label: String, bytes: Long?) {
    Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = StoicType.BodySmall, color = StoicColors.Soft)
        Text(bytes?.let(::storageSize) ?: "–", style = StoicType.BodySmall, color = StoicColors.Soft)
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
