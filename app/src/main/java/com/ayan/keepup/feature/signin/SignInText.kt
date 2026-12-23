package com.ayan.keepup.feature.signin

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.SignInProblem
import com.ayan.keepup.domain.model.SyncPhase
import com.ayan.keepup.domain.model.SyncProblem
import com.ayan.keepup.domain.model.SyncStatus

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
    "Your videos stay on this phone" to "Only each session's times, focus time and category go to your account. Never videos or photos.",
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
    else -> "Signed in with Google. Each session's times, focus time and category sync to your account, never videos or " +
        "photos. Signing out keeps everything on this phone."
}

/**
 * The sync line under the account in Settings (Part C step 14): "5 sessions synced", "Syncing 3
 * sessions…", "2 sessions waiting for a connection"…, plus a sentence when some can't be synced.
 * Null when there is nothing to say (signed out, or this build can't sync).
 */
fun syncStatusText(status: SyncStatus): String? {
    val main = when (status.phase) {
        SyncPhase.NOT_AVAILABLE, SyncPhase.SIGNED_OUT -> return null
        SyncPhase.SYNCING -> "Syncing ${sessionCount(status.pending)}…"
        SyncPhase.UP_TO_DATE -> when (status.synced) {
            0 -> "No sessions to sync yet"
            else -> "${sessionCount(status.synced)} synced · up to date"
        }
        SyncPhase.WAITING -> when (status.problem) {
            SyncProblem.OFFLINE -> "${sessionCount(status.pending.coerceAtLeast(1))} waiting for a connection"
            else -> "${sessionCount(status.pending.coerceAtLeast(1))} not synced yet · Stoic will try again"
        }
    }
    val refused = when (status.refused) {
        0 -> ""
        1 -> ". 1 session can't sync: it overlaps another one or its day would pass 24 hours"
        else -> ". ${status.refused} sessions can't sync: they overlap others or their day would pass 24 hours"
    }
    return main + refused
}

private fun sessionCount(n: Int) = if (n == 1) "1 session" else "$n sessions"

/** Shown in Settings when this build can't sign in at all (no Firebase project). */
fun accountNote(available: Boolean): String? = if (available) null else "This build can't sign in."

/** The letter in the account's round badge: "A" for "Ayan", "?" when there is no letter. */
fun accountInitial(account: Account): String =
    account.shownName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
