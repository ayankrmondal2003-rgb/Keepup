package com.ayan.keepup.debug

import android.content.Context
import android.os.Bundle
import android.os.Process
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.ayan.keepup.core.util.FirebaseEmulator
import com.ayan.keepup.data.account.awaitResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch

/**
 * Debug builds only (Part C step 17): points this device's Stoic at the Firebase emulators on the
 * PC (Auth + Firestore, started with `npm run emulators` in firestore-tests/), signs in there as a
 * made-up person, or goes back to the real project. Meant for the Android emulator (the PC is
 * 10.0.2.2 there). Results go to logcat, tag KeepupEmulator.
 *
 *   adb shell am start -n com.ayan.keepup/.debug.EmulatorSwitchActivity --es mode on [--es host 10.0.2.2]
 *   adb shell am start -n com.ayan.keepup/.debug.EmulatorSwitchActivity --es mode signin --es name Sam
 *   adb shell am start -n com.ayan.keepup/.debug.EmulatorSwitchActivity --es mode confirmas --es name Leo
 *   adb shell am start -n com.ayan.keepup/.debug.EmulatorSwitchActivity --es mode status
 *   adb shell am start -n com.ayan.keepup/.debug.EmulatorSwitchActivity --es mode off
 *
 * "on" refuses while a real account is signed in (sign out in Settings first), so the owner's
 * account never meets the emulators. "on" and "off" end Stoic's process: Firebase reads the
 * setting only at launch, so the next start uses it.
 *
 * Step 18: on the emulators Google's account sheet is skipped (there is no Google account): the
 * signed-in made-up account confirms itself for Delete account. "confirmas" makes the next pick
 * another made-up person, once, to see the "different Google account" message.
 */
class EmulatorSwitchActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(FirebaseEmulator.PREFERENCES, Context.MODE_PRIVATE)
        val host = FirebaseEmulator.host(this)
        val auth = FirebaseAuth.getInstance()
        when (intent.getStringExtra("mode") ?: "status") {
            "on" -> {
                if (host == null && auth.currentUser != null) {
                    Log.w(TAG, "a real account is signed in: sign out in Settings first (nothing changed)")
                    finish()
                    return
                }
                val newHost = intent.getStringExtra("host") ?: "10.0.2.2"
                prefs.edit().putString(FirebaseEmulator.KEY_HOST, newHost).commit()
                Log.i(TAG, "emulators on at $newHost: Stoic stops now, start it again")
                restart()
            }
            "off" -> {
                // The made-up account belongs to the emulators: sign it out before going back.
                if (host != null) auth.signOut()
                prefs.edit().remove(FirebaseEmulator.KEY_HOST).commit()
                Log.i(TAG, "emulators off (the real project again): Stoic stops now, start it again")
                restart()
            }
            "confirmas" -> {
                if (host == null) {
                    Log.w(TAG, "only on the emulators (mode on first)")
                } else {
                    val name = intent.getStringExtra("name") ?: "Leo"
                    prefs.edit().putString(FirebaseEmulator.KEY_NEXT_PICK, name).commit()
                    Log.i(TAG, "the next account pick is the made-up \"$name\"")
                }
                finish()
            }
            "signin" -> {
                if (host == null) {
                    Log.w(TAG, "emulators are off: made-up accounts only work there (nothing changed)")
                    finish()
                    return
                }
                val name = intent.getStringExtra("name") ?: "Sam"
                signIn(auth, name)
            }
            else -> {
                Log.i(TAG, "emulators ${host?.let { "on at $it" } ?: "off"}, signed in: ${auth.currentUser?.uid ?: "nobody"}")
                finish()
            }
        }
    }

    /**
     * The Auth emulator takes a made-up Google ID token written as plain JSON (it checks no
     * signature), so this signs in the same way the app does after Google's account picker.
     */
    private fun signIn(auth: FirebaseAuth, name: String) {
        val token = FirebaseEmulator.madeUpToken(name)
        lifecycleScope.launch {
            try {
                val user = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).awaitResult().user
                Log.i(TAG, "signed in on the emulators as \"$name\", uid ${user?.uid}")
            } catch (e: Exception) {
                Log.w(TAG, "sign-in on the emulators failed (are they running?)", e)
            }
            finish()
        }
    }

    /** True once "on"/"off" changed the setting: the process ends when this screen has closed. */
    private var endProcessWhenClosed = false

    private fun restart() {
        endProcessWhenClosed = true
        finishAndRemoveTask()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Not at once: Firebase saves a sign-out in the background, and Android finishes such saves
        // while an activity stops. Ending the process before that (found on the emulator, C17) kept
        // the made-up account signed in, and Stoic then tried the real project with it (refused).
        if (endProcessWhenClosed) Process.killProcess(Process.myPid())
    }

    private companion object {
        const val TAG = "KeepupEmulator"
    }
}
