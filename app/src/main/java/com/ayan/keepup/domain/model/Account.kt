package com.ayan.keepup.domain.model

/**
 * The signed-in account (Part C step 13). Optional: only study groups and leaderboards need one;
 * recording, time-lapses and stats work without it. Made by signing in with Google; Firebase
 * Authentication keeps it and remembers it between launches.
 *
 * [uid] is Firebase's ID for the account (later steps file synced data under it). [name] and
 * [email] come from the Google account and may be missing.
 */
data class Account(val uid: String, val name: String?, val email: String?) {
    /** How the app names the account: "Ayan Mondal", else the email, else "your Google account". */
    val shownName: String
        get() = name?.trim()?.takeIf { it.isNotEmpty() } ?: email?.trim()?.takeIf { it.isNotEmpty() } ?: "your Google account"
}

/** Why "Delete account" (Part C step 18) didn't finish; trying again carries on where it stopped. */
enum class DeleteProblem {
    NOT_SIGNED_IN,

    /** Firebase couldn't be reached (deleting needs a connection). */
    OFFLINE,

    /** The Google account picked to confirm isn't the signed-in one. */
    WRONG_ACCOUNT,

    /** Anything else (logged); the message suggests trying again. */
    FAILED,
}

/** Why signing in didn't work (closing the account sheet is not a problem: nothing is shown then). */
enum class SignInProblem {
    /** This build has no Firebase project with Google sign-in (no google-services.json, or made before it was set up). */
    NOT_AVAILABLE,

    /** The phone has no Google account to pick. */
    NO_GOOGLE_ACCOUNT,

    /** Firebase couldn't be reached. */
    OFFLINE,

    /** Anything else (logged); the message suggests trying again. */
    FAILED,
}
