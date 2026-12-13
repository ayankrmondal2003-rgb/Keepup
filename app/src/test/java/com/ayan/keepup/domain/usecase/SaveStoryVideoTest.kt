package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.RecapFrame
import com.ayan.keepup.domain.model.RecapStyle
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.Gallery
import com.ayan.keepup.domain.repository.StoryMaker
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.SilentLogger
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveStoryVideoTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val start = LocalDateTime.of(2026, 12, 12, 14, 10).atZone(zone).toInstant().toEpochMilli()

    private class FakeMaker : StoryMaker {
        val made = mutableListOf<String>()
        var failWith: Exception? = null
        override suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit) {
            failWith?.let { throw it }
            onProgress(1f)
            made += outPath
        }
    }

    private class FakeGallery : Gallery {
        var permissionMissing = false
        val saved = mutableListOf<Pair<String, String>>()
        override fun needsPermission() = permissionMissing
        override suspend fun saveVideo(path: String, fileName: String): String {
            saved += path to fileName
            return "Movies/Keepup"
        }
    }

    private val maker = FakeMaker()
    private val gallery = FakeGallery()
    private val files = FakeRecordingFiles()
    private val save = SaveStoryVideo(maker, gallery, files, SilentLogger)

    private val request = StoryRequest(
        sessionId = 7, timelapsePath = "/timelapses/session_7.mp4", dateLine = "", title = "A lovely two hours",
        titleAccent = "lovely", statsLine = "", caption = "", style = RecapStyle.Journal, frame = RecapFrame.White,
        minimalText = "", journalText = "", clockTextAt = { "" }, sessionStartMillis = start,
    )

    @Test
    fun `the story is made in the cache, saved to the gallery by date, then the temp file goes`() = runTest {
        val outcome = save(request, zone)

        assertEquals(SaveOutcome.Saved("Movies/Keepup"), outcome)
        assertEquals(listOf("/cache/stories/session_7.mp4"), maker.made)
        assertEquals(listOf("/cache/stories/session_7.mp4" to "keepup_20261212_1410.mp4"), gallery.saved)
        assertEquals(listOf("/cache/stories/session_7.mp4"), files.deletedFiles)
    }

    @Test
    fun `without the storage permission nothing is made yet`() = runTest {
        gallery.permissionMissing = true

        assertEquals(SaveOutcome.NeedsPermission, save(request, zone))
        assertTrue(maker.made.isEmpty())
    }

    @Test
    fun `a failed export saves nothing and still cleans up`() = runTest {
        maker.failWith = IllegalStateException("encoder broke")

        assertEquals(SaveOutcome.Failed, save(request, zone))
        assertTrue(gallery.saved.isEmpty())
        assertEquals(listOf("/cache/stories/session_7.mp4"), files.deletedFiles)
    }
}
