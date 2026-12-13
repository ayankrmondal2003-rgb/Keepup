package com.ayan.keepup.data.timelapse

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
                // The copy loop is plain blocking code: let it check for cancellation itself.
                val job = currentCoroutineContext()[Job]
                sampler.write(inputs, times, temp.path, onProgress = { onProgress(it * SAMPLE_SHARE) }, isCancelled = { job?.isActive == false })
            }
            currentCoroutineContext().ensureActive()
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
                    // Keep only the frames the sped-up video needs, then squeeze time. Only
                    // whole frames can be kept, so at odd speeds (e.g. 1.8×) the result is a
                    // little under 24 fps (21.4 fps measured); the length is always right.
                    add(FrameDropEffect.createDefaultFrameDropEffect((TimelapsePlanner.OUTPUT_FPS / plan.speed).toFloat()))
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
