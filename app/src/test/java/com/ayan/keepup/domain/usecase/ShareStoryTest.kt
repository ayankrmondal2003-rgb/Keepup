package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.StoryFormat
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.StoryMade
import com.ayan.keepup.domain.repository.StoryMaker
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.FakeTimeSource
import com.ayan.keepup.testing.SilentLogger
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareStoryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val start = LocalDateTime.of(2026, 12, 12, 14, 10).atZone(zone).toInstant().toEpochMilli()
    private val now = start + 3 * 60 * 60 * 1_000L

    private class FakeMaker : StoryMaker {
        val made = mutableListOf<String>()
        var failWith: Exception? = null
        var fellBack = false
        override suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit): StoryMade {
            failWith?.let { throw it }
            made += outPath
            return StoryMade(fellBackTo720 = fellBack)
        }
    }

    private val maker = FakeMaker()
    private val files = FakeRecordingFiles()
    private val share = ShareStory(maker, files, FakeTimeSource(wallClockMs = now), SilentLogger)

    private val request = StoryRequest(
        sessionId = 7, timelapsePath = "/timelapses/session_7.mp4", format = StoryFormat.Video(VideoTemplate.Halo),
        content = TemplateContent("Evening study", "Study", "24 May", "2h 00m", "02:00:00", "02", "00", pauses = 2, breakMinutes = 8),
        sessionStartMillis = start,
    )

    @Test
    fun `a 1080p video made in 720p on this phone is still shared and says so`() = runTest {
        maker.fellBack = true

        assertEquals(ShareOutcome.Ready("/cache/shared/stoic_20261212_1410.mp4", in720 = true), share(request, zone))
    }

    @Test
    fun `the shared video is made with a readable name and is not deleted straight away`() = runTest {
        val outcome = share(request, zone)

        assertEquals(ShareOutcome.Ready("/cache/shared/stoic_20261212_1410.mp4"), outcome)
        assertEquals(listOf("/cache/shared/stoic_20261212_1410.mp4"), maker.made)
        assertTrue(files.deletedFiles.isEmpty()) // the receiving app still has to read it
    }

    @Test
    fun `each share first clears shared videos older than an hour`() = runTest {
        share(request, zone)

        assertEquals(listOf(now - ShareStory.KEEP_SHARED_MS), files.sharedCleanups)
    }

    @Test
    fun `a failed export deletes its half-made file`() = runTest {
        maker.failWith = IllegalStateException("encoder broke")

        assertEquals(ShareOutcome.Failed, share(request, zone))
        assertEquals(listOf("/cache/shared/stoic_20261212_1410.mp4"), files.deletedFiles)
    }
}
