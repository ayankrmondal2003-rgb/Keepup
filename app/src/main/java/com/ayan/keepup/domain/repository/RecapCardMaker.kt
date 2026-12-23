package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.RecapCard

/** Draws a recap story card (Phase 4 T9) into a 1080×1920 PNG at [outPath]. */
interface RecapCardMaker {
    suspend fun make(card: RecapCard, outPath: String)
}
