package com.ayan.keepup.data.camera

/** Which cameras this phone has, and which of them can record 1080p. */
data class CameraLenses(
    val hasFront: Boolean,
    val hasBack: Boolean,
    val frontFhd: Boolean = false,
    val backFhd: Boolean = false,
) {
    val canSwitch: Boolean get() = hasFront && hasBack

    /** Whether the camera that [front] picks records 1080p (the same lens [CameraSegmentRecorder.bind] uses). */
    fun fhd(front: Boolean): Boolean = when {
        front && hasFront -> frontFhd
        !front && hasBack -> backFhd
        else -> if (hasFront) frontFhd else backFhd
    }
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
