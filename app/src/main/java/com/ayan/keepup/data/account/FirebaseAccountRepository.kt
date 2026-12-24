package com.ayan.keepup.data.account

import android.content.Context
import com.ayan.keepup.BuildConfig
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.GoogleAccountPicker
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.DeleteProblem
import com.ayan.keepup.domain.model.SignInProblem
import com.ayan.keepup.domain.repository.AccountRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The account through Firebase Authentication (Part C step 13). Firebase saves the signed-in user
 * on the phone and restores it at launch, so [account] is already set when the app starts.
 * Nothing here logs names, emails or tokens.
 */
@Singleton
class FirebaseAccountRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val picker: GoogleAccountPicker,
    private val log: AppLogger,
) : AccountRepository {

    // Without app/google-services.json no Firebase app was set up and FirebaseAuth.getInstance()
    // would throw (as for crash reports): this build then simply can't sign in.
    private val auth: FirebaseAuth? = if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseAuth.getInstance() else null

    override val available: Boolean = auth != null && BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    private val current = MutableStateFlow(auth?.currentUser?.toAccount())
    override val account: StateFlow<Account?> = current.asStateFlow()

    init {
        // Called on every sign-in and sign-out (also when Firebase drops an account it can no longer
        // refresh, for example one deleted in the Firebase console).
        auth?.addAuthStateListener { current.value = it.currentUser?.toAccount() }
    }

    override suspend fun signInWithGoogle(idToken: String): SignInProblem? {
        val auth = auth ?: return SignInProblem.NOT_AVAILABLE
        return try {
            val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).awaitResult()
            // The listener above sets [current] too, but maybe a moment later: set it now so the
            // screen that asked sees the account at once.
            current.value = result.user?.toAccount()
            log.info(TAG, "signed in")
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseNetworkException) {
            log.warn(TAG, "sign-in: no connection", e)
            SignInProblem.OFFLINE
        } catch (e: Exception) {
            log.warn(TAG, "sign-in failed: ${e.javaClass.simpleName}", e)
            SignInProblem.FAILED
        }
    }

    override suspend fun signOut() {
        auth?.signOut()
        current.value = null
        picker.forget()
        log.info(TAG, "signed out")
    }

    override suspend fun confirm(idToken: String): DeleteProblem? {
        val user = auth?.currentUser ?: return DeleteProblem.NOT_SIGNED_IN
        // Another Google account picked: say so before sending its token anywhere (re-signing in with
        // it could make a Firebase account for that person; the Auth emulator does). Firebase's own
        // ERROR_USER_MISMATCH below stays as a second check.
        val google = user.providerData.firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID }
        val picked = GoogleTokens.subject(idToken)
        if (google != null && picked != null && picked != google.uid) {
            log.info(TAG, "confirm: another Google account was picked")
            return DeleteProblem.WRONG_ACCOUNT
        }
        return attempt("confirm") {
            user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).awaitResult()
        }
    }

    override suspend fun delete(): DeleteProblem? {
        val user = auth?.currentUser ?: return DeleteProblem.NOT_SIGNED_IN
        return attempt("delete") {
            user.delete().awaitResult()
            // Deleting signs out; the listener follows, but the screen should see it at once.
            current.value = null
            picker.forget()
            log.info(TAG, "account deleted")
        }
    }

    /** Runs one Firebase call of "Delete account" and says what went wrong, if anything. */
    private suspend fun attempt(what: String, block: suspend () -> Unit): DeleteProblem? = try {
        block()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseNetworkException) {
        log.warn(TAG, "$what: no connection", e)
        DeleteProblem.OFFLINE
    } catch (e: FirebaseAuthException) {
        // ERROR_USER_MISMATCH: the Google account picked to confirm is another one. Firebase sends it
        // as FirebaseAuthInvalidCredentialsException (seen on the Auth emulator), so the code decides.
        log.warn(TAG, "$what failed: ${e.errorCode}", e)
        if (e.errorCode == "ERROR_USER_MISMATCH") DeleteProblem.WRONG_ACCOUNT else DeleteProblem.FAILED
    } catch (e: Exception) {
        log.warn(TAG, "$what failed: ${e.javaClass.simpleName}", e)
        DeleteProblem.FAILED
    }

    private fun FirebaseUser.toAccount() = Account(uid = uid, name = displayName, email = email)

    private companion object {
        const val TAG = "KeepupAccount"
    }
}
