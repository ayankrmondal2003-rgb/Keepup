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

/** Beside the logo (06c, where first launch shows "1 of 4"): the account is a choice. */
const val SIGN_IN_LABEL = "Optional"

/** The title. Not Figma's "Welcome back" / "Create an account": one screen does both. */
const val SIGN_IN_TITLE = "Study together"

/** The line under the title (06c). */
const val SIGN_IN_INTRO = "See who’s focusing and reach a goal as a group."

/**
 * The two small cards under the sample group card (06c): what syncs, and what friends see. The
 * owner's wording (26 Dec 2026), true after S1: no "only" (names and streaks sync too); the streak is
 * what followers see.
 */
val SIGN_IN_POINTS: List<Pair<String, String>> = listOf(
    "Videos stay here" to "Never uploaded. Session times, focus time and categories sync.",
    "What friends see" to "Your name, focus time, streak and when you record.",
)

/** The line under the two cards (06c). */
const val SIGN_IN_WITHOUT_ACCOUNT = "Everything else works without an account."

/** Shown just above "Continue with Google" when signing in didn't work. */
fun signInProblemText(problem: SignInProblem): String = when (problem) {
    SignInProblem.NOT_AVAILABLE -> "This build of Stoic can't sign in."
    SignInProblem.NO_GOOGLE_ACCOUNT -> "There's no Google account on this phone. Add one in Android's settings, then try again."
    SignInProblem.OFFLINE -> "No internet connection. Connect and try again."
    SignInProblem.FAILED -> "Couldn't sign in. Check your connection and try again."
}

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
