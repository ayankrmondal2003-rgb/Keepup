package com.ayan.keepup.feature.record

import com.ayan.keepup.data.camera.CameraLenses
import com.ayan.keepup.domain.model.VideoQuality
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoQualityTest {
    private val both = CameraLenses(hasFront = true, hasBack = true, frontFhd = false, backFhd = true)

    @Test
    fun `1080p is used only where the picked camera can record it`() {
        assertEquals(VideoQuality.FHD, qualityInUse(VideoQuality.FHD, both, front = false))
        assertEquals(VideoQuality.HD, qualityInUse(VideoQuality.FHD, both, front = true))
        assertEquals(VideoQuality.HD, qualityInUse(VideoQuality.HD, both, front = false))
        // Cameras not read yet: 720p, as before.
        assertEquals(VideoQuality.HD, qualityInUse(VideoQuality.FHD, null, front = false))
        // Only a front camera: "rear" falls back to it, as bind() does.
        assertEquals(VideoQuality.FHD, qualityInUse(VideoQuality.FHD, CameraLenses(true, false, frontFhd = true), front = false))
    }

    @Test
    fun `the sheet says how much an hour takes, or plainly that this camera can't`() {
        assertEquals("About 1.1 GB an hour. Clear enough for time-lapses and stories.", qualityLine(VideoQualityUi(VideoQuality.HD, true)))
        assertEquals("About 2.4 GB an hour. Sharper time-lapses and videos to share.", qualityLine(VideoQualityUi(VideoQuality.FHD, true)))
        assertEquals(QUALITY_NO_FHD, qualityLine(VideoQualityUi(VideoQuality.FHD, false)))
        // The stored 1080p stays for the other camera, but this one records 720p.
        assertEquals(VideoQuality.HD, VideoQualityUi(VideoQuality.FHD, false).inUse)
    }

    @Test
    fun `1080p needs more free space than 720p`() {
        assertEquals(500L * 1024 * 1024, VideoQuality.HD.minFreeBytesToStart)
        assertEquals(200L * 1024 * 1024, VideoQuality.HD.minFreeBytesToContinue)
        assertEquals(1100L * 1024 * 1024, VideoQuality.FHD.minFreeBytesToStart)
        assertEquals(450L * 1024 * 1024, VideoQuality.FHD.minFreeBytesToContinue)
    }

    @Test
    fun `Start records at the quality on screen, waiting a moment for a re-bind on its way`() = runTest {
        // Already bound as shown: at once.
        assertEquals(VideoQuality.FHD, awaitBoundQuality(VideoQuality.FHD, MutableStateFlow(VideoQuality.FHD), 2_000))
        // Bound at 720p while the 1080p bind comes 600 ms later (seen once on the F62): it waits for it.
        val rebinding = MutableStateFlow<VideoQuality?>(VideoQuality.HD)
        launch { delay(600); rebinding.value = VideoQuality.FHD }
        assertEquals(VideoQuality.FHD, awaitBoundQuality(VideoQuality.FHD, rebinding, 2_000))
        // The right bind never comes: it records at what the camera is set up for.
        assertEquals(VideoQuality.HD, awaitBoundQuality(VideoQuality.FHD, MutableStateFlow(VideoQuality.HD), 2_000))
        // Not bound at all: 720p, as before.
        assertEquals(VideoQuality.HD, awaitBoundQuality(VideoQuality.FHD, MutableStateFlow(null), 2_000))
    }
}
