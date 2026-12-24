package com.ayan.keepup.data.account

import java.util.Base64

/**
 * Reads which Google account an ID token is for (Part C step 18), without checking it: Firebase
 * does the checking. Used only to compare the account picked for "Delete account" with the signed-in
 * one, so another person's token is never sent to Firebase.
 */
object GoogleTokens {
    private val SUBJECT = Regex("\"sub\"\\s*:\\s*\"([^\"]+)\"")

    /**
     * The token's `sub` (the Google account ID), or null when it can't be read. A real token is a
     * JWT (header.payload.signature, base64url); the Auth emulator's made-up one is plain JSON.
     */
    fun subject(idToken: String): String? {
        val parts = idToken.split('.')
        val payload = if (parts.size == 3) decode(parts[1]) else idToken
        return payload?.let { SUBJECT.find(it)?.groupValues?.get(1) }
    }

    private fun decode(part: String): String? = try {
        String(Base64.getUrlDecoder().decode(part.trimEnd('=')), Charsets.UTF_8)
    } catch (e: IllegalArgumentException) {
        null
    }
}
