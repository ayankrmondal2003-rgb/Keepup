package com.ayan.keepup.data.storage

import android.media.MediaMetadataRetriever
import android.util.Log
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.domain.repository.SegmentFileStore
import java.io.File
import javax.inject.Inject

/**
 * Checks segment files with Android's built-in [MediaMetadataRetriever].
 *
 * An MP4 only becomes playable when the recorder finishes it and writes its index
 * ("moov box"). If the app is killed mid-recording, that index is missing and the
 * retriever can't read a duration, so we report [SegmentFileState.Corrupt].
 */
class AndroidSegmentFileStore @Inject constructor() : SegmentFileStore {

    override fun inspect(filePath: String): SegmentFileState {
        val file = File(filePath)
        if (!file.exists()) return SegmentFileState.Missing
        if (file.length() == 0L) return SegmentFileState.Corrupt

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            if (durationMs != null && durationMs > 0 && hasVideo) {
                SegmentFileState.Playable(durationMs)
            } else {
                SegmentFileState.Corrupt
            }
        } catch (e: Exception) {
            // setDataSource throws (IllegalArgumentException / RuntimeException) for broken files.
            Log.w(TAG, "Segment not playable: $filePath", e)
            SegmentFileState.Corrupt
        } finally {
            retriever.release()
        }
    }

    override fun delete(filePath: String): Boolean {
        val file = File(filePath)
        return !file.exists() || file.delete()
    }

    private companion object {
        const val TAG = "SegmentFileStore"
    }
}
