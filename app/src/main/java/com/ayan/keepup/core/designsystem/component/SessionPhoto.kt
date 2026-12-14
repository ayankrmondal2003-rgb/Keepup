package com.ayan.keepup.core.designsystem.component

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
) {
    val image by produceState(initialValue = path?.let(ThumbnailCache::get), path) {
        if (path != null && value == null) value = withContext(Dispatchers.IO) { ThumbnailCache.load(path) }
    }
    val loaded = image
    if (loaded == null) {
        if (showPlaceholder) PhotoPlaceholder(modifier, placeholderLabel)
    } else {
        Image(loaded, contentDescription, modifier, contentScale = ContentScale.Crop)
    }
}

/**
 * Decoded thumbnails kept in memory (about 8 MB), so going back to Home doesn't flash
 * the placeholder. A thumbnail file is written once and never changes, so the path is the key.
 */
private object ThumbnailCache {
    private val cache = object : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun get(path: String): ImageBitmap? = cache.get(path)

    fun load(path: String): ImageBitmap? =
        BitmapFactory.decodeFile(path)?.asImageBitmap()?.also { cache.put(path, it) }
}
