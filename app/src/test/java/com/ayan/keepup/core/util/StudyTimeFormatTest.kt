package com.ayan.keepup.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class StudyTimeFormatTest {
    @Test
    fun `study time reads like the mockups`() {
        assertEquals("0m", formatStudyTime(0))
        assertEquals("1s", formatStudyTime(1))
        assertEquals("39s", formatStudyTime(39))
        assertEquals("59s", formatStudyTime(59))
        assertEquals("1m", formatStudyTime(60))
        assertEquals("1m", formatStudyTime(119))
        assertEquals("57m", formatStudyTime(57 * 60 + 30))
        assertEquals("1h 25m", formatStudyTime(85 * 60))
        assertEquals("2h 05m", formatStudyTime(125 * 60))
        assertEquals("4h 32m", formatStudyTime(272 * 60))
        assertEquals("12h 00m", formatStudyTime(12 * 3600))
        assertEquals("0m", formatStudyTime(-5))
    }

    @Test
    fun `goals drop zero minutes`() {
        assertEquals("6h", formatGoal(360))
        assertEquals("5h 30m", formatGoal(330))
        assertEquals("45m", formatGoal(45))
    }
}
