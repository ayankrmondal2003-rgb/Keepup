package com.ayan.keepup.domain.repository

/** The phone's photo/video gallery. */
interface Gallery {
    /** Android 8–9 need the storage permission to save; later versions never do. */
    fun needsPermission(): Boolean

    /**
     * Copies the video at [path] into Movies/Stoic as [fileName] (the gallery may add
     * " (1)" if the name is taken). Returns where it went, e.g. "Movies/Stoic". Throws if it fails;
     * nothing half-written is left in the gallery then.
     */
    suspend fun saveVideo(path: String, fileName: String): String

    /** The same for a PNG photo post, into Pictures/Stoic. */
    suspend fun saveImage(path: String, fileName: String): String
}
