package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.StoryRequest

/** Renders the story video (implemented with Media3 in `data`). Throws if it fails. */
interface StoryMaker {
    suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit): StoryMade
}

/**
 * How it went: [fellBackTo720] when a 1080p session's video couldn't be made in 1080p on this
 * phone and was made in 720p instead (720p sessions and photo posts never set it).
 */
data class StoryMade(val fellBackTo720: Boolean = false)
