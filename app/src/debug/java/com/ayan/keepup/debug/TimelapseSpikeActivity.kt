package com.ayan.keepup.debug

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import android.widget.TextView
import com.ayan.keepup.data.timelapse.KeyframeSampler
import com.ayan.keepup.data.timelapse.StoryExporter
import com.ayan.keepup.data.timelapse.TimelapseRenderer
import com.ayan.keepup.data.timelapse.TransformerExporter
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.domain.usecase.TimelapseMethod
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * DEBUG BUILDS ONLY (src/debug). Times the time-lapse engine on the phone:
 *
 *   adb shell am start -n com.ayan.keepup/.debug.TimelapseSpikeActivity \
 *       --es in spike/in10 --ei length 60 --es method KEYFRAMES --es out a.mp4
 *
 * Inputs: every .mp4 in files/<in>, in name order. Output: files/spike/out/<out>.
 * Results go to logcat (tag KeepupSpike) and files/spike/results.txt.
 *
 * Still frames of the exported video templates (R5), one per template, from the middle frame:
 *
 *   adb shell am start -S -n com.ayan.keepup/.debug.TimelapseSpikeActivity --es still spike/clip.mp4
 *
 * writes files/spike/still_<template>.png.
 */
class TimelapseSpikeActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var text: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        text = TextView(this).apply { textSize = 18f; setPadding(48, 200, 48, 48) }
        setContentView(text)

        intent.getStringExtra("still")?.let { makeStills(File(filesDir, it)); return }
        intent.getStringExtra("story")?.let { path ->
            val template = VideoTemplate.valueOf(intent.getStringExtra("template") ?: "Halo")
            scope.launch { makeStory(File(filesDir, path), template, intent.getStringExtra("out") ?: "story.mp4") }
            return
        }

        val inDir = File(filesDir, intent.getStringExtra("in") ?: "spike/in")
        val length = intent.getIntExtra("length", 60)
        val method = intent.getStringExtra("method")?.let { TimelapseMethod.valueOf(it) }
        val out = File(filesDir, "spike/out/${intent.getStringExtra("out") ?: "out.mp4"}").apply { parentFile?.mkdirs(); delete() }
        val renderer = TimelapseRenderer(KeyframeSampler(), TransformerExporter(applicationContext))

        scope.launch {
            val start = SystemClock.elapsedRealtime()
            val battery = batteryTemp()
            try {
                val inputs = (inDir.listFiles { f -> f.extension == "mp4" } ?: emptyArray()).sortedBy { it.name }
                    .map { KeyframeSampler.Input(it.path, durationOf(it)) }
                show("${inputs.size} segments, ${inputs.sumOf { it.durationMs } / 1000} s of video\n$method, ${length}s")
                val r = renderer.render(inputs, length, out.path, File(filesDir, "spike/work"), method) { p ->
                    show("${(p * 100).toInt()} %  (${(SystemClock.elapsedRealtime() - start) / 1000} s)")
                }
                val line = "OK in=${inDir.name} segs=${inputs.size} source=${r.plan.sourceMs / 1000}s length=$length " +
                    "method=${r.method} speed=${"%.1f".format(r.plan.speed)} frames=${r.plan.outputFrames} " +
                    "sample=${r.sampleMs}ms encode=${r.encodeMs}ms total=${SystemClock.elapsedRealtime() - start}ms " +
                    "temp=${r.intermediateBytes / 1000}KB out=${r.result.fileSizeBytes / 1000}KB " +
                    "${r.result.width}x${r.result.height} outFrames=${r.result.videoFrameCount} dur=${r.result.approximateDurationMs}ms " +
                    "encoder=${r.result.videoEncoderName} battery=${battery}->${batteryTemp()}C"
                report(line)
            } catch (e: Throwable) {
                report("FAILED in=${inDir.name} length=$length method=$method after ${SystemClock.elapsedRealtime() - start}ms: $e")
                Log.e(TAG, "spike failed", e)
            }
        }
    }

    /** Figma's sample texts ("Evening study", 2h 00m, 2 pauses, 8 break minutes). */
    private val sample = TemplateContent(
        sessionLabel = "Evening study", category = "Study", dateLabel = "24 May",
        focusShort = "2h 00m", focusClock = "02:00:00", flipHours = "02", flipMinutes = "00",
        pauses = 2, breakMinutes = 8,
    )

    /**
     * The real export of a time-lapse under a template (R5):
     *   adb shell am start -S -n com.ayan.keepup/.debug.TimelapseSpikeActivity --es story spike/clip.mp4 --es template Film
     * Output: files/spike/out/<out>.
     */
    private suspend fun makeStory(video: File, template: VideoTemplate, outName: String) {
        val out = File(filesDir, "spike/out/$outName").apply { parentFile?.mkdirs(); delete() }
        val start = SystemClock.elapsedRealtime()
        try {
            val r = StoryExporter(applicationContext, TransformerExporter(applicationContext))
                .export(video.path, template, sample, out.path) { p -> show("story ${(p * 100).toInt()} %") }
            report(
                "STORY OK template=$template in ${SystemClock.elapsedRealtime() - start}ms out=${r.fileSizeBytes / 1000}KB " +
                    "${r.width}x${r.height} frames=${r.videoFrameCount}",
            )
        } catch (e: Throwable) {
            report("STORY FAILED template=$template: $e")
            Log.e(TAG, "story failed", e)
        }
    }

    /** One 720×1280 still per template, over the clip's middle frame: files/spike/still_<template>.png. */
    private fun makeStills(video: File) {
        val r = MediaMetadataRetriever()
        val frame = try {
            r.setDataSource(video.path)
            val mid = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0) * 1000 / 2
            requireNotNull(r.getFrameAtTime(mid, MediaMetadataRetriever.OPTION_CLOSEST_SYNC))
        } finally {
            r.release()
        }
        VideoTemplate.entries.forEach { template ->
            val still = Bitmap.createBitmap(StoryExporter.WIDTH, StoryExporter.HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(still)
            // The video filling the frame, cropped like Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP.
            val scale = maxOf(still.width / frame.width.toFloat(), still.height / frame.height.toFloat())
            val w = frame.width * scale
            val h = frame.height * scale
            canvas.drawBitmap(frame, null, RectF((still.width - w) / 2, (still.height - h) / 2, (still.width + w) / 2, (still.height + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawBitmap(StoryExporter.overlayBitmap(this, template, sample), 0f, 0f, null)
            File(filesDir, "spike/still_${template.name.lowercase()}.png").outputStream().use { still.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        report("STILLS ${VideoTemplate.entries.size} from ${video.name} (${frame.width}x${frame.height})")
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun show(s: String) = runOnUiThread { text.text = s }

    private fun report(line: String) {
        Log.i(TAG, line)
        File(filesDir, "spike/results.txt").appendText(line + "\n")
        show(line)
    }

    private fun durationOf(f: File): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(f.path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0
        } finally {
            r.release()
        }
    }

    private fun batteryTemp(): Float {
        val i = registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        return (i?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    }

    private companion object {
        const val TAG = "KeepupSpike"
    }
}
