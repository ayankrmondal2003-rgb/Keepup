package com.ayan.keepup.feature.settings

import com.ayan.keepup.domain.model.Appearance
import android.app.Activity
import com.ayan.keepup.core.util.GoogleAccountPicker
import com.ayan.keepup.core.util.GooglePick
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.DeleteProblem
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.SignInProblem
import com.ayan.keepup.domain.usecase.DeleteAccount
import com.ayan.keepup.domain.usecase.StudyGroups
import com.ayan.keepup.feature.ranks.groupProblemText
import com.ayan.keepup.domain.model.NotificationAccess
import com.ayan.keepup.domain.model.QuietHours
import com.ayan.keepup.domain.repository.AlertNotifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.CrashReporter
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.model.StorageUsage
import com.ayan.keepup.domain.model.SyncPhase
import com.ayan.keepup.domain.model.SyncStatus
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.RecordingFiles
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.CleanUpRecordings
import com.ayan.keepup.domain.usecase.CleanupResult
import com.ayan.keepup.domain.usecase.SyncSessions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val keep: KeepFullRecordings = KeepFullRecordings.DEFAULT,
    /** Null until it has been measured (a moment after opening). */
    val usage: StorageUsage? = null,
    /** Old sessions that keep their full video because their time-lapse isn't made yet. */
    val waitingForTimelapse: Int = 0,
    val cleaning: Boolean = false,
    /** The daily goal for "Today · 2h 00m" on Progress. */
    val dailyGoalMinutes: Int = UserSettings.DEFAULT_DAILY_GOAL_MINUTES,
    /** Focus days a week for the weekly streak on Profile (T7). */
    val weeklyStreakTarget: Int = UserSettings.DEFAULT_WEEKLY_STREAK_TARGET,
    val appearance: Appearance = Appearance.DEFAULT,
    /** The last cleanup started from this screen, if any. */
    val lastCleanup: CleanupResult? = null,
    /** Settings → Crash reports (B12), on by default. */
    val crashReports: Boolean = true,
    /** False when this build never sends them (debug builds, or no Firebase project). */
    val crashReportsAvailable: Boolean = true,
    /** The signed-in account (Part C step 13), or null. */
    val account: Account? = null,
    /** False when this build can't sign in at all (no Firebase project). */
    val accountAvailable: Boolean = true,
    val signingOut: Boolean = false,
    /** Session sync for the signed-in account (Part C step 14). */
    val sync: SyncStatus = SyncStatus(SyncPhase.SIGNED_OUT),
    /** Study groups see "focusing now" while this phone records (Part C step 15b). */
    val showFocusing: Boolean = true,
    /** Settings → Notifications (Part C step 16). */
    val alertChannels: Set<AlertChannel> = AlertChannel.entries.toSet(),
    val quietHours: QuietHours = QuietHours(),
    val notificationAccess: NotificationAccess = NotificationAccess.ALLOWED,
    /** Settings → Notifications → Weekly wrap (Part C step 19), for everyone, signed in or not. */
    val weeklyWrapAlert: Boolean = true,
    /** Settings → Privacy (Part C step 18): only the name and week go to the groups. */
    val privateProfile: Boolean = false,
    /** Tier 2 S1: each new follower waits for approval (the default); null hides the row (until it is wired). */
    val approveFollowers: Boolean? = null,
    /** Tier 2 S2: share my sessions with followers (off until the user turns it on); null hides the row (until it is wired). */
    val shareSessions: Boolean? = null,
    /** The user's study groups, to leave from Privacy; null while signed out. */
    val groups: Live<List<Group>>? = null,
    /** "You left Night Owls." or why leaving didn't work. */
    val groupMessage: String? = null,
    val leaving: Boolean = false,
    /** Delete account (step 18): running now, done, or why it stopped. */
    val deleting: Boolean = false,
    val deleted: Boolean = false,
    val deleteProblem: DeleteProblem? = null,
)

