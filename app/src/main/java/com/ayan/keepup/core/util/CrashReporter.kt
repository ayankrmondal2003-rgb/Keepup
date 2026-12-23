package com.ayan.keepup.core.util

/**
 * Part B step 12: crash reports (Firebase Crashlytics), on by default and switched off in
 * Profile → Settings → Crash reports. Behind an interface so screens and tests don't need Firebase.
 */
interface CrashReporter {
    /**
     * Whether this build can send crash reports at all: false in debug builds (owner: release
     * builds only) and in a build made without the Firebase project file (google-services.json).
     */
    val available: Boolean

    /**
     * Follows the Settings switch. Turning reports off also deletes any reports kept on the phone
     * from crashes while they were off, so those are never sent later. Quick; safe to call often.
     */
    fun setEnabled(enabled: Boolean)
}
