package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.Appearance
import com.ayan.keepup.domain.model.AmbientSound
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun setDailyGoalMinutes(minutes: Int)
    suspend fun setDimScreenWhileRecording(enabled: Boolean)
    suspend fun setUseFrontCamera(front: Boolean)
    suspend fun setLastSubject(subject: String)
    suspend fun setKeepFullRecordings(keep: KeepFullRecordings)
    suspend fun setTimer(timer: TimerSettings)
    suspend fun setAmbientSound(sound: AmbientSound)
    suspend fun setVideoQuality(quality: com.ayan.keepup.domain.model.VideoQuality)
    /** Blank clears the name. */
    suspend fun setDisplayName(name: String)
    suspend fun setOnboardingDone()
    suspend fun setSticker(layout: com.ayan.keepup.domain.model.StickerLayout, ink: com.ayan.keepup.domain.model.StickerInk)
    /** Focus days a week for the weekly streak (T7), 1..7. */
    suspend fun setWeeklyStreakTarget(days: Int)

    suspend fun setAppearance(appearance: Appearance)
    /** Silence notifications while recording (A3). */
    suspend fun setDoNotDisturb(enabled: Boolean)
    /** Pin Stoic to the screen during a session (A4). */
    suspend fun setLockMode(enabled: Boolean)
    /** Send crash reports (B12). */
    suspend fun setCrashReports(enabled: Boolean)
    suspend fun setShowFocusing(enabled: Boolean)
    /** Settings → Privacy (Part C step 18). */
    suspend fun setPrivateProfile(enabled: Boolean)
    /** Settings → Privacy → Approve followers (Tier 2 S1). */
    suspend fun setApproveFollowers(enabled: Boolean)
    /** Settings → Privacy → Share my sessions with followers (Tier 2 S2); turning it on stores [nowMillis]. */
    suspend fun setShareSessions(enabled: Boolean, nowMillis: Long)
    /** The Ranks chip last picked (S2). */
    suspend fun setRanksChip(name: String)
    suspend fun setNotesSeenAt(millis: Long)

    /** Settings → Notifications (Part C step 16). */
    suspend fun setAlertChannel(channel: com.ayan.keepup.domain.model.AlertChannel, enabled: Boolean)
    suspend fun setQuietHours(quiet: com.ayan.keepup.domain.model.QuietHours)
    suspend fun setNotificationsPromptDone()
    suspend fun setNotificationsAsked()

    /** The weekly wrap (Part C step 19): its notification switch, and which week was announced / opened. */
    suspend fun setWeeklyWrapAlert(enabled: Boolean)
    suspend fun setWrapNotifiedWeek(monday: Int)
    suspend fun setWrapSeenWeek(monday: Int)
}
