package com.ayan.keepup.domain.model

/** Where a bundled sound comes from (shown in the About screen's credits). */
data class SoundCredit(val title: String, val author: String, val url: String, val licence: String)

/**
 * Background sounds on "Set the mood". They play quietly in a loop while the camera is
 * recording (never during pauses or breaks) and are never recorded: the app has no
 * microphone access.
 *
 * @property label the tile's text on Set the mood.
 * @property pillLabel the pill on the recording screen ("rain sounds"); null = no pill.
 */
enum class AmbientSound(val label: String, val pillLabel: String?, val credit: SoundCredit?) {
    Silence("Silence", null, null),
    Rain(
        "Rain", "rain sounds",
        SoundCredit("Soft Rain Loop", "_lynks", "https://freesound.org/people/_lynks/sounds/595717/", "CC0"),
    ),
    LoFi(
        "Lo-fi", "lo-fi",
        SoundCredit("Lofi Study", "Sub_Clair", "https://pixabay.com/music/ambient-lofi-study-628178/", "Pixabay Content License"),
    ),
    Cafe(
        "Café", "café sounds",
        SoundCredit("coffee shop ambience", "waweee", "https://freesound.org/people/waweee/sounds/370973/", "CC0"),
    ),
}
