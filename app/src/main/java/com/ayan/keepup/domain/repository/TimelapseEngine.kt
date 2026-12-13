package com.ayan.keepup.domain.repository

/** Turns a session's video files into a short time-lapse MP4 (implemented with Media3 in `data`). */
interface TimelapseEngine {
    /**
     * Makes [outPath] from [videoPaths] (played in this order) so it lasts at most
     * [targetSeconds]. Reports progress 0..1. Throws if it fails; [outPath] is then left
     * as it was, and the source files are never changed.
     */
    suspend fun render(videoPaths: List<String>, targetSeconds: Int, outPath: String, onProgress: (Float) -> Unit)
}
