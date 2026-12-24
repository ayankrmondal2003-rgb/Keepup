package com.ayan.keepup.core.util

import android.content.Context
import android.util.Log
import com.ayan.keepup.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Debug builds only (Part C step 17): when switched on for this device, Firebase Auth and Cloud
 * Firestore talk to the Firebase emulators on the PC (`firestore-tests/`, `npm run emulators`)
 * instead of the real project, so the app can be tried with made-up friends (`npm run friends`).
 *
 * The debug-only `EmulatorSwitchActivity` turns it on and off; the PC's address is kept in this
 * app's private preferences. Release builds never read it: BuildConfig.DEBUG is false there, so
 * R8 removes the code.
 */
object FirebaseEmulator {
    const val FIRESTORE_PORT = 8080
    const val AUTH_PORT = 9099
    const val PREFERENCES = "debug_firebase_emulator"
    const val KEY_HOST = "host"
    private const val TAG = "KeepupEmulator"

    /** The PC's address as this device sees it, or null when the real project is used. */
    fun host(context: Context): String? {
        if (!BuildConfig.DEBUG) return null
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(KEY_HOST, null)
    }

    /**
     * Points Auth and Firestore at the emulators when switched on. Must run first thing at launch,
     * before anything signs in or reads: Firebase only accepts this before the first use.
     */
    fun connectIfOn(context: Context) {
        val host = host(context) ?: return
        if (FirebaseApp.getApps(context).isEmpty()) return
        FirebaseAuth.getInstance().useEmulator(host, AUTH_PORT)
        FirebaseFirestore.getInstance().useEmulator(host, FIRESTORE_PORT)
        Log.w(TAG, "using the Firebase emulators at $host (not the real project)")
    }
}
