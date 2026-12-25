package com.ayan.keepup.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test
    fun `dark is the default and only Same as phone follows the phone`() {
        assertEquals(Appearance.DARK, UserSettings().appearance)
        assertFalse(Appearance.DARK.isLight(phoneIsDark = false))
        assertTrue(Appearance.LIGHT.isLight(phoneIsDark = true))
        assertTrue(Appearance.PHONE.isLight(phoneIsDark = false))
        assertFalse(Appearance.PHONE.isLight(phoneIsDark = true))
    }
}
