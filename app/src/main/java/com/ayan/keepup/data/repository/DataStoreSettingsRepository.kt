package com.ayan.keepup.data.repository

import com.ayan.keepup.domain.model.Appearance
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.QuietHours
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.VideoQuality
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** [SettingsRepository] backed by Preferences DataStore (a small key-value file). */
class DataStoreSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    private object Keys {
        val DailyGoalMinutes = intPreferencesKey("daily_goal_minutes")
        val DimScreen = booleanPreferencesKey("dim_screen_while_recording")
        val FrontCamera = booleanPreferencesKey("use_front_camera")
        val LastSubject = stringPreferencesKey("last_subject")
        val KeepFullRecordings = stringPreferencesKey("keep_full_recordings")
        val TimerMode = stringPreferencesKey("timer_mode")
        val CountdownMinutes = intPreferencesKey("timer_countdown_minutes")
        val FocusMinutes = intPreferencesKey("timer_focus_minutes")
        val RestMinutes = intPreferencesKey("timer_rest_minutes")
        val Rounds = intPreferencesKey("timer_rounds")
        val AmbientSound = stringPreferencesKey("ambient_sound")
        val VideoQuality = stringPreferencesKey("video_quality")
        val DisplayName = stringPreferencesKey("display_name")
        val OnboardingDone = booleanPreferencesKey("onboarding_done")
        val StickerLayout = stringPreferencesKey("sticker_layout")
        val StickerInk = stringPreferencesKey("sticker_ink")
        val Appearance = stringPreferencesKey("appearance")
        val WeeklyStreakTarget = intPreferencesKey("weekly_streak_target")
        val DoNotDisturb = booleanPreferencesKey("do_not_disturb")
        val LockMode = booleanPreferencesKey("lock_mode")
        val CrashReports = booleanPreferencesKey("crash_reports")
        val ShowFocusing = booleanPreferencesKey("show_focusing")
        val PrivateProfile = booleanPreferencesKey("private_profile")
        val ApproveFollowers = booleanPreferencesKey("approve_followers")
        val ShareSessionsSince = longPreferencesKey("share_sessions_since")
        val RanksChip = stringPreferencesKey("ranks_chip")
        val NotesSeenAt = longPreferencesKey("notes_seen_at")

        // Notifications (Part C step 16). The channels turned *off* are stored, so a new kind starts on.
        val AlertChannelsOff = stringSetPreferencesKey("alert_channels_off")
        val QuietOn = booleanPreferencesKey("quiet_hours_on")
        val QuietFrom = intPreferencesKey("quiet_hours_from")
        val QuietUntil = intPreferencesKey("quiet_hours_until")
        val NotificationsPromptDone = booleanPreferencesKey("notifications_prompt_done")
        val NotificationsAsked = booleanPreferencesKey("notifications_asked")

