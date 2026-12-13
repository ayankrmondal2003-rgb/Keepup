package com.ayan.keepup.domain.repository

/** Turns one video frame into a small JPEG (Android's MediaMetadataRetriever in `data`). */
interface ThumbnailExtractor {
    /**
     * Writes the frame at about [timeMs] of [videoPath] to [outPath] as a JPEG.
     * Returns false (and leaves no file behind) if the video has no readable frame.
     * Slow-ish (decodes video): call it off the main thread.
     */
    fun extract(videoPath: String, timeMs: Long, outPath: String): Boolean
}
