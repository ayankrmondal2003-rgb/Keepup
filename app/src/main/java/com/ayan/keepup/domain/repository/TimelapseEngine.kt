package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.VideoQuality

/** Turns a session's video files into a short time-lapse MP4 (implemented with Media3 in `data`). */
interface TimelapseEngine {
    /**
     * Makes [outPath] from [videoPaths] (played in this order) so it lasts at most
     * [targetSeconds]. Reports progress 0..1. Throws if it fails; [outPath] is then left
     * as it was, and the source files are never changed.
     *
     * A 1080p recording gets a 1080p time-lapse when [allowFhd] (else 720p, e.g. to save space);
     * if making it in 1080p fails, it is made again in 720p before giving up.
     */
    suspend fun render(
        videoPaths: List<String>,
        targetSeconds: Int,
        outPath: String,
        allowFhd: Boolean = true,
        onProgress: (Float) -> Unit,
    ): TimelapseMade
}

/** The recordings' quality and the quality the time-lapse was made in. */
data class TimelapseMade(val source: VideoQuality, val made: VideoQuality)
