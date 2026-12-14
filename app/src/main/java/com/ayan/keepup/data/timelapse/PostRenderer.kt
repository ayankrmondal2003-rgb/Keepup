package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.TemplateContent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Makes the 4:5 photo post (Figma "03b"): the middle frame of the time-lapse fills a
 * 1080×1350 PNG (Instagram's portrait size), with the post template on top.
 */
class PostRenderer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    /**
     * The post's photo: the time-lapse's middle frame at full size (720×1280, or 1280×720
     * for a sideways recording). Null if the file can't be read. Slow-ish (a video decode):
     * call it off the main thread.
     */
    fun photo(timelapsePath: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(timelapsePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            // OPTION_CLOSEST decodes up to the exact frame (time-lapses are short, so it's quick).
            retriever.getFrameAtTime(durationMs * 1000 / 2, MediaMetadataRetriever.OPTION_CLOSEST)
        } catch (e: RuntimeException) {
            null // unreadable file
        } finally {
            retriever.release()
        }
    }

    /** Writes the post as a PNG to [outPath]. */
    suspend fun render(timelapsePath: String, template: PostTemplate, content: TemplateContent, outPath: String) =
        withContext(Dispatchers.Default) {
            val photo = checkNotNull(photo(timelapsePath)) { "couldn't read a frame of the time-lapse" }
            val post = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(post)
            drawCropped(canvas, photo, WIDTH.toFloat(), HEIGHT.toFloat())
            TemplatePainter(context).drawPost(canvas, template, content, WIDTH.toFloat())
            File(outPath).outputStream().use { check(post.compress(Bitmap.CompressFormat.PNG, 100, it)) { "PNG encoding failed" } }
            post.recycle()
            photo.recycle()
        }

    companion object {
        const val WIDTH = 1080
        const val HEIGHT = 1350

        /** Draws [photo] to fill [width]×[height], cropping what sticks out (keeps the middle). */
        fun drawCropped(canvas: Canvas, photo: Bitmap, width: Float, height: Float) {
            val scale = maxOf(width / photo.width, height / photo.height)
            val w = photo.width * scale
            val h = photo.height * scale
            canvas.drawBitmap(photo, null, RectF((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }
}
