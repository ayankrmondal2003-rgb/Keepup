package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportResult
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.VideoTemplate
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * Makes the shareable video from a finished time-lapse: the time-lapse fills a 720×1280
 * (9:16) frame and the chosen template ([TemplatePainter]) is laid over it. The time-lapse
 * file is only read.
 *
 * Two Media3 effects run on each frame:
 * 1. [Presentation] scales the video to fill 720×1280, cropping what sticks out (a
 *    sideways 1280×720 recording keeps its middle);
 * 2. an [OverlayEffect] lays the template bitmap (texts, gradient, logo) on top. The
 *    template never changes during the video, so one bitmap is drawn once.
 */
@OptIn(UnstableApi::class)
class StoryExporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val exporter: TransformerExporter,
) {
    suspend fun export(
        timelapsePath: String,
        template: VideoTemplate,
        content: TemplateContent,
        outPath: String,
        onProgress: (Float) -> Unit = {},
    ): ExportResult {
        val overlay = BitmapOverlay.createStaticBitmapOverlay(overlayBitmap(context, template, content))
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(timelapsePath))))
            .setRemoveAudio(true)
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(
                        Presentation.createForWidthAndHeight(WIDTH, HEIGHT, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                        OverlayEffect(listOf(overlay)),
                    ),
                ),
            )
            .build()
        return exporter.export(listOf(item), outPath, TimelapseRenderer.OUTPUT_BITRATE, onProgress)
    }

    companion object {
        const val WIDTH = 720
        const val HEIGHT = 1280

        /** The template alone (transparent where the video shows), 720×1280. */
        fun overlayBitmap(context: Context, template: VideoTemplate, content: TemplateContent): Bitmap {
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            TemplatePainter(context).draw(Canvas(bitmap), template, content, WIDTH.toFloat())
            return bitmap
        }
    }
}
