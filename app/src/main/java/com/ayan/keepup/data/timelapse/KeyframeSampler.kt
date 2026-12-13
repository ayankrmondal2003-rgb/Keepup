package com.ayan.keepup.data.timelapse

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import com.ayan.keepup.domain.usecase.TimelapsePlanner
import java.io.File
import java.nio.ByteBuffer
import javax.inject.Inject

/**
 * Step 1 of the KEYFRAMES method: copies the keyframe nearest each wanted moment into a
 * new MP4, one after another at the output frame rate. Nothing is decoded: the
 * compressed keyframes are copied as they are, so this is quick even for hours of video.
 * Keyframes are self-contained pictures, so the result plays (as an all-keyframe video).
 *
 * The original segments are only read, never changed.
 */
class KeyframeSampler @Inject constructor() {

    data class Input(val path: String, val durationMs: Long)

    class FormatMismatch(message: String) : Exception(message)

    /**
     * Writes the frames to [outPath]. Returns how many were written.
     * Throws [FormatMismatch] if segments were encoded differently (then use REENCODE_ALL).
     */
    fun write(
        inputs: List<Input>,
        timesMs: List<Long>,
        outPath: String,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): Int {
        val durations = inputs.map { it.durationMs }
        val firstFormat = videoFormat(inputs.first().path)
        val muxer = MediaMuxer(outPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var written = 0
        var openIndex = -1
        var extractor: MediaExtractor? = null
        try {
            // Our segments are stored landscape with a "rotate 90°" tag: keep it.
            muxer.setOrientationHint(rotationOf(inputs.first().path))
            val track = muxer.addTrack(firstFormat)
            muxer.start()
            val buffer = ByteBuffer.allocate(maxSampleSize(firstFormat))
            val info = MediaCodec.BufferInfo()
            val frameUs = 1_000_000L / TimelapsePlanner.OUTPUT_FPS

            timesMs.forEachIndexed { n, time ->
                if (isCancelled()) return written
                val (index, localMs) = TimelapsePlanner.locate(time, durations) ?: return@forEachIndexed
                if (index != openIndex) {
                    extractor?.release()
                    extractor = openVideo(inputs[index].path, firstFormat)
                    openIndex = index
                }
                val ex = extractor ?: return@forEachIndexed
                ex.seekTo(localMs * 1_000, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                val size = ex.readSampleData(buffer, 0)
                if (size <= 0 || ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC == 0) return@forEachIndexed
                info.set(0, size, written * frameUs, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                muxer.writeSampleData(track, buffer, info)
                written++
                if (n % 24 == 0) onProgress((n + 1f) / timesMs.size)
            }
            onProgress(1f)
            return written
        } finally {
            extractor?.release()
            try {
                muxer.stop()
            } catch (e: IllegalStateException) {
                // Nothing was written; the caller treats 0 frames as a failure.
            }
            muxer.release()
        }
    }

    private fun openVideo(path: String, expected: MediaFormat): MediaExtractor {
        val ex = MediaExtractor()
        ex.setDataSource(path)
        val track = (0 until ex.trackCount).first { ex.getTrackFormat(it).mime().startsWith("video/") }
        val format = ex.getTrackFormat(track)
        // A keyframe only decodes with the settings (SPS/PPS) it was made with.
        if (!sameSetup(format, expected)) {
            ex.release()
            throw FormatMismatch("${File(path).name} was encoded differently")
        }
        ex.selectTrack(track)
        return ex
    }

    private fun videoFormat(path: String): MediaFormat {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(path)
            val track = (0 until ex.trackCount).first { ex.getTrackFormat(it).mime().startsWith("video/") }
            return ex.getTrackFormat(track)
        } finally {
            ex.release()
        }
    }

    private fun sameSetup(a: MediaFormat, b: MediaFormat): Boolean =
        a.mime() == b.mime() &&
            a.getInteger(MediaFormat.KEY_WIDTH) == b.getInteger(MediaFormat.KEY_WIDTH) &&
            a.getInteger(MediaFormat.KEY_HEIGHT) == b.getInteger(MediaFormat.KEY_HEIGHT) &&
            a.csd("csd-0") == b.csd("csd-0") && a.csd("csd-1") == b.csd("csd-1")

    private fun MediaFormat.mime(): String = getString(MediaFormat.KEY_MIME).orEmpty()

    private fun MediaFormat.csd(key: String): ByteBuffer? = if (containsKey(key)) getByteBuffer(key) else null

    private fun maxSampleSize(format: MediaFormat): Int =
        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) maxOf(format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE), 1 shl 20) else 4 shl 20

    private fun rotationOf(path: String): Int {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } finally {
            r.release()
        }
    }
}
