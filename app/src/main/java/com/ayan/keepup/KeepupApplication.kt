package com.ayan.keepup

import android.app.Application
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.IoDispatcher
import com.ayan.keepup.domain.recording.SessionManager
import com.ayan.keepup.domain.usecase.CleanUpRecordings
import com.ayan.keepup.domain.usecase.MakeThumbnails
import com.ayan.keepup.domain.usecase.ShareStoryVideo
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
    @Inject lateinit var shareStory: ShareStoryVideo
    @Inject lateinit var cleanUpRecordings: CleanUpRecordings
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope
    @Inject @IoDispatcher lateinit var io: CoroutineDispatcher

    override fun onCreate() {
        super.onCreate() // Hilt fills in the @Inject fields here.
        // A session still "active" in the database means the app was killed while
        // recording. Finalize it now with whatever video survived (runs in the background).
        sessionManager.recoverOnLaunch()
        // Then give finished sessions (including just-recovered ones) their thumbnails.
        appScope.launch(io) {
            sessionManager.awaitRecovery()
            makeThumbnails()
            shareStory.cleanUp() // videos shared in an earlier run, once old enough
            cleanUpRecordings() // the "keep full recordings" setting (after thumbnails are made)
        }
    }
}