        // The weekly wrap (Part C step 19).
        val WeeklyWrapAlert = booleanPreferencesKey("weekly_wrap_alert")
        val WrapNotifiedWeek = intPreferencesKey("wrap_notified_week")
        val WrapSeenWeek = intPreferencesKey("wrap_seen_week")
    }

    override val settings: Flow<UserSettings> = dataStore.data.map { prefs ->
        UserSettings(
            dailyGoalMinutes = prefs[Keys.DailyGoalMinutes] ?: UserSettings.DEFAULT_DAILY_GOAL_MINUTES,
            dimScreenWhileRecording = prefs[Keys.DimScreen] ?: true,
            useFrontCamera = prefs[Keys.FrontCamera] ?: false,
            lastSubject = prefs[Keys.LastSubject],
            keepFullRecordings = prefs[Keys.KeepFullRecordings]
                ?.let { name -> KeepFullRecordings.entries.firstOrNull { it.name == name } }
                ?: KeepFullRecordings.DEFAULT,
            timer = TimerSettings(
                mode = prefs[Keys.TimerMode]?.let { name -> TimerMode.entries.firstOrNull { it.name == name } } ?: TimerMode.Stopwatch,
                countdownMinutes = prefs[Keys.CountdownMinutes] ?: TimerSettings.DEFAULT_COUNTDOWN_MINUTES,
                focusMinutes = prefs[Keys.FocusMinutes] ?: TimerSettings.DEFAULT_FOCUS_MINUTES,
                restMinutes = prefs[Keys.RestMinutes] ?: TimerSettings.DEFAULT_REST_MINUTES,
                rounds = prefs[Keys.Rounds] ?: TimerSettings.DEFAULT_ROUNDS,
            ),
            ambientSound = prefs[Keys.AmbientSound]
                ?.let { name -> AmbientSound.entries.firstOrNull { it.name == name } }
                ?: AmbientSound.Silence,
            videoQuality = prefs[Keys.VideoQuality]
                ?.let { name -> VideoQuality.entries.firstOrNull { it.name == name } }
                ?: VideoQuality.HD,
            displayName = prefs[Keys.DisplayName],
            onboardingDone = prefs[Keys.OnboardingDone] ?: false,
            stickerLayout = prefs[Keys.StickerLayout]?.let { n -> com.ayan.keepup.domain.model.StickerLayout.entries.firstOrNull { it.name == n } }
                ?: com.ayan.keepup.domain.model.StickerLayout.DEFAULT,
            stickerInk = prefs[Keys.StickerInk]?.let { n -> com.ayan.keepup.domain.model.StickerInk.entries.firstOrNull { it.name == n } }
                ?: com.ayan.keepup.domain.model.StickerInk.Light,
            weeklyStreakTarget = (prefs[Keys.WeeklyStreakTarget] ?: UserSettings.DEFAULT_WEEKLY_STREAK_TARGET).coerceIn(1, 7),
            appearance = prefs[Keys.Appearance]?.let { n -> Appearance.entries.firstOrNull { it.name == n } } ?: Appearance.DEFAULT,
            doNotDisturb = prefs[Keys.DoNotDisturb] ?: false,
            lockMode = prefs[Keys.LockMode] ?: false,
            crashReports = prefs[Keys.CrashReports] ?: true,
            showFocusing = prefs[Keys.ShowFocusing] ?: true,
            privateProfile = prefs[Keys.PrivateProfile] ?: false,
            approveFollowers = prefs[Keys.ApproveFollowers] ?: true,
            shareSessionsSince = (prefs[Keys.ShareSessionsSince] ?: 0L).coerceAtLeast(0L),
            ranksChip = prefs[Keys.RanksChip],
            notesSeenAt = prefs[Keys.NotesSeenAt] ?: 0L,
            alertChannels = prefs[Keys.AlertChannelsOff].orEmpty()
                .let { off -> AlertChannel.entries.filterNot { it.name in off }.toSet() },
            quietHours = QuietHours(
                on = prefs[Keys.QuietOn] ?: true,
                fromMinutes = (prefs[Keys.QuietFrom] ?: QuietHours.DEFAULT_FROM).coerceIn(0, MINUTES_A_DAY - 1),
                untilMinutes = (prefs[Keys.QuietUntil] ?: QuietHours.DEFAULT_UNTIL).coerceIn(0, MINUTES_A_DAY - 1),
            ),
            notificationsPromptDone = prefs[Keys.NotificationsPromptDone] ?: false,
            notificationsAsked = prefs[Keys.NotificationsAsked] ?: false,
            weeklyWrapAlert = prefs[Keys.WeeklyWrapAlert] ?: true,
            wrapNotifiedWeek = prefs[Keys.WrapNotifiedWeek] ?: 0,
            wrapSeenWeek = prefs[Keys.WrapSeenWeek] ?: 0,
        )
    }

    override suspend fun setAlertChannel(channel: AlertChannel, enabled: Boolean) {
        dataStore.edit {
            val off = it[Keys.AlertChannelsOff].orEmpty()
            it[Keys.AlertChannelsOff] = if (enabled) off - channel.name else off + channel.name
        }
    }

    override suspend fun setQuietHours(quiet: QuietHours) {
        dataStore.edit {
            it[Keys.QuietOn] = quiet.on
            it[Keys.QuietFrom] = quiet.fromMinutes.coerceIn(0, MINUTES_A_DAY - 1)
            it[Keys.QuietUntil] = quiet.untilMinutes.coerceIn(0, MINUTES_A_DAY - 1)
        }
    }

    override suspend fun setNotificationsPromptDone() {
        dataStore.edit { it[Keys.NotificationsPromptDone] = true }
    }

    override suspend fun setNotificationsAsked() {
        dataStore.edit { it[Keys.NotificationsAsked] = true }
    }

    override suspend fun setWeeklyWrapAlert(enabled: Boolean) {
        dataStore.edit { it[Keys.WeeklyWrapAlert] = enabled }
    }

    override suspend fun setWrapNotifiedWeek(monday: Int) {
        dataStore.edit { it[Keys.WrapNotifiedWeek] = monday }
    }

    override suspend fun setWrapSeenWeek(monday: Int) {
        dataStore.edit { it[Keys.WrapSeenWeek] = monday }
    }

    override suspend fun setDisplayName(name: String) {
        val trimmed = name.trim().take(UserSettings.MAX_DISPLAY_NAME_LENGTH)
        dataStore.edit { if (trimmed.isEmpty()) it.remove(Keys.DisplayName) else it[Keys.DisplayName] = trimmed }
    }

    override suspend fun setSticker(layout: com.ayan.keepup.domain.model.StickerLayout, ink: com.ayan.keepup.domain.model.StickerInk) {
        dataStore.edit {
            it[Keys.StickerLayout] = layout.name
            it[Keys.StickerInk] = ink.name
        }
    }

    override suspend fun setWeeklyStreakTarget(days: Int) {
        dataStore.edit { it[Keys.WeeklyStreakTarget] = days.coerceIn(1, 7) }
    }

    override suspend fun setAppearance(appearance: Appearance) {
        dataStore.edit { it[Keys.Appearance] = appearance.name }
    }

    override suspend fun setDoNotDisturb(enabled: Boolean) {
        dataStore.edit { it[Keys.DoNotDisturb] = enabled }
    }

    override suspend fun setLockMode(enabled: Boolean) {
        dataStore.edit { it[Keys.LockMode] = enabled }
    }

    override suspend fun setShowFocusing(enabled: Boolean) {
        dataStore.edit { it[Keys.ShowFocusing] = enabled }
    }

    override suspend fun setPrivateProfile(enabled: Boolean) {
        dataStore.edit { it[Keys.PrivateProfile] = enabled }
    }

    override suspend fun setApproveFollowers(enabled: Boolean) {
        dataStore.edit { it[Keys.ApproveFollowers] = enabled }
    }

    override suspend fun setShareSessions(enabled: Boolean, nowMillis: Long) {
        dataStore.edit { prefs ->
            when {
                !enabled -> prefs.remove(Keys.ShareSessionsSince)
                // Already on: keep the moment it was first turned on.
                (prefs[Keys.ShareSessionsSince] ?: 0L) <= 0L -> prefs[Keys.ShareSessionsSince] = nowMillis.coerceAtLeast(1L)
            }
        }
    }

    override suspend fun setRanksChip(name: String) {
        dataStore.edit { it[Keys.RanksChip] = name }
    }

    override suspend fun setNotesSeenAt(millis: Long) {
        dataStore.edit { it[Keys.NotesSeenAt] = maxOf(it[Keys.NotesSeenAt] ?: 0L, millis) }
    }

    override suspend fun setCrashReports(enabled: Boolean) {
        dataStore.edit { it[Keys.CrashReports] = enabled }
    }

    override suspend fun setOnboardingDone() {
        dataStore.edit { it[Keys.OnboardingDone] = true }
    }

    override suspend fun setAmbientSound(sound: AmbientSound) {
        dataStore.edit { it[Keys.AmbientSound] = sound.name }
    }

    override suspend fun setVideoQuality(quality: VideoQuality) {
        dataStore.edit { it[Keys.VideoQuality] = quality.name }
    }

    override suspend fun setTimer(timer: TimerSettings) {
        dataStore.edit {
            it[Keys.TimerMode] = timer.mode.name
            it[Keys.CountdownMinutes] = timer.countdownMinutes
            it[Keys.FocusMinutes] = timer.focusMinutes
            it[Keys.RestMinutes] = timer.restMinutes
            it[Keys.Rounds] = timer.rounds
        }
    }

    override suspend fun setDailyGoalMinutes(minutes: Int) {
        dataStore.edit { it[Keys.DailyGoalMinutes] = minutes.coerceIn(15, 24 * 60) }
    }

    override suspend fun setDimScreenWhileRecording(enabled: Boolean) {
        dataStore.edit { it[Keys.DimScreen] = enabled }
    }

    override suspend fun setUseFrontCamera(front: Boolean) {
        dataStore.edit { it[Keys.FrontCamera] = front }
    }

    override suspend fun setLastSubject(subject: String) {
        dataStore.edit { it[Keys.LastSubject] = subject }
    }

    override suspend fun setKeepFullRecordings(keep: KeepFullRecordings) {
        dataStore.edit { it[Keys.KeepFullRecordings] = keep.name }
    }
}

private const val MINUTES_A_DAY = 24 * 60
