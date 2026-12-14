package com.ayan.keepup.domain.repository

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
}
