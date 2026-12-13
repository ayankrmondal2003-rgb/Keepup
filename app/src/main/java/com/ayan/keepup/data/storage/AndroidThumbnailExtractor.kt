package com.ayan.keepup.data.storage

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import com.ayan.keepup.domain.repository.ThumbnailExtractor
import java.io.File
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Grabs one frame with Android's built-in [MediaMetadataRetriever] and saves it as a
 * small JPEG. The retriever turns the frame the right way up itself (our segments are
 * stored landscape with a "rotate 90°" tag).
 */
class AndroidThumbnailExtractor @Inject constructor() : ThumbnailExtractor {

    override fun extract(videoPath: String, timeMs: Long, outPath: String): Boolean {
        val retriever = MediaMetadataRetriever()
        val tmp = File("$outPath.tmp")
        return try {
            retriever.setDataSource(videoPath)
            // CLOSEST_SYNC = the nearest keyframe: much faster than an exact frame, and
            // for a desk a second either way looks the same.
            val frame = retriever.getFrameAtTime(timeMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return false
            val small = scaleDown(frame)
            File(outPath).parentFile?.mkdirs()
            // Write to a temporary file, then rename: a crash never leaves half a JPEG.
            tmp.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            if (small !== frame) small.recycle()
            frame.recycle()
            tmp.renameTo(File(outPath))
        } catch (e: Exception) {
            // setDataSource/getFrameAtTime throw for broken files.
            Log.w(TAG, "No thumbnail from $videoPath", e)
            false
        } finally {
            tmp.delete()
            retriever.release()
        }
    }

    /** Longest side at most [MAX_SIDE_PX]: enough for the Recap polaroid, small on disk. */
    private fun scaleDown(frame: Bitmap): Bitmap {
        val longest = max(frame.width, frame.height)
        if (longest <= MAX_SIDE_PX) return frame
        val scale = MAX_SIDE_PX.toFloat() / longest
        return Bitmap.createScaledBitmap(frame, (frame.width * scale).roundToInt(), (frame.height * scale).roundToInt(), true)
    }

    private companion object {
        const val TAG = "KeepupThumbnail"
        const val MAX_SIDE_PX = 720
        const val JPEG_QUALITY = 85
    }
}
