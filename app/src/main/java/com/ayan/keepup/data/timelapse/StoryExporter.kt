package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportResult
import com.ayan.keepup.domain.model.RecapStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Makes the shareable story video from a finished time-lapse: the time-lapse plays inside
 * the polaroid of the card [StoryCardPainter] draws (720×1280, portrait). The time-lapse
 * file is only read.
 *
 * How, with Media3 effects on each frame:
 * 1. [Presentation] crops the video to the photo's shape and size;
 * 2. [PlaceInCard] puts that into a 720×1280 frame, at the photo's place and tilt;
 * 3. an [OverlayEffect] lays the card over it; the card has a see-through hole where the
 *    photo is. For the Clock style the card changes when the time shown changes.
 */
@OptIn(UnstableApi::class)
class StoryExporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val exporter: TransformerExporter,
) {
    /**
     * @param clockTextAt for the Clock style: the time of day to show at a position (ms) of
     *   the time-lapse, e.g. "3:52 pm". Ignored for the other styles.
     */
    suspend fun export(
        timelapsePath: String,
        content: StoryCardPainter.Content,
        clockTextAt: (positionMs: Long) -> String,
        outPath: String,
        onProgress: (Float) -> Unit = {},
    ): ExportResult {
        val painter = StoryCardPainter(context)
        val g = painter.geometry(content)
        val card = Bitmap.createBitmap(StoryCardPainter.WIDTH.toInt(), StoryCardPainter.HEIGHT.toInt(), Bitmap.Config.ARGB_8888)
        painter.drawCard(Canvas(card), content, g)
        val overlay = if (content.style == RecapStyle.Clock) ClockCard(painter, g, card, clockTextAt) else BitmapOverlay.createStaticBitmapOverlay(card)

        // The video area: the photo plus a 1 px bleed under the paper (even sizes for the encoder).
        val videoW = even(g.videoRect.width())
        val videoH = even(g.videoRect.height())
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(timelapsePath))))
            .setRemoveAudio(true)
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(
                        Presentation.createForWidthAndHeight(videoW, videoH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                        PlaceInCard(g, videoW, videoH),
                        OverlayEffect(listOf(overlay)),
                    ),
                ),
            )
            .build()
        return exporter.export(listOf(item), outPath, TimelapseRenderer.OUTPUT_BITRATE, onProgress)
    }

    /**
     * Turns the photo-sized video into a full 720×1280 frame with the video where the photo
     * is, tilted like the polaroid; the rest is left empty (the card covers it).
     * Media3 works in "normalised" coordinates (−1..1 across the frame, y pointing up), so the
     * matrix converts to pixels, turns and moves there, and converts back.
     */
    private class PlaceInCard(g: StoryCardPainter.Geometry, private val videoW: Int, private val videoH: Int) : MatrixTransformation {
        private val matrix = Matrix().apply {
            val halfW = StoryCardPainter.WIDTH / 2
            val halfH = StoryCardPainter.HEIGHT / 2
            setScale(videoW / 2f, videoH / 2f) // −1..1 → pixels, centred on the photo
            postTranslate(g.videoRect.centerX() - g.pivotX, -(g.videoRect.centerY() - g.pivotY)) // relative to the turn's centre (y up)
            postRotate(-StoryCardPainter.ROTATION) // the card turns clockwise on screen; y is up here
            postTranslate(g.pivotX - halfW, -(g.pivotY - halfH)) // relative to the frame's centre
            postScale(1 / halfW, 1 / halfH) // pixels → −1..1
        }

        override fun configure(inputWidth: Int, inputHeight: Int): Size =
            Size(StoryCardPainter.WIDTH.toInt(), StoryCardPainter.HEIGHT.toInt())

        override fun getMatrix(presentationTimeUs: Long): Matrix = matrix
    }

    /**
     * The card plus the Clock pill. A new bitmap is handed over only when the text changes
     * (about once a second of video), alternating between two so Media3 sees the change.
     */
    private class ClockCard(
        private val painter: StoryCardPainter,
        private val g: StoryCardPainter.Geometry,
        private val card: Bitmap,
        private val clockTextAt: (Long) -> String,
    ) : BitmapOverlay() {
        private val buffers = arrayOf(card.copy(Bitmap.Config.ARGB_8888, true), card.copy(Bitmap.Config.ARGB_8888, true))
        private var current = 0
        private var shown: String? = null

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            val text = clockTextAt(presentationTimeUs / 1000)
            if (text != shown) {
                current = 1 - current
                val canvas = Canvas(buffers[current])
                canvas.drawBitmap(card, 0f, 0f, PAINT_SRC)
                painter.drawClock(canvas, g, text)
                shown = text
            }
            return buffers[current]
        }

        private companion object {
            // Replace (not blend), so the photo hole stays see-through.
            val PAINT_SRC = android.graphics.Paint().apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC) }
        }
    }

    private fun even(px: Float): Int = (px.roundToInt() / 2) * 2
}
