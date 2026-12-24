package com.ayan.keepup.feature.settings

import com.ayan.keepup.domain.model.AlertChannel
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
            notificationAccess = NotificationAccess.of(permission.needsPermission, permission.granted, permission.enabled, s.notificationsAsked),
            sync = syncStatus,
            keep = s.keepFullRecordings,
            dailyGoalMinutes = s.dailyGoalMinutes,
            weeklyStreakTarget = s.weeklyStreakTarget,
            crashReports = s.crashReports,
            showFocusing = s.showFocusing,
            account = account,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), local.value)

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

    /** GroupStatsPublisher follows it: off clears "focusing now" in every group at once. */
    fun setShowFocusing(enabled: Boolean) {
        viewModelScope.launch { settings.setShowFocusing(enabled) }
    }

    /** One kind of notification on or off (step 16); all off stops the background check. */
    fun setAlertChannel(channel: AlertChannel, enabled: Boolean) {
        viewModelScope.launch { settings.setAlertChannel(channel, enabled) }
    }

    fun setQuietHours(quiet: QuietHours) {
        viewModelScope.launch { settings.setQuietHours(quiet) }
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
