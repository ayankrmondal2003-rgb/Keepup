package com.ayan.keepup.data.timelapse

import com.ayan.keepup.domain.model.StoryFormat
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.StoryMaker
import java.io.File
import javax.inject.Inject

/** [StoryMaker]: the video with [StoryExporter], the photo post with [PostRenderer]. */
class AndroidStoryMaker @Inject constructor(
    private val exporter: StoryExporter,
    private val posts: PostRenderer,
) : StoryMaker {
    override suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit) {
        File(outPath).delete()
        when (val format = request.format) {
            is StoryFormat.Video -> exporter.export(request.timelapsePath, format.template, request.content, outPath, onProgress)
            is StoryFormat.Post -> {
                posts.render(request.timelapsePath, format.template, request.content, outPath)
                onProgress(1f)
            }
        }
        check(File(outPath).length() > 0) { "the ${request.format.extension} came out empty" }
    }
}
