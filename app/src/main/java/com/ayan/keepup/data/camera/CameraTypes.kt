package com.ayan.keepup.data.camera

/** Which cameras this phone has. */
data class CameraLenses(val hasFront: Boolean, val hasBack: Boolean) {
    val canSwitch: Boolean get() = hasFront && hasBack
}

/** Why the camera can't be used, in terms the UI can explain to the user. */
enum class CameraProblem {
    /** Another app (video call, camera app…) is using the camera. Usually fixes itself. */
    IN_USE,

    /** A device policy or the system has turned the camera off. */
    DISABLED,

    /** No camera, or it failed to open for another reason. */
    UNAVAILABLE,
}
