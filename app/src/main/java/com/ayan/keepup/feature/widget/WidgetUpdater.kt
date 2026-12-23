package com.ayan.keepup.feature.widget

import android.content.Context
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.recording.SessionManager
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Redraws the home-screen widget (A6) while the app runs, whenever what it shows may have
 * changed: a session saved, discarded or recovered, the daily goal, a streak freeze, a session
 * opened, paused or closed. Changes only happen while the app runs, so this is enough; the
 * day change at midnight is the widget's own alarm.
 */
@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
    private val freezes: StreakFreezeRepository,
    private val sessionManager: SessionManager,
    private val logger: AppLogger,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(
                sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
                settings.settings.map { it.dailyGoalMinutes },
                freezes.observeFrozenDays(),
                sessionManager.state.map(::widgetSession),
            ) { list, goal, frozen, session -> listOf(list, goal, frozen, session) }
                .distinctUntilChanged()
                .collectLatest { // also once at launch: anything may have changed while the app was closed
                    delay(UPDATE_DELAY_MS) // one redraw for a burst of changes
                    try {
                        updateStoicWidgets(context)
                    } catch (e: CancellationException) {
                        throw e // a newer change arrived: collectLatest starts over
                    } catch (e: Exception) {
                        logger.warn(TAG, "widget update failed", e)
                    }
                }
        }
    }

    private companion object {
        const val TAG = "StoicWidget"
        const val UPDATE_DELAY_MS = 500L
    }
}
