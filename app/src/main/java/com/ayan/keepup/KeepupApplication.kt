package com.ayan.keepup

import android.app.Application
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.CrashReporter
import com.ayan.keepup.core.util.DoNotDisturb
import com.ayan.keepup.core.util.FirebaseEmulator
import com.ayan.keepup.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.data.alerts.SystemAlertNotifier
import com.ayan.keepup.data.groups.GroupStatsPublisher
import com.ayan.keepup.domain.usecase.AlertSchedule
import com.ayan.keepup.domain.usecase.OpenAppAlerts
import com.ayan.keepup.data.sync.SessionSyncRunner
import com.ayan.keepup.domain.recording.SessionManager
import com.ayan.keepup.domain.usecase.CleanUpRecordings
import com.ayan.keepup.domain.usecase.MakeThumbnails
import com.ayan.keepup.domain.usecase.ShareStory
import com.ayan.keepup.feature.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point. @HiltAndroidApp makes Hilt generate the app-wide
 * dependency container that every @AndroidEntryPoint (activity, etc.) draws from.
 */
@HiltAndroidApp
class KeepupApplication : Application() {

    @Inject lateinit var sessionManager: SessionManager
    @Inject lateinit var makeThumbnails: MakeThumbnails
    @Inject lateinit var shareStory: ShareStory
    @Inject lateinit var cleanUpRecordings: CleanUpRecordings
    @Inject lateinit var doNotDisturb: DoNotDisturb
    @Inject lateinit var widgetUpdater: WidgetUpdater
    @Inject lateinit var crashReporter: CrashReporter
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var sessionSync: SessionSyncRunner
    @Inject lateinit var groupStats: GroupStatsPublisher
    @Inject lateinit var followPublisher: com.ayan.keepup.data.follows.FollowPublisher
    @Inject lateinit var feedPublisher: com.ayan.keepup.data.feed.FeedPublisher
    @Inject lateinit var alertNotifier: SystemAlertNotifier
    @Inject lateinit var alertSchedule: AlertSchedule
    @Inject lateinit var openAppAlerts: OpenAppAlerts
    @Inject lateinit var wrapNotifier: com.ayan.keepup.data.alerts.SystemWrapNotifier
    @Inject lateinit var wrapSchedule: com.ayan.keepup.domain.usecase.WeeklyWrapSchedule
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope
    @Inject @IoDispatcher lateinit var io: CoroutineDispatcher

    override fun onCreate() {
        // Debug builds only (Part C step 17): the Firebase emulators on the PC when switched on.
        // Before Hilt, which already creates objects that use Firebase.
        FirebaseEmulator.connectIfOn(this)
        super.onCreate() // Hilt fills in the @Inject fields here.
        // Crash reports (B12) follow Settings → Crash reports: once at every launch (which also
        // deletes crashes kept from a run with them off), then on every change of the switch.
        appScope.launch {
            settings.settings.map { it.crashReports }.distinctUntilChanged().collect(crashReporter::setEnabled)
        }
        // A session still "active" in the database means the app was killed while
        // recording. Finalize it now with whatever video survived (runs in the background).
        sessionManager.recoverOnLaunch()
        // The home-screen widget follows the sessions, the goal and an open session (A6).
        widgetUpdater.start(appScope)
        // Signed in (Part C step 14): kept sessions' details sync to the account while Stoic runs.
        sessionSync.start(appScope)
        groupStats.start(appScope)
        // Following (Tier 2 S1): the user's card and, while someone follows them, their numbers.
        followPublisher.start(appScope)
        feedPublisher.start(appScope)
        // Notifications (Part C step 16): Android's channels for them, the 15-minute background
        // check while it has something to do, and banners for news while Stoic is open.
        alertNotifier.createChannels()
        alertSchedule.start(appScope)
        openAppAlerts.start(appScope)
        // The weekly wrap (step 19): its channel, and its Sunday-evening job while it has something to do.
        wrapNotifier.createChannel()
        wrapSchedule.start(appScope)
        // Then give finished sessions (including just-recovered ones) their thumbnails.
        appScope.launch(io) {
            // No session is recording at launch: a Do Not Disturb rule still on was left by a
            // crash or a kill during a session (A3), so give the notifications back.
            doNotDisturb.setActive(false)
            sessionManager.awaitRecovery()
            makeThumbnails()
            shareStory.cleanUp() // videos shared in an earlier run, once old enough
            cleanUpRecordings() // the "keep full recordings" setting (after thumbnails are made)
        }
    }
}
