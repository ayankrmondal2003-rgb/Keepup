package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.StoryRequest

/** Renders the story video (implemented with Media3 in `data`). Throws if it fails. */
interface StoryMaker {
    suspend fun make(request: StoryRequest, outPath: String, onProgress: (Float) -> Unit)
}
