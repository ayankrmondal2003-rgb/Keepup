package com.ayan.keepup.domain.recording

/**
 * Which way up to record, from the phone's tilt. The app's screen is locked to portrait,
 * so Android never tells the camera when the phone is held sideways; we read the tilt
 * ourselves and pass the result to CameraX, which writes it into each video file.
 */
object VideoRotation {
    /**
     * [degrees] is how far the phone is turned clockwise from upright (0..359, as
     * OrientationEventListener reports it), or −1 when it lies flat (no clear answer).
     * Returns the matching display rotation in quarter turns (the value of
     * Surface.ROTATION_0/90/180/270, i.e. 0..3), or null when lying flat.
     * Note the direction: turning the phone 90° clockwise is ROTATION_270.
     */
    fun quarterTurnsFor(degrees: Int): Int? = when (degrees) {
        in 45..134 -> 3 // ROTATION_270: turned clockwise (top edge to the right)
        in 135..224 -> 2 // ROTATION_180: upside down
        in 225..314 -> 1 // ROTATION_90: turned anticlockwise (top edge to the left)
        in 0..44, in 315..359 -> 0 // ROTATION_0: upright
        else -> null
    }
}
