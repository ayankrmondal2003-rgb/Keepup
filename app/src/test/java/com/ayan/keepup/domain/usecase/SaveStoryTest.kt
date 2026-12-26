package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.StoryFormat
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.Gallery
import com.ayan.keepup.domain.repository.StoryMade
import com.ayan.keepup.domain.repository.StoryMaker
import com.ayan.keepup.testing.FakeRecordingFiles
import com.ayan.keepup.testing.SilentLogger
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveStoryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val start = LocalDateTime.of(2026, 12, 12, 14, 10).atZone(zone).toInstant().toEpochMilli()

    private class FakeMaker : StoryMaker {
        val made = mutableListOf<String>()
        var failWith: Exception? = null
        var fellBack = false
        override suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit): StoryMade {
            failWith?.let { throw it }
            onProgress(1f)
            made += outPath
            return StoryMade(fellBackTo720 = fellBack)
        }
    }

    private class FakeGallery : Gallery {
        var permissionMissing = false
        val saved = mutableListOf<Pair<String, String>>()
        override fun needsPermission() = permissionMissing
        override suspend fun saveVideo(path: String, fileName: String): String {
            saved += path to fileName
            return "Movies/Stoic"
        }
        override suspend fun saveImage(path: String, fileName: String): String {
            saved += path to fileName
            return "Pictures/Stoic"
        }
    }

    private val maker = FakeMaker()
    private val gallery = FakeGallery()
    private val files = FakeRecordingFiles()
    private val save = SaveStory(maker, gallery, files, SilentLogger)

    private val request = StoryRequest(
        sessionId = 7, timelapsePath = "/timelapses/session_7.mp4", format = StoryFormat.Video(VideoTemplate.Halo),
        content = TemplateContent("Evening study", "Study", "24 May", "2h 00m", "02:00:00", "02", "00", pauses = 2, breakMinutes = 8),
        sessionStartMillis = start,
    )

    @Test
    fun `the story is made in the cache, saved to the gallery by date, then the temp file goes`() = runTest {
        val outcome = save(request, zone)

        assertEquals(SaveOutcome.Saved("Movies/Stoic"), outcome)
        assertEquals(listOf("/cache/stories/session_7.mp4"), maker.made)
        assertEquals(listOf("/cache/stories/session_7.mp4" to "stoic_20261212_1410.mp4"), gallery.saved)
        assertEquals(listOf("/cache/stories/session_7.mp4"), files.deletedFiles)
    }

    @Test
    fun `a 1080p video made in 720p on this phone is saved and says so`() = runTest {
        maker.fellBack = true

        assertEquals(SaveOutcome.Saved("Movies/Stoic", in720 = true), save(request, zone))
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

    @Test
    fun `a photo post is made as a PNG and saved to Pictures`() = runTest {
        val outcome = save(request.copy(format = StoryFormat.Post(PostTemplate.Dial)), zone)

        assertEquals(SaveOutcome.Saved("Pictures/Stoic"), outcome)
        assertEquals(listOf("/cache/stories/session_7.png" to "stoic_20261212_1410.png"), gallery.saved)
        assertEquals(listOf("/cache/stories/session_7.png"), files.deletedFiles)
    }
}
