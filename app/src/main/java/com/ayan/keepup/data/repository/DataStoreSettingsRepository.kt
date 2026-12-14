package com.ayan.keepup.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ayan.keepup.domain.model.AmbientSound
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
        )
    }

    override suspend fun setAmbientSound(sound: AmbientSound) {
        dataStore.edit { it[Keys.AmbientSound] = sound.name }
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
