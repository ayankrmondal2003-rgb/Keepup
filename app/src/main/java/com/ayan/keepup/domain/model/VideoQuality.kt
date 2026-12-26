package com.ayan.keepup.domain.model

/**
 * How sharp a session is recorded (the owner, 26 Dec 2026; replaced "video stays 720p"). Picked in
 * Record's options before a session, remembered for the next one. 1080p only where the camera can;
 * every older session is 720p, and its time-lapse and exports follow the recording's own size.
 */
enum class VideoQuality(
    val label: String,
    /** Free space needed to start a session (about two hours of video). */
    val minFreeBytesToStart: Long,
    /** Below this a running session stops safely rather than fill the phone. */
    val minFreeBytesToContinue: Long,
) {
    HD("720p", 500 * MB, 200 * MB),
    // 4.5 Mbit/s instead of 720p's 2: the limits grow with it (the owner, 26 Dec 2026).
    FHD("1080p", 1100 * MB, 450 * MB),
}

private const val MB = 1024L * 1024L
