package com.ayan.keepup.data.timelapse

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportResult
import com.ayan.keepup.domain.usecase.TimelapseMethod
import com.ayan.keepup.domain.usecase.TimelapsePlan
import com.ayan.keepup.domain.usecase.TimelapsePlanner
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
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
        return when (method) {
            TimelapseMethod.KEYFRAMES -> keyframes(inputs, plan, outPath, workDir, onProgress)
            TimelapseMethod.REENCODE_ALL -> reencodeAll(inputs, plan, outPath, onProgress)
        }
    }

    private suspend fun keyframes(
        inputs: List<KeyframeSampler.Input>,
        plan: TimelapsePlan,
        outPath: String,
        workDir: File,
        onProgress: (Float) -> Unit,
    ): Report {
        workDir.mkdirs()
        val temp = File(workDir, "keyframes.tmp.mp4")
        try {
            val t0 = SystemClock.elapsedRealtime()
            val times = TimelapsePlanner.sampleTimesMs(plan.sourceMs, plan.outputFrames)
            val written = withContext(Dispatchers.IO) {
                sampler.write(inputs, times, temp.path, onProgress = { onProgress(it * SAMPLE_SHARE) })
            }
            check(written > 0) { "no keyframes could be read" }
            val t1 = SystemClock.elapsedRealtime()
            val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(temp)))
                .setRemoveAudio(true)
                .setEffects(Effects(emptyList(), listOf(portrait())))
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
        onProgress: (Float) -> Unit,
    ): Report {
        val items = inputs.map { input ->
            val effects = buildList<Effect> {
                if (plan.speed > 1.0) {
                    // Keep only the frames the sped-up video needs, then squeeze time.
                    val sourceFps = withContext(Dispatchers.IO) { frameRateOf(input) }
                    add(FrameDropEffect.createSimpleFrameDropEffect(sourceFps, (TimelapsePlanner.OUTPUT_FPS / plan.speed).toFloat()))
                    add(SpeedChangeEffect(plan.speed.toFloat()))
                }
                add(portrait())
            }
            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(input.path))))
                .setRemoveAudio(true)
                .setEffects(Effects(emptyList(), effects))
                .build()
        }
        val t0 = SystemClock.elapsedRealtime()
        val result = exporter.export(items, outPath, OUTPUT_BITRATE, onProgress)
        return Report(plan, TimelapseMethod.REENCODE_ALL, 0, SystemClock.elapsedRealtime() - t0, 0, result)
    }

    /** Portrait 720×1280, cropping (not stretching) anything with another shape. */
    private fun portrait(): Presentation =
        Presentation.createForWidthAndHeight(WIDTH, HEIGHT, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)

    private fun frameRateOf(input: KeyframeSampler.Input): Float {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(input.path)
            val frames = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
            if (frames != null && input.durationMs > 0) frames * 1000f / input.durationMs else 30f
        } catch (e: Exception) {
            30f
        } finally {
            r.release()
        }
    }

    companion object {
        const val WIDTH = 720
        const val HEIGHT = 1280
        /** Time-lapse frames change a lot (each is seconds apart), so more bits than the recordings. */
        const val OUTPUT_BITRATE = 6_000_000
        /** Share of the progress bar for copying keyframes (fast) vs. encoding. */
        private const val SAMPLE_SHARE = 0.15f
    }
}
