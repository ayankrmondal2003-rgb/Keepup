package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.DeleteProblem
import com.ayan.keepup.domain.model.SignInProblem
import kotlinx.coroutines.flow.StateFlow

/**
 * The optional account (Part C step 13), kept by Firebase Authentication. The Google account sheet
 * that produces [signInWithGoogle]'s ID token is shown by the screen (it needs an Activity).
 */
interface AccountRepository {
    /** False when this build can't sign in (no Firebase project, or Google sign-in not set up in it). */
    val available: Boolean

    /** The signed-in account, or null. Already set at launch when someone signed in before. */
    val account: StateFlow<Account?>

    /** Signs in to Firebase with a Google ID token. Null when it worked ([account] then has it). */
    suspend fun signInWithGoogle(idToken: String): SignInProblem?

    /** Signs out of Stoic (the Google account stays on the phone). Nothing on the phone is deleted. */
    suspend fun signOut()

    /**
     * Confirms it's the signed-in person with a fresh Google ID token (Part C step 18): Firebase
     * deletes an account only shortly after a sign-in. Null when it worked.
     */
    suspend fun confirm(idToken: String): DeleteProblem?

    /**
     * Deletes the signed-in Firebase account itself, which signs out. Its synced data must go first:
     * afterwards nobody may touch it any more. Null when it worked.
     */
    suspend fun delete(): DeleteProblem?
}
