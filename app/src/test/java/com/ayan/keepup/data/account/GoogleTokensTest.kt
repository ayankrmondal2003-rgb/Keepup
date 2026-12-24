package com.ayan.keepup.data.account

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Part C step 18: which Google account a picked ID token is for. */
class GoogleTokensTest {
    private fun part(json: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray())

    @Test
    fun `a real token's subject comes from its payload`() {
        val token = part("""{"alg":"RS256","kid":"k"}""") + "." +
            part("""{"iss":"https://accounts.google.com","sub":"110248495921238986420","email":"a@example.com"}""") + ".c2ln"
        assertEquals("110248495921238986420", GoogleTokens.subject(token))
    }

    @Test
    fun `the Auth emulator's made-up token is plain JSON`() {
        assertEquals("test-sam", GoogleTokens.subject("""{"sub":"test-sam","email":"sam@example.com","email_verified":true,"name":"Sam"}"""))
    }

    @Test
    fun `anything unreadable has no subject, and Firebase decides`() {
        assertNull(GoogleTokens.subject("not a token"))
        assertNull(GoogleTokens.subject("a.%%%.c"))
        assertNull(GoogleTokens.subject(part("""{"email":"a@example.com"}""").let { "h.$it.s" }))
    }
}