/** Settings (opened from Profile): daily goal, how long full recordings stay, and storage. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val files: RecordingFiles,
    private val cleanUp: CleanUpRecordings,
    crashReporter: CrashReporter,
    private val accounts: AccountRepository,
    sync: SyncSessions,
    private val notifier: AlertNotifier,
    private val studyGroups: StudyGroups,
    private val accountDeletion: DeleteAccount,
    private val picker: GoogleAccountPicker,
    private val following: com.ayan.keepup.domain.usecase.Following,
    private val time: com.ayan.keepup.core.util.TimeSource,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    private val local = MutableStateFlow(
        SettingsUiState(
            crashReportsAvailable = crashReporter.available,
            account = accounts.account.value,
            accountAvailable = accounts.available,
        ),
    )

    val state: StateFlow<SettingsUiState> = combine(
        settings.settings,
        accounts.account,
        sync.status,
        local,
        notifier.permitted,
    ) { s, account, syncStatus, l, permission ->
        l.copy(
            alertChannels = s.alertChannels,
            quietHours = s.quietHours,
            weeklyWrapAlert = s.weeklyWrapAlert,
            notificationAccess = NotificationAccess.of(permission.needsPermission, permission.granted, permission.enabled, s.notificationsAsked),
            sync = syncStatus,
            keep = s.keepFullRecordings,
            dailyGoalMinutes = s.dailyGoalMinutes,
            weeklyStreakTarget = s.weeklyStreakTarget,
            appearance = s.appearance,
            crashReports = s.crashReports,
            showFocusing = s.showFocusing,
            privateProfile = s.privateProfile,
            // Tier 2 S1: only signed in, in a build that can follow.
            approveFollowers = s.approveFollowers.takeIf { account != null && following.available },
            shareSessions = s.shareSessions.takeIf { account != null && following.available },
            account = account,
        )
    }.combine(studyGroups.mine) { state, groups -> state.copy(groups = groups) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), local.value)

    /** Signs out of Stoic. Sessions, videos and settings stay on the phone. */
    fun signOut() {
        if (local.value.signingOut) return
        local.value = local.value.copy(signingOut = true)
        viewModelScope.launch {
            accounts.signOut()
            local.value = local.value.copy(signingOut = false)
        }
    }

    init {
        viewModelScope.launch { measure() }
    }

    /** A new choice applies straight away: older full videos are removed now. */
    fun pickKeep(keep: KeepFullRecordings) {
        viewModelScope.launch {
            settings.setKeepFullRecordings(keep)
            runCleanup()
        }
    }

    fun pickDailyGoal(minutes: Int) {
        viewModelScope.launch { settings.setDailyGoalMinutes(minutes) }
    }

    fun pickWeeklyTarget(days: Int) {
        viewModelScope.launch { settings.setWeeklyStreakTarget(days) }
    }

    /** The whole app follows at once (MainActivity reads the setting). */
    fun setAppearance(appearance: Appearance) {
        viewModelScope.launch { settings.setAppearance(appearance) }
    }

    /** GroupStatsPublisher follows it: off clears "focusing now" in every group at once. */
    fun setShowFocusing(enabled: Boolean) {
        viewModelScope.launch { settings.setShowFocusing(enabled) }
    }

    /** GroupStatsPublisher follows it too: on takes today and "focusing now" off every group's line (step 18). */
    fun setPrivateProfile(enabled: Boolean) {
        viewModelScope.launch { settings.setPrivateProfile(enabled) }
    }

    /** FollowPublisher writes it into the user's card: off, new followers follow at once (S1). */
    /** S2: turning it on shares sessions that end from now on (the studio can add or keep back any). */
    fun setShareSessions(enabled: Boolean) {
        viewModelScope.launch { settings.setShareSessions(enabled, time.currentTimeMillis()) }
    }

    fun setApproveFollowers(enabled: Boolean) {
        viewModelScope.launch { settings.setApproveFollowers(enabled) }
    }

    /** Leaves [group] as Ranks does (its notifications go too). */
    fun leave(group: Group) {
        if (local.value.leaving) return
        local.value = local.value.copy(leaving = true, groupMessage = null)
        viewModelScope.launch {
            val message = when (val result = studyGroups.leave(group.id)) {
                is GroupResult.Ok -> {
                    notifier.cancelGroup(group.id)
                    "You left ${group.name}."
                }
                is GroupResult.Problem -> groupProblemText(result.problem)
            }
            local.value = local.value.copy(leaving = false, groupMessage = message)
        }
    }

    /** True from the account sheet until the deletion has finished (no second start meanwhile). */
    private var deleteRunning = false

    /**
     * Delete account (step 18), after the person said yes: Google's account sheet over [activity]
     * confirms it's them, then [DeleteAccount] does the rest. Closing the sheet changes nothing.
     */
    fun deleteAccount(activity: Activity) {
        if (deleteRunning) return
        deleteRunning = true
        local.value = local.value.copy(deleteProblem = null, deleted = false)
        viewModelScope.launch {
            val problem = when (val pick = picker.pick(activity)) {
                GooglePick.Cancelled -> null.also { deleteRunning = false }
                is GooglePick.Problem -> if (pick.problem == SignInProblem.OFFLINE) DeleteProblem.OFFLINE else DeleteProblem.FAILED
                is GooglePick.Token -> {
                    local.value = local.value.copy(deleting = true)
                    accountDeletion(pick.idToken).also { problem -> local.value = local.value.copy(deleted = problem == null) }
                }
            }
            local.value = local.value.copy(deleting = false, deleteProblem = problem)
            deleteRunning = false
        }
    }

    /** One kind of notification on or off (step 16); all off stops the background check. */
    fun setAlertChannel(channel: AlertChannel, enabled: Boolean) {
        viewModelScope.launch { settings.setAlertChannel(channel, enabled) }
    }

    fun setQuietHours(quiet: QuietHours) {
        viewModelScope.launch { settings.setQuietHours(quiet) }
    }

    /** The weekly wrap's notification on or off (step 19). */
    fun setWeeklyWrapAlert(enabled: Boolean) {
        viewModelScope.launch { settings.setWeeklyWrapAlert(enabled) }
    }

    /** Android's notification dialog is about to show (it may not, after a second "no"). */
    fun notificationsAsked() {
        viewModelScope.launch {
            settings.setNotificationsAsked()
            settings.setNotificationsPromptDone()
        }
    }

    /** Back from Android's dialog or settings: read the permission again. */
    fun refreshNotifications() = notifier.refresh()

    /** KeepupApplication passes the new value on to Crashlytics. */
    fun setCrashReports(enabled: Boolean) {
        viewModelScope.launch { settings.setCrashReports(enabled) }
    }

    fun cleanUpNow() {
        viewModelScope.launch { runCleanup() }
    }

    private suspend fun runCleanup() {
        if (local.value.cleaning) return
        local.value = local.value.copy(cleaning = true)
        val result = withContext(io) { cleanUp() }
        local.value = local.value.copy(cleaning = false, lastCleanup = result)
        measure()
    }

    private suspend fun measure() {
        val (usage, waiting) = withContext(io) { files.storageUsage() to cleanUp.waitingForTimelapse() }
        local.value = local.value.copy(usage = usage, waitingForTimelapse = waiting)
    }
}
