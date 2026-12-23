package com.ayan.keepup.feature.signin

import android.app.Activity
import com.ayan.keepup.core.util.GooglePick
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.SignInProblem
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeGoogleAccountPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

class SignInTextTest {
    @Test
    fun `the account is named by its name, else its email`() {
        assertEquals("Ayan Mondal", Account("u", " Ayan Mondal ", "a@example.com").shownName)
        assertEquals("a@example.com", Account("u", "  ", "a@example.com").shownName)
        assertEquals("your Google account", Account("u", null, null).shownName)
    }

    @Test
    fun `the lines on Profile, Ranks and Settings follow the account`() {
        val account = Account("u", "Ayan", "a@example.com")
        assertEquals("Sign in to join one", groupsCardLine(null))
        assertEquals("Signed in as Ayan", groupsCardLine(account))
        assertTrue(ranksSignedInText(account).contains("You're signed in as Ayan"))
        assertTrue(accountCardBody(null).startsWith("Sign in with Google"))
        assertEquals(
            "Signed in with Google. Each session's times, focus time and category sync to your account, never videos or " +
                "photos. Signing out keeps everything on this phone.",
            accountCardBody(account),
        )
        assertNull(accountNote(available = true))
        assertEquals("This build can't sign in.", accountNote(available = false))
    }

    @Test
    fun `the badge shows the first letter`() {
        assertEquals("A", accountInitial(Account("u", "ayan", null)))
        assertEquals("J", accountInitial(Account("u", null, "jamie@example.com")))
        assertEquals("Z", accountInitial(Account("u", "  (Zoë)", null)))
    }

    @Test
    fun `every problem has its own message`() {
        val messages = SignInProblem.entries.map(::signInProblemText)
        assertEquals(messages.size, messages.toSet().size)
        assertEquals("No internet connection. Connect and try again.", signInProblemText(SignInProblem.OFFLINE))
    }
}

/** The sign-in flow with a fake account sheet and a fake Firebase (Robolectric only supplies an Activity). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SignInViewModelTest {
    private val accounts = FakeAccountRepository()
    private val picker = FakeGoogleAccountPicker()
    private lateinit var activity: Activity

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        activity = Robolectric.buildActivity(Activity::class.java).get()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a picked account signs in to Firebase and closes the screen`() {
        val vm = SignInViewModel(accounts, picker)
        vm.continueWithGoogle(activity)
        assertEquals(listOf("token-1"), accounts.tokensSeen)
        val state = vm.state.value
        assertTrue(state.signedIn)
        assertFalse(state.busy)
        assertNull(state.problem)
        assertEquals("Test Person", accounts.account.value?.name)
    }

    @Test
    fun `closing the sheet changes nothing`() {
        picker.next = GooglePick.Cancelled
        val vm = SignInViewModel(accounts, picker)
        vm.continueWithGoogle(activity)
        assertEquals(SignInUiState(), vm.state.value)
        assertTrue(accounts.tokensSeen.isEmpty())
    }

    @Test
    fun `a problem in the sheet or in Firebase is shown, and trying again clears it`() {
        picker.next = GooglePick.Problem(SignInProblem.NO_GOOGLE_ACCOUNT)
        val vm = SignInViewModel(accounts, picker)
        vm.continueWithGoogle(activity)
        assertEquals(SignInProblem.NO_GOOGLE_ACCOUNT, vm.state.value.problem)

        picker.next = GooglePick.Token("token-2")
        accounts.nextProblem = SignInProblem.OFFLINE
        vm.continueWithGoogle(activity)
        assertEquals(SignInProblem.OFFLINE, vm.state.value.problem)
        assertFalse(vm.state.value.signedIn)
        assertNull(accounts.account.value)

        accounts.nextProblem = null
        vm.continueWithGoogle(activity)
        assertNull(vm.state.value.problem)
        assertTrue(vm.state.value.signedIn)
    }

    @Test
    fun `a build that can't sign in says so and never opens the sheet`() {
        val vm = SignInViewModel(FakeAccountRepository(available = false), picker)
        assertFalse(vm.state.value.available)
        assertEquals(SignInProblem.NOT_AVAILABLE, vm.state.value.problem)
        vm.continueWithGoogle(activity)
        assertEquals(0, picker.shown)
    }
}
