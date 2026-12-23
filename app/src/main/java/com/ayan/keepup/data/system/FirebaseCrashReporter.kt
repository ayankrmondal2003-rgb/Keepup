package com.ayan.keepup.data.system

import android.content.Context
import com.ayan.keepup.BuildConfig
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.CrashReporter
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Crash reports through Firebase Crashlytics (Part B step 12).
 *
 * Firebase sets itself up before `Application.onCreate` (its own content provider), and Crashlytics
 * catches crashes from then on. Whether it may *send* them is its "data collection" switch:
 * - the manifest gives the starting value (release on, debug off: `crashReportsByDefault`);
 * - [setEnabled] overrides it. Crashlytics stores that choice and uses it at every later launch
 *   (a "turn off" fully applies from the next launch: crashes until then wait on the phone).
 * While collection is off, Crashlytics keeps crashes on the phone and would send them once it is
 * turned back on, so turning off also deletes them, and the app calls [setEnabled] at each launch.
 */
@Singleton
class FirebaseCrashReporter @Inject constructor(
    @ApplicationContext context: Context,
    private val log: AppLogger,
) : CrashReporter {

    // Without app/google-services.json the build has no Firebase project, so no Firebase app was
    // set up and FirebaseCrashlytics.getInstance() would throw: then there is nothing to switch.
    private val crashlytics: FirebaseCrashlytics? =
        if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseCrashlytics.getInstance() else null

    override val available: Boolean = crashlytics != null && !BuildConfig.DEBUG

    override fun setEnabled(enabled: Boolean) {
        val crashlytics = crashlytics ?: return
        val send = enabled && available
        crashlytics.setCrashlyticsCollectionEnabled(send)
        if (!send) crashlytics.deleteUnsentReports()
        log.info(TAG, if (send) "crash reports on" else "crash reports off")
    }

    private companion object {
        const val TAG = "KeepupCrashReports"
    }
}
