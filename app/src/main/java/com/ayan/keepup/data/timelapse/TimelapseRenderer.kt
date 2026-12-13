package com.ayan.keepup.data.timelapse

import android.net.Uri
import android.os.SystemClock
import android.media.MediaMetadataRetriever
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportResult
import com.ayan.keepup.domain.usecase.TimelapseMethod
import com.ayan.keepup.domain.usecase.TimelapsePlan
import com.ayan.keepup.domain.usecase.TimelapsePlanner
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Makes a time-lapse MP4 (portrait 720×1280, 24 fps, no audio) from a session's segments,
 * using the method [TimelapsePlanner] picks (or [forceMethod], for testing).
 * Reads the segments only; writes [outPath] and, for KEYFRAMES, a temporary file in [workDir].
 */
@OptIn(UnstableApi::class)
class TimelapseRenderer @Inject constructor(
    private val sampler: KeyframeSampler,
    private val exporter: TransformerExporter,
) {
    data class Report(
        val plan: TimelapsePlan,
        val method: TimelapseMethod,
        val sampleMs: Long,
        val encodeMs: Long,
        val intermediateBytes: Long,
        val result: ExportResult,
    )

    suspend fun render(
        inputs: List<KeyframeSampler.Input>,
        targetSeconds: Int,
        outPath: String,
        workDir: File,
        forceMethod: TimelapseMethod? = null,
        onProgress: (Float) -> Unit = {},
    ): Report {
        val plan = requireNotNull(TimelapsePlanner.plan(inputs.sumOf { it.durationMs }, targetSeconds)) { "no video" }
        val method = forceMethod ?: plan.method
        // A session is all one orientation (fixed when recording starts), so the first segment decides.
        val frame = frameFor(withContext(Dispatchers.IO) { isLandscape(inputs.first().path) })
        return when (method) {
            TimelapseMethod.KEYFRAMES -> keyframes(inputs, plan, outPath, workDir, frame, onProgress)
            TimelapseMethod.REENCODE_ALL -> reencodeAll(inputs, plan, outPath, frame, onProgress)
        }
    }

    private suspend fun keyframes(
        inputs: List<KeyframeSampler.Input>,
        plan: TimelapsePlan,
        outPath: String,
        workDir: File,
        frame: Presentation,
        onProgress: (Float) -> Unit,
    ): Report {
        workDir.mkdirs()
        val temp = File(workDir, "keyframes.tmp.mp4")
        try {
            val t0 = SystemClock.elapsedRealtime()
            val times = TimelapsePlanner.sampleTimesMs(plan)
            val written = withContext(Dispatchers.IO) {
                // The copy loop is plain blocking code: let it check for cancellation itself.
                val job = currentCoroutineContext()[Job]
                sampler.write(inputs, times, temp.path, onProgress = { onProgress(it * SAMPLE_SHARE) }, isCancelled = { job?.isActive == false })
            }
            currentCoroutineContext().ensureActive()
            check(written > 0) { "no keyframes could be read" }
            val t1 = SystemClock.elapsedRealtime()
            val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(temp)))
                .setRemoveAudio(true)
                .setEffects(Effects(emptyList(), listOf(frame)))
                .build()
            val result = exporter.export(listOf(item), outPath, OUTPUT_BITRATE) { onProgress(SAMPLE_SHARE + it * (1 - SAMPLE_SHARE)) }
            return Report(plan, TimelapseMethod.KEYFRAMES, t1 - t0, SystemClock.elapsedRealtime() - t1, temp.length(), result)
        } finally {
            temp.delete()
        }
    }

    private suspend fun reencodeAll(
        inputs: List<KeyframeSampler.Input>,
        plan: TimelapsePlan,
        outPath: String,
        frame: Presentation,
        onProgress: (Float) -> Unit,
    ): Report {
        // Leave out the first seconds (placing the phone): drop the segments inside the skip
        // and start the next one part-way in.
        val starts = TimelapsePlanner.clipStartsMs(inputs.map { it.durationMs }, plan.skipMs)
        val items = inputs.zip(starts).mapNotNull { (input, startMs) ->
            if (startMs == null) return@mapNotNull null
            val media = MediaItem.Builder()
                .setUri(Uri.fromFile(File(input.path)))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).build())
                .build()
            val builder = EditedMediaItem.Builder(media)
                .setRemoveAudio(true)
            val effects = buildList<Effect> {
                if (plan.speed > 1.0) {
                    // Squeeze time (setSpeed replaces the deprecated SpeedChangeEffect; it is applied
                    // before the effects), then keep only the frames a 24 fps video needs. Only
                    // whole frames can be kept, so at odd speeds the result can be a little under
                    // 24 fps; the length is always right.
                    builder.setSpeed(ConstantSpeed(plan.speed.toFloat()))
                    add(FrameDropEffect.createDefaultFrameDropEffect(TimelapsePlanner.OUTPUT_FPS.toFloat()))
                }
                add(frame)
            }
            builder.setEffects(Effects(emptyList(), effects)).build()
        }
        val t0 = SystemClock.elapsedRealtime()
        val result = exporter.export(items, outPath, OUTPUT_BITRATE, onProgress)
        return Report(plan, TimelapseMethod.REENCODE_ALL, 0, SystemClock.elapsedRealtime() - t0, 0, result)
    }

    /**
     * 720p in the recording's own shape: portrait 720×1280, or 1280×720 for a recording made
     * with the phone sideways (the story then crops its square photo from the full width).
     * Anything with another shape is cropped, never stretched.
     */
    private fun frameFor(landscape: Boolean): Presentation =
        if (landscape) Presentation.createForWidthAndHeight(HEIGHT, WIDTH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
        else Presentation.createForWidthAndHeight(WIDTH, HEIGHT, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)

    /** Whether the video shows wider than tall once its "rotate by" tag is applied. */
    private fun isLandscape(path: String): Boolean {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return false
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return false
            val turned = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0) % 180 != 0
            if (turned) h > w else w > h
        } catch (e: Exception) {
            false
        } finally {
            r.release()
        }
    }

    /** The same speed for the whole item. */
    private class ConstantSpeed(private val speed: Float) : SpeedProvider {
        override fun getSpeed(timeUs: Long): Float = speed
        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
    }

    companion object {
        const val WIDTH = 720
        const val HEIGHT = 1280
        /**
         * 4 Mbit/s (owner's choice): about 15 MB per 30 s, 30 MB per 60 s. 6 Mbit/s looked the
         * same on the spike footage but made 22.5 / 45 MB files.
         */
        const val OUTPUT_BITRATE = 4_000_000
        /** Share of the progress bar for copying keyframes (fast) vs. encoding. */
        private const val SAMPLE_SHARE = 0.15f
    }
}
