package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.ayan.keepup.R
import java.util.concurrent.ConcurrentHashMap

/**
 * Inter at each weight the painters draw with (videos, posts, stickers, recap cards), made once for
 * the whole app.
 *
 * Why: every time `Paint.fontVariationSettings` gets a different value, Android builds a brand-new
 * native typeface, and that memory is not given back. The studio's live preview redraws its
 * template with every video frame and switched weights several times a frame, so Stoic ran out of
 * memory after a few minutes on the studio (found on the F62, Android 13, 26 Dec 2026). Setting a
 * typeface that already exists costs nothing.
 */
internal object InterFaces {
    private val faces = ConcurrentHashMap<Int, Typeface>()

    /** Inter at [weight] (100–900), with the text cut ('opsz' 14) the painters have always used. */
    fun at(context: Context, weight: Int): Typeface = faces.getOrPut(weight) {
        val inter = requireNotNull(ResourcesCompat.getFont(context.applicationContext, R.font.inter))
        // The same call the painters made before, done once: the paint hands back the new typeface.
        Paint().apply {
            typeface = inter
            fontVariationSettings = "'wght' $weight, 'opsz' 14"
        }.typeface
    }
}
