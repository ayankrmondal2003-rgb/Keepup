package com.ayan.keepup.feature.settings

import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.usecase.CleanupResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsTextTest {
    @Test
    fun `sizes read like the phone's storage screen`() {
        assertEquals("0 MB", storageSize(0))
        assertEquals("<1 MB", storageSize(800_000))
        assertEquals("45 MB", storageSize(45_600_000))
        assertEquals("1.2 GB", storageSize(1_240_000_000))
    }

    @Test
    fun `the cleanup line says what happened`() {
        assertEquals("Cleaning up…", cleanupMessage(KeepFullRecordings.ONE_DAY, cleaning = true, result = null))
        assertNull(cleanupMessage(KeepFullRecordings.THREE_DAYS, cleaning = false, result = null))
        assertEquals("Nothing to clean up right now.", cleanupMessage(KeepFullRecordings.THREE_DAYS, false, CleanupResult.NOTHING))
        assertEquals("Removed 1 full video · 92 MB freed", cleanupMessage(KeepFullRecordings.ONE_DAY, false, CleanupResult(1, 92_000_000)))
        assertEquals("Removed 3 full videos · 1.4 GB freed", cleanupMessage(KeepFullRecordings.ONE_DAY, false, CleanupResult(3, 1_400_000_000)))
        assertEquals("Full videos are kept forever, so nothing is removed.", cleanupMessage(KeepFullRecordings.FOREVER, false, null))
    }

    @Test
    fun `old sessions without a time-lapse are pointed out`() {
        assertNull(waitingMessage(0))
        assertEquals("1 older session keeps its full video until its time-lapse is made: open it in Studio once.", waitingMessage(1))
    }

    @Test
    fun `weekly streak choices`() {
        assertEquals(listOf("1 day", "2 days", "3 days", "4 days", "5 days", "6 days"), WEEKLY_TARGET_CHOICES.map(::weeklyTargetLabel))
    }

    @Test
    fun `crash reports note only when the build can't send them`() {
        assertNull(crashReportsNote(available = true))
        assertEquals("This build never sends crash reports.", crashReportsNote(available = false))
    }

    @Test
    fun `storage tube share`() {
        org.junit.Assert.assertEquals(0f, storageShare(null), 0f)
        org.junit.Assert.assertEquals(0.25f, storageShare(com.ayan.keepup.domain.model.StorageUsage(100, 100, 50, 750)), 0.0001f)
        org.junit.Assert.assertEquals(0f, storageShare(com.ayan.keepup.domain.model.StorageUsage(0, 0, 0, 0)), 0f)
    }
}
