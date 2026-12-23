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
import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.StickerFrame
import com.ayan.keepup.domain.model.StickerRequest
import com.ayan.keepup.domain.repository.StickerMaker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [StickerMaker] (Phase 4 T2):
 * - no background: the sticker alone on a see-through 1080-wide PNG;
 * - a photo: 1080×1920 (story) or 1080×1350 (post) PNG, the photo filling the frame;
 * - a video: an MP4 like the time-lapse stories (720×1280 or 720×900, the video filling the frame,
 *   the sticker as one still overlay), at most its first minute and without sound.
 * The user's own files are only read.
 */
@OptIn(UnstableApi::class)
class AndroidStickerMaker @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val exporter: TransformerExporter,
) : StickerMaker {
    private val painter by lazy { StickerPainter(context) }

    override suspend fun make(request: StickerRequest, outPath: String, onProgress: (Float) -> Unit) {
        File(outPath).delete()
        when (val background = request.background) {
            StickerBackground.None -> withContext(Dispatchers.Default) {
                val (w, h) = painter.size(request.layout, request.content)
                val bitmap = Bitmap.createBitmap(PNG_WIDTH, (PNG_WIDTH * h / w).toInt(), Bitmap.Config.ARGB_8888)
                painter.draw(Canvas(bitmap), request.layout, request.ink, request.content, PNG_WIDTH.toFloat())
                writePng(bitmap, outPath)
                onProgress(1f)
            }
            is StickerBackground.Image -> withContext(Dispatchers.IO) {
                val photo = checkNotNull(UserMedia.decodeImage(context, Uri.parse(background.uri))) { "the photo can't be read" }
                val (w, h) = photoSize(request.frame)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                UserMedia.drawCropped(canvas, photo, w, h)
                photo.recycle()
                painter.drawPlaced(canvas, request.layout, request.ink, request.content, request.placement, w.toFloat(), h.toFloat())
                writePng(bitmap, outPath)
                onProgress(1f)
            }
            is StickerBackground.Video -> {
                val (w, h) = videoSize(request.frame)
                val overlay = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                painter.drawPlaced(Canvas(overlay), request.layout, request.ink, request.content, request.placement, w.toFloat(), h.toFloat())
                val media = MediaItem.Builder()
                    .setUri(Uri.parse(background.uri))
                    .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(StickerRequest.MAX_VIDEO_MS).build())
                    .build()
                val item = EditedMediaItem.Builder(media)
                    .setRemoveAudio(true)
                    .setEffects(
                        Effects(
                            emptyList(),
                            listOf(
                                Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                                OverlayEffect(listOf(BitmapOverlay.createStaticBitmapOverlay(overlay))),
                            ),
                        ),
                    )
                    .build()
                exporter.export(listOf(item), outPath, TimelapseRenderer.OUTPUT_BITRATE, onProgress)
            }
        }
        check(File(outPath).length() > 0) { "the sticker ${request.extension} came out empty" }
    }

    private fun writePng(bitmap: Bitmap, path: String) {
        File(path).parentFile?.mkdirs()
        FileOutputStream(path).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) { "PNG not written" } }
        bitmap.recycle()
    }

    companion object {
        const val PNG_WIDTH = 1080
        fun photoSize(frame: StickerFrame) = if (frame == StickerFrame.Story) 1080 to 1920 else 1080 to 1350
        fun videoSize(frame: StickerFrame) = if (frame == StickerFrame.Story) 720 to 1280 else 720 to 900
    }
}
