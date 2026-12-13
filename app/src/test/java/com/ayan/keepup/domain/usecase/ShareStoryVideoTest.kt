package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.RecapFrame
import com.ayan.keepup.domain.model.RecapStyle
import com.ayan.keepup.domain.model.StoryRequest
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

class ShareStoryVideoTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val start = LocalDateTime.of(2026, 12, 12, 14, 10).atZone(zone).toInstant().toEpochMilli()
    private val now = start + 3 * 60 * 60 * 1_000L

    private class FakeMaker : StoryMaker {
        val made = mutableListOf<String>()
        var failWith: Exception? = null
        override suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit) {
            failWith?.let { throw it }
            made += outPath
        }
    }

    private val maker = FakeMaker()
    private val files = FakeRecordingFiles()
    private val share = ShareStoryVideo(maker, files, FakeTimeSource(wallClockMs = now), SilentLogger)

    private val request = StoryRequest(
        sessionId = 7, timelapsePath = "/timelapses/session_7.mp4", dateLine = "", title = "A lovely two hours",
        titleAccent = "lovely", statsLine = "", caption = "", style = RecapStyle.Journal, frame = RecapFrame.White,
        minimalText = "", journalText = "", clockTextAt = { "" }, sessionStartMillis = start,
    )

    @Test
    fun `the shared video is made with a readable name and is not deleted straight away`() = runTest {
        val outcome = share(request, zone)

        assertEquals(ShareOutcome.Ready("/cache/shared/keepup_20261212_1410.mp4"), outcome)
        assertEquals(listOf("/cache/shared/keepup_20261212_1410.mp4"), maker.made)
        assertTrue(files.deletedFiles.isEmpty()) // the receiving app still has to read it
    }

    @Test
    fun `each share first clears shared videos older than an hour`() = runTest {
        share(request, zone)

        assertEquals(listOf(now - ShareStoryVideo.KEEP_SHARED_MS), files.sharedCleanups)
    }

    @Test
    fun `a failed export deletes its half-made file`() = runTest {
        maker.failWith = IllegalStateException("encoder broke")

        assertEquals(ShareOutcome.Failed, share(request, zone))
        assertEquals(listOf("/cache/shared/keepup_20261212_1410.mp4"), files.deletedFiles)
    }
}
