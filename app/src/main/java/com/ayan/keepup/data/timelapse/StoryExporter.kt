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
import com.ayan.keepup.domain.model.VideoQuality
import com.ayan.keepup.domain.model.VideoTemplate
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * Makes the shareable video from a finished time-lapse: the time-lapse fills a 720×1280
 * (9:16) frame (1080×1920 for a 1080p time-lapse) and the chosen template ([TemplatePainter]) is laid over it. The time-lapse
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
        /** 720p (every 720p time-lapse, exactly as before) or 1080p. */
        quality: VideoQuality = VideoQuality.HD,
        onProgress: (Float) -> Unit = {},
    ): ExportResult {
        val (width, height) = TimelapseRenderer.sizeFor(quality)
        val overlay = BitmapOverlay.createStaticBitmapOverlay(overlayBitmap(context, template, content, quality))
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(timelapsePath))))
            .setRemoveAudio(true)
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(
                        Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                        OverlayEffect(listOf(overlay)),
                    ),
                ),
            )
            .build()
        return exporter.export(listOf(item), outPath, TimelapseRenderer.bitrateFor(quality), onProgress)
    }

    companion object {
        const val WIDTH = 720
        const val HEIGHT = 1280

        /** The template alone (transparent where the video shows), 720×1280 (or 1080×1920). */
        fun overlayBitmap(
            context: Context,
            template: VideoTemplate,
            content: TemplateContent,
            quality: VideoQuality = VideoQuality.HD,
        ): Bitmap {
            val (width, height) = TimelapseRenderer.sizeFor(quality)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            TemplatePainter(context).draw(Canvas(bitmap), template, content, width.toFloat())
            return bitmap
        }
    }
}
