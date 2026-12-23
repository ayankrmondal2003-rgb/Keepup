package com.ayan.keepup.feature.signin

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.SignInProblem

/*
 * Texts about the optional account (Part C step 13): the sign-in screen, and the account lines on
 * Ranks, Profile and Settings. Kept here, without Compose, so they are unit-tested.
 */

/** The masthead title. Not Figma's "Welcome back" / "Create an account": one screen does both. */
const val SIGN_IN_TITLE = "Study together"

const val SIGN_IN_INTRO = "Sign in to join study groups and compare focus time with friends."

/** The three points under the intro: what an account is for, and what it isn't. */
val SIGN_IN_POINTS: List<Pair<String, String>> = listOf(
    "Everything else works without it" to "Recording, time-lapses and your stats never need an account.",
    "Your videos stay on this phone" to "Signing in uploads no videos or photos.",
    "Your Google name and email" to "Stoic gets them from Google for your account. You can sign out any time in Settings.",
)

/** Shown above the buttons when signing in didn't work. */
fun signInProblemText(problem: SignInProblem): String = when (problem) {
    SignInProblem.NOT_AVAILABLE -> "This build of Stoic can't sign in."
    SignInProblem.NO_GOOGLE_ACCOUNT -> "There's no Google account on this phone. Add one in Android's settings, then try again."
    SignInProblem.OFFLINE -> "No internet connection. Connect and try again."
    SignInProblem.FAILED -> "Couldn't sign in. Check your connection and try again."
}

/** Profile's "Study groups" card: "Sign in to join one" / "Signed in as Ayan". */
fun groupsCardLine(account: Account?): String = account?.let { "Signed in as ${it.shownName}" } ?: "Sign in to join one"

/** Ranks' card while signed in (study groups arrive in step 15). */
fun ranksSignedInText(account: Account): String =
    "Study groups and the weekly leaderboard are on their way. You're signed in as ${account.shownName}, so you're ready when they arrive."

/** Settings' Account card body. */
fun accountCardBody(account: Account?): String = when (account) {
    null -> "Sign in with Google to join study groups and the leaderboard. Everything else works without an account."
    else -> "Signed in with Google. Signing out keeps everything on this phone."
}

/** Shown in Settings when this build can't sign in at all (no Firebase project). */
fun accountNote(available: Boolean): String? = if (available) null else "This build can't sign in."

/** The letter in the account's round badge: "A" for "Ayan", "?" when there is no letter. */
fun accountInitial(account: Account): String =
    account.shownName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
