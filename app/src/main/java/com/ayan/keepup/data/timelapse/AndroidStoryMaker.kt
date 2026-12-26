package com.ayan.keepup.data.timelapse

import com.ayan.keepup.domain.model.StoryFormat
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.StoryMade
import com.ayan.keepup.domain.repository.StoryMaker
import android.util.Log
import com.ayan.keepup.domain.model.VideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * [StoryMaker]: the video with [StoryExporter], the photo post with [PostRenderer]. The video
 * follows the time-lapse's quality: 1080×1920 from a 1080p time-lapse, else 720×1280 as always;
 * if 1080p fails on this phone it is made in 720p instead.
 */
class AndroidStoryMaker @Inject constructor(
    private val exporter: StoryExporter,
    private val posts: PostRenderer,
) : StoryMaker {
    override suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit): StoryMade {
        File(outPath).delete()
        var fellBack = false
        when (val format = request.format) {
            is StoryFormat.Video -> {
                val quality = withContext(Dispatchers.IO) { TimelapseRenderer.qualityOf(request.timelapsePath) }
                try {
                    exporter.export(request.timelapsePath, format.template, request.content, outPath, quality, onProgress)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (quality == VideoQuality.HD) throw e
                    Log.w(TAG, "1080p video failed, making it in 720p", e)
                    File(outPath).delete()
                    exporter.export(request.timelapsePath, format.template, request.content, outPath, VideoQuality.HD, onProgress)
                    fellBack = true
                }
            }
            is StoryFormat.Post -> {
                posts.render(request.timelapsePath, format.template, request.content, outPath)
                onProgress(1f)
            }
        }
        check(File(outPath).length() > 0) { "the ${request.format.extension} came out empty" }
        return StoryMade(fellBack)
    }

    private companion object {
        const val TAG = "KeepupStory"
    }
}
