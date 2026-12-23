package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.StickerRequest

/** Draws a sticker into a PNG, or over the user's photo (PNG) or video (MP4), at [outPath]. */
interface StickerMaker {
    suspend fun make(request: StickerRequest, outPath: String, onProgress: (Float) -> Unit)
}
