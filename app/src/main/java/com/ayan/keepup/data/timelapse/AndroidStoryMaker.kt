package com.ayan.keepup.data.timelapse

import androidx.compose.ui.graphics.toArgb
import com.ayan.keepup.core.designsystem.theme.paperColor
import com.ayan.keepup.core.designsystem.theme.tapeColor
import com.ayan.keepup.domain.model.StoryRequest
import com.ayan.keepup.domain.repository.StoryMaker
import java.io.File
import javax.inject.Inject

/** [StoryMaker] with [StoryExporter]: turns the request into the card's texts and colours. */
class AndroidStoryMaker @Inject constructor(private val exporter: StoryExporter) : StoryMaker {
    override suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit) {
        File(outPath).delete()
        val content = StoryCardPainter.Content(
            dateLine = request.dateLine,
            title = request.title,
            titleAccent = request.titleAccent,
            statsLine = request.statsLine,
            caption = request.caption,
            paperColor = request.frame.paperColor().toArgb(),
            tapeColor = request.frame.tapeColor().toArgb(),
            style = request.style,
            minimalText = request.minimalText,
            journalText = request.journalText,
        )
        exporter.export(request.timelapsePath, content, request.clockTextAt, outPath, onProgress)
        check(File(outPath).length() > 0) { "the story video came out empty" }
    }
}
