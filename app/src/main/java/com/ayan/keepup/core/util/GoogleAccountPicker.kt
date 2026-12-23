package com.ayan.keepup.core.util

import android.app.Activity
import com.ayan.keepup.domain.model.SignInProblem

/**
 * Android's "Sign in with Google" sheet (Credential Manager), Part C step 13. Behind an interface so
 * screens and tests don't need Google Play services.
 */
interface GoogleAccountPicker {
    /**
     * Shows the sheet over [activity] (it needs a visible activity) and waits for the person to pick
     * an account. Returns that account's Google ID token, or why there is none.
     */
    suspend fun pick(activity: Activity): GooglePick

    /** After signing out: the next sheet doesn't pick the last account by itself. */
    suspend fun forget()
}

sealed interface GooglePick {
    /** A Google ID token for Firebase ([com.ayan.keepup.domain.repository.AccountRepository.signInWithGoogle]). */
    data class Token(val idToken: String) : GooglePick

    /** The person closed the sheet: nothing to say. */
    data object Cancelled : GooglePick

    data class Problem(val problem: SignInProblem) : GooglePick
}
