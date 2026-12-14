package com.ayan.keepup.core.util

import com.ayan.keepup.domain.model.AmbientSound

/**
 * Plays one background sound on a quiet loop. Behind an interface so the recording
 * screen's "when to play" logic can be tested without a real player.
 */
interface AmbientPlayer {
    /** Plays [sound] (or keeps playing it); [AmbientSound.Silence] stops. */
    fun play(sound: AmbientSound)

    /** Stops for now; [play] carries on later. */
    fun pause()

    /** Lets go of the player (when the recording screen closes). */
    fun release()
}
