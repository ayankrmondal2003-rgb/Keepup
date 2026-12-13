package com.ayan.keepup.feature.recording

import com.ayan.keepup.core.designsystem.component.DotState.Current
import com.ayan.keepup.core.designsystem.component.DotState.Done
import com.ayan.keepup.core.designsystem.component.DotState.Upcoming
import org.junit.Assert.assertEquals
import org.junit.Test

class GoalDotsTest {
    @Test
    fun `nothing yet means the first quarter is in progress`() {
        assertEquals(listOf(Current, Upcoming, Upcoming, Upcoming), goalDots(0f))
    }

    @Test
    fun `the mockup's second quarter`() {
        // 1h 42m of a 6h goal is 28 %: first quarter done, second in progress.
        assertEquals(listOf(Done, Current, Upcoming, Upcoming), goalDots(102f / 360f))
    }

    @Test
    fun `exactly reaching a quarter fills it`() {
        assertEquals(listOf(Done, Done, Current, Upcoming), goalDots(0.5f))
    }

    @Test
    fun `goal reached or beaten fills every dot`() {
        assertEquals(List(4) { Done }, goalDots(1f))
        assertEquals(List(4) { Done }, goalDots(1.7f))
    }
}
