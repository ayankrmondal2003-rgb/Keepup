package com.ayan.keepup.core.designsystem.component

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A session's thumbnail (a JPEG file), cropped to fill [modifier]. Shows the usual
 * [PhotoPlaceholder] while the file loads, or when there is none yet ([path] null).
 */
@Composable
fun SessionPhoto(
    path: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    placeholderLabel: String? = null,
    /** False: nothing is drawn until the thumbnail is loaded (the caller's background shows). */
    showPlaceholder: Boolean = true,
    /** Which part stays in view when the photo is cropped (the Latest card shows a little below the middle). */
    alignment: Alignment = Alignment.Center,
    /** Drawn through this filter (Creating dims the part not made yet). */
    colorFilter: ColorFilter? = null,
) {
    // Keyed on [path]: when the same slot shows another session (a list item moved), the old
    // picture must not stay. The cached copy shows at once, then the file is checked (a deleted
    // session's id, and so its file name, can be reused by a new session).
    val image by produceState(initialValue = path?.let(ThumbnailCache::get), path) {
        value = path?.let(ThumbnailCache::get)
        if (path != null) value = withContext(Dispatchers.IO) { ThumbnailCache.fresh(path) }
    }
    val loaded = image
    if (loaded == null) {
        if (showPlaceholder) PhotoPlaceholder(modifier, placeholderLabel)
    } else {
        Image(loaded, contentDescription, modifier, alignment = alignment, contentScale = ContentScale.Crop, colorFilter = colorFilter)
    }
}

/**
 * Decoded thumbnails kept in memory (about 8 MB), so going back to Home doesn't flash
 * the placeholder. A thumbnail file is written once and never changes, so the path is the key.
 */
/** Light-green box shown while there is no photo (optionally with a label). */
@Composable
fun PhotoPlaceholder(modifier: Modifier = Modifier, label: String? = null) {
    Box(modifier.background(StoicColors.TintStage), contentAlignment = Alignment.Center) {
        if (label != null) Text(label, style = StoicType.Body, color = StoicColors.Muted)
    }
}

private object ThumbnailCache {
    private class Entry(val bitmap: ImageBitmap, val modifiedAt: Long)

    private val cache = object : LruCache<String, Entry>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Entry) = value.bitmap.width * value.bitmap.height * 4
    }

    /** The cached picture for [path], possibly out of date (see [fresh]). */
    fun get(path: String): ImageBitmap? = cache.get(path)?.bitmap

    /** The picture as the file is now: the cached one if the file hasn't changed, else decoded again. Call off the main thread. */
    fun fresh(path: String): ImageBitmap? {
        val file = File(path)
        if (!file.exists()) {
            cache.remove(path)
            return null
        }
        val modifiedAt = file.lastModified()
        cache.get(path)?.takeIf { it.modifiedAt == modifiedAt }?.let { return it.bitmap }
        // prepareToDraw: Android copies the picture to the graphics memory now, in the background, not in
        // the frame that first shows it (a page built ahead of time is first drawn during a tab change).
        return BitmapFactory.decodeFile(path)?.also { it.prepareToDraw() }?.asImageBitmap()?.also { cache.put(path, Entry(it, modifiedAt)) }
    }
}
