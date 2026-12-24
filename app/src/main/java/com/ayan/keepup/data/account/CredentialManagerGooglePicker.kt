package com.ayan.keepup.data.account

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.ayan.keepup.BuildConfig
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.FirebaseEmulator
import com.ayan.keepup.core.util.GoogleAccountPicker
import com.ayan.keepup.core.util.GooglePick
import com.ayan.keepup.domain.model.SignInProblem
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * "Continue with Google" through Credential Manager (Part C step 13): Android shows its own sheet
 * with the phone's Google accounts (and a way to add one); Google Play services hands back a signed
 * Google ID token for the chosen account. No permission is needed, and the app never sees a password.
 *
 * This is the *button* flow ([GetSignInWithGoogleOption]): it always asks which account, unlike the
 * one-tap sheet that can sign in by itself.
 */
@Singleton
class CredentialManagerGooglePicker @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val log: AppLogger,
) : GoogleAccountPicker {

    override suspend fun pick(activity: Activity): GooglePick {
        // Debug builds on the Firebase emulators (C17/C18) only: no Google account there, so a made-up
        // one answers (FirebaseEmulator). Always null in release builds.
        FirebaseEmulator.madeUpPick(appContext)?.let { return GooglePick.Token(it) }
        // The project's web client ID: Firebase only accepts ID tokens made for it (see app/build.gradle.kts).
        val serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (serverClientId.isBlank()) return GooglePick.Problem(SignInProblem.NOT_AVAILABLE)
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId).build())
            .build()
        return try {
            // Suspends while the sheet is up. It needs the activity (not the app context) to show it.
            val credential = CredentialManager.create(activity).getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GooglePick.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                log.warn(TAG, "unexpected credential type ${credential.type}")
                GooglePick.Problem(SignInProblem.FAILED)
            }
        } catch (e: GetCredentialCancellationException) {
            GooglePick.Cancelled
        } catch (e: NoCredentialException) {
            GooglePick.Problem(SignInProblem.NO_GOOGLE_ACCOUNT)
        } catch (e: GetCredentialException) {
            // Also what a missing SHA-1 fingerprint in the Firebase console looks like ("[28444]
            // Developer console is not set up correctly"): see docs/firebase-setup.md.
            log.warn(TAG, "account sheet failed: ${e.type}", e)
            GooglePick.Problem(SignInProblem.FAILED)
        } catch (e: GoogleIdTokenParsingException) {
            log.warn(TAG, "couldn't read the Google ID token", e)
            GooglePick.Problem(SignInProblem.FAILED)
        }
    }

    override suspend fun forget() {
        try {
            CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            log.warn(TAG, "couldn't clear the sign-in state", e)
        }
    }

    private companion object {
        const val TAG = "KeepupAccount"
    }
}
