package com.ayan.keepup

import android.app.Application
import com.ayan.keepup.domain.recording.SessionManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point. @HiltAndroidApp makes Hilt generate the app-wide
 * dependency container that every @AndroidEntryPoint (activity, etc.) draws from.
 */
@HiltAndroidApp
class KeepupApplication : Application() {

    @Inject lateinit var sessionManager: SessionManager

    override fun onCreate() {
        super.onCreate() // Hilt fills in the @Inject fields here.
        // A session still "active" in the database means the app was killed while
        // recording. Finalize it now with whatever video survived (runs in the background).
        sessionManager.recoverOnLaunch()
    }
}
