package com.ayan.keepup.feature.ranks

import com.ayan.keepup.core.designsystem.theme.DarkColorSet
import com.ayan.keepup.core.designsystem.component.stoic.PODIUM_LOWEST
import com.ayan.keepup.core.designsystem.component.stoic.PODIUM_TALLEST
import com.ayan.keepup.core.designsystem.component.stoic.avatarColors
import com.ayan.keepup.core.designsystem.component.stoic.podiumBlockHeight
import com.ayan.keepup.domain.usecase.LeaderRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** M3: the podium rule, its block heights, the board's texts and the picture colours. */
class RanksBoardTest {
    private fun row(rank: Int, seconds: Long, isMe: Boolean = false) = LeaderRow(rank, "u$rank", "Ana$rank", seconds, isMe)

    @Test
    fun `the podium needs three members with focus this week`() {
        assertFalse(showsPodium(emptyList()))
        assertFalse(showsPodium(listOf(row(1, 3_600))))
        assertFalse(showsPodium(listOf(row(1, 3_600), row(2, 1_200))))
        // A third member with under a minute ("0m") doesn't count yet.
        assertFalse(showsPodium(listOf(row(1, 3_600), row(2, 1_200), row(3, 30))))
        assertTrue(showsPodium(listOf(row(1, 3_600), row(2, 1_200), row(3, 60))))
        assertTrue(showsPodium(listOf(row(1, 3_600), row(2, 1_200), row(3, 600), row(4, 0), row(5, 0))))
    }

    @Test
    fun `blocks are their share of first place, never under 96`() {
        // The drawing: 31h 20m first = 159, 26h 35m = 135, 24h 05m = 122.
        assertEquals(159f, podiumBlockHeight(112_800, 112_800), 0.01f)
        assertEquals(135f, podiumBlockHeight(95_700, 112_800), 0.5f)
        assertEquals(122f, podiumBlockHeight(86_700, 112_800), 0.5f)
        assertEquals(PODIUM_LOWEST, podiumBlockHeight(1_000, 112_800), 0f)
        assertEquals(PODIUM_LOWEST, podiumBlockHeight(0, 0), 0f)
        assertEquals(PODIUM_TALLEST, podiumBlockHeight(200_000, 112_800), 0f)
    }

    @Test
    fun `board texts`() {
        assertEquals("6 members · Dec 21–27", groupLine(6, "Dec 21–27"))
        assertEquals("1 member", groupLine(1, ""))
        assertEquals("Ana4, 19h 40m this week. Place 4. Cheer or nudge", boardRowDescription(row(4, 70_800)))
        assertEquals("You, 2h 00m this week. Place 5", boardRowDescription(row(5, 7_200, isMe = true)))
        assertEquals("Ana1, first place, 31h 20m this week", podiumDescription(row(1, 112_800)))
        assertEquals("You, second place, 26h 35m this week", podiumDescription(row(2, 95_700, isMe = true)))
        assertEquals("87 percent of the group goal", goalPercentText(440_700, 504_000))
        assertEquals("No group goal", goalPercentText(100, 0))
    }

    @Test
    fun `pictures keep their colours, yours are always pale to sage`() {
        assertEquals(DarkColorSet.AvatarYou, avatarColors("any", isMe = true))
        val first = avatarColors("p1", isMe = false)
        assertEquals(first, avatarColors("p1", isMe = false))
        assertTrue(first in DarkColorSet.AvatarOthers)
        // Several IDs spread over more than one pair.
        assertTrue((1..20).map { avatarColors("member$it", isMe = false) }.toSet().size > 1)
    }
}
