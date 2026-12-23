package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri

/**
 * Reads the user's own photo (from the photo picker or the camera) for stickers. Big photos are
 * decoded smaller (at least [maxSide] on the long side is kept) and turned upright from their EXIF
 * orientation, as the camera stores most photos sideways with a "rotate me" note.
 */
object UserMedia {

    fun decodeImage(context: Context, uri: Uri, maxSide: Int = 2160): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // With inJustDecodeBounds decodeStream always returns null; only the sizes in [bounds] are filled in.
        val stream = resolver.openInputStream(uri) ?: return null
        stream.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (longSide <= 0) return null
        var sample = 1
        while (longSide / (sample * 2) >= maxSide) sample *= 2
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null

        val degrees = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
        if (degrees == 0f) return bitmap
        val turned = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
        if (turned !== bitmap) bitmap.recycle()
        return turned
    }

    /** Draws [photo] to fill a [width]×[height] canvas, cropping what sticks out (centre kept). */
    fun drawCropped(canvas: android.graphics.Canvas, photo: Bitmap, width: Int, height: Int) {
        val scale = maxOf(width.toFloat() / photo.width, height.toFloat() / photo.height)
        val w = width / scale
        val h = height / scale
        val left = ((photo.width - w) / 2).toInt()
        val top = ((photo.height - h) / 2).toInt()
        val src = android.graphics.Rect(left, top, (left + w).toInt(), (top + h).toInt())
        canvas.drawBitmap(photo, src, android.graphics.Rect(0, 0, width, height), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    }
}
