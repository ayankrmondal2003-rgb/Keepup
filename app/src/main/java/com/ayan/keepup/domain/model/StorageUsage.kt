package com.ayan.keepup.domain.model

/** What Keepup's files take up on the phone (for the Settings screen). */
data class StorageUsage(
    /** The original recordings (segments). The storage setting removes these. */
    val fullRecordingsBytes: Long,
    /** Finished time-lapses; always kept. */
    val timelapsesBytes: Long,
    /** Thumbnails (the polaroid photos); always kept. */
    val photosBytes: Long,
    /** Free space left on the phone. */
    val freeBytes: Long,
) {
    val totalBytes: Long get() = fullRecordingsBytes + timelapsesBytes + photosBytes
}
