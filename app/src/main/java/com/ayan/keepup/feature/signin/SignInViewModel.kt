package com.ayan.keepup.feature.signin

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.GoogleAccountPicker
import com.ayan.keepup.core.util.GooglePick
import com.ayan.keepup.domain.model.SignInProblem
import com.ayan.keepup.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SignInUiState(
    /** False when this build can't sign in: the Google button is off and the reason is shown. */
    val available: Boolean = true,
    /** The account sheet is up, or Firebase is checking the account. */
    val busy: Boolean = false,
    val problem: SignInProblem? = null,
    /** Signed in from this screen: it closes. */
    val signedIn: Boolean = false,
)

/**
 * "Continue with Google" (Part C step 13): Android's account sheet gives a Google ID token, then
 * Firebase signs in with it. Closing the sheet just leaves the screen as it was.
 */
@HiltViewModel
class SignInViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val picker: GoogleAccountPicker,
) : ViewModel() {

    private val _state = MutableStateFlow(
        SignInUiState(
            available = accounts.available,
            problem = if (accounts.available) null else SignInProblem.NOT_AVAILABLE,
        ),
    )
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    /**
     * [activity] shows Android's account sheet. It is only held while the sheet is up (the app is
     * portrait-only, so the activity isn't recreated by turning the phone meanwhile).
     */
    fun continueWithGoogle(activity: Activity) {
        if (_state.value.busy || !accounts.available) return
        _state.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            when (val pick = picker.pick(activity)) {
                GooglePick.Cancelled -> _state.update { it.copy(busy = false) }
                is GooglePick.Problem -> _state.update { it.copy(busy = false, problem = pick.problem) }
                is GooglePick.Token -> {
                    val problem = accounts.signInWithGoogle(pick.idToken)
                    _state.update { it.copy(busy = false, problem = problem, signedIn = problem == null) }
                }
            }
        }
    }
}
