package com.ayan.keepup.core.util

import android.content.Context
import android.util.Log
import com.ayan.keepup.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONObject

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

    /** One-shot (step 18): the made-up person the next account "pick" is, to try a wrong account. */
    const val KEY_NEXT_PICK = "next_pick"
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

    /**
     * A made-up Google ID token for [name] as the Auth emulator takes it: plain JSON, it checks no
     * signature. The same name always gives the same made-up Google account ("test-sam").
     */
    fun madeUpToken(name: String): String {
        val id = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        return madeUpToken("test-$id", "$id@example.com", name)
    }

    private fun madeUpToken(sub: String, email: String, name: String): String = JSONObject()
        .put("sub", sub)
        .put("email", email)
        .put("email_verified", true)
        .put("name", name)
        .toString()

    /**
     * On the emulators only (Part C step 18): what Google's account sheet would hand back, since the
     * Android emulator has no Google account. The signed-in made-up account confirms itself (Settings →
     * Delete account), or the one-shot [KEY_NEXT_PICK] person. Null otherwise: the real sheet shows.
     */
    fun madeUpPick(context: Context): String? {
        if (host(context) == null) return null
        val prefs = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        prefs.getString(KEY_NEXT_PICK, null)?.let { name ->
            prefs.edit().remove(KEY_NEXT_PICK).commit()
            Log.w(TAG, "account sheet skipped: made-up \"$name\" picked")
            return madeUpToken(name)
        }
        val user = FirebaseAuth.getInstance().currentUser ?: return null
        val google = user.providerData.firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID } ?: return null
        Log.w(TAG, "account sheet skipped: the signed-in made-up account confirms itself")
        return madeUpToken(google.uid, user.email.orEmpty(), user.displayName.orEmpty())
    }
}
