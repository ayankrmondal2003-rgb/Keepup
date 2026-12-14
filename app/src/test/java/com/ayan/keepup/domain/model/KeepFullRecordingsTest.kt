package com.ayan.keepup.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeepFullRecordingsTest {
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `default keeps full recordings for 3 days`() {
        assertEquals(KeepFullRecordings.THREE_DAYS, UserSettings().keepFullRecordings)
    }

    @Test
    fun `cutoff is that many 24-hour days ago, and never for forever`() {
        val now = 100 * day
        assertEquals(now - day, KeepFullRecordings.ONE_DAY.cutoffMillis(now))
        assertEquals(now - 3 * day, KeepFullRecordings.THREE_DAYS.cutoffMillis(now))
        assertEquals(now - 7 * day, KeepFullRecordings.SEVEN_DAYS.cutoffMillis(now))
        assertNull(KeepFullRecordings.FOREVER.cutoffMillis(now))
    }
}
