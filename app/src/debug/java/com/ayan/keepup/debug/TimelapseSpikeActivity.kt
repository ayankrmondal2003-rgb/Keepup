package com.ayan.keepup.debug

import android.app.Activity
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import com.ayan.keepup.core.designsystem.theme.paperColor
import com.ayan.keepup.core.designsystem.theme.tapeColor
import com.ayan.keepup.feature.recap.storyStatsLine
import com.ayan.keepup.data.timelapse.KeyframeSampler
import com.ayan.keepup.data.timelapse.StoryCardPainter
import com.ayan.keepup.data.timelapse.StoryExporter
import com.ayan.keepup.domain.model.RecapFrame
import com.ayan.keepup.domain.model.RecapStyle
import com.ayan.keepup.data.timelapse.TimelapseRenderer
import com.ayan.keepup.data.timelapse.TransformerExporter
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
 * Still frames of the exported story card (step 5), one per style, from the middle frame:
 *
 *   adb shell am start -S -n com.ayan.keepup/.debug.TimelapseSpikeActivity --es still spike/clip.mp4
 *
 * writes files/spike/still_<style>.png.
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
            val style = RecapStyle.valueOf(intent.getStringExtra("style") ?: "Clock")
            val frame = RecapFrame.valueOf(intent.getStringExtra("frame") ?: "White")
            scope.launch { makeStory(File(filesDir, path), style, frame, intent.getStringExtra("out") ?: "story.mp4") }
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

    /**
     * The real story export (step 5) of a time-lapse:
     *   adb shell am start -S -n com.ayan.keepup/.debug.TimelapseSpikeActivity --es story spike/clip.mp4 --es style Clock
     * Output: files/spike/out/<out>. The clock pretends the clip covers 2:10 to 4:10 pm.
     */
    private suspend fun makeStory(video: File, style: RecapStyle, frame: RecapFrame, outName: String) {
        val out = File(filesDir, "spike/out/$outName").apply { parentFile?.mkdirs(); delete() }
        val start = SystemClock.elapsedRealtime()
        val clipMs = durationOf(video)
        val from = java.time.LocalTime.of(14, 10)
        val format = java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH)
        val content = StoryCardPainter.Content(
            dateLine = "sat 12 dec · 2:10 to 4:10 pm",
            title = "A lovely two hours",
            titleAccent = "lovely",
            statsLine = storyStatsLine(7_200, "exam prep", 7, showTime = style != RecapStyle.Minimal),
            caption = "organic chem, finally",
            paperColor = frame.paperColor().toArgb(),
            tapeColor = frame.tapeColor().toArgb(),
            style = style,
            minimalText = "2h 00m",
            journalText = "ch. 7 done ✓",
        )
        try {
            val r = StoryExporter(applicationContext, TransformerExporter(applicationContext)).export(
                video.path, content,
                clockTextAt = { pos -> from.plusSeconds(pos * 7_200L / clipMs.coerceAtLeast(1)).format(format).lowercase() },
                outPath = out.path,
            ) { p -> show("story ${(p * 100).toInt()} %") }
            report(
                "STORY OK style=$style frame=$frame in ${SystemClock.elapsedRealtime() - start}ms out=${r.fileSizeBytes / 1000}KB " +
                    "${r.width}x${r.height} frames=${r.videoFrameCount}",
            )
        } catch (e: Throwable) {
            report("STORY FAILED style=$style: $e")
            Log.e(TAG, "story failed", e)
        }
    }

    private fun makeStills(video: File) {
        val r = MediaMetadataRetriever()
        val frame = try {
            r.setDataSource(video.path)
            val mid = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0) * 1000 / 2
            requireNotNull(r.getFrameAtTime(mid, MediaMetadataRetriever.OPTION_CLOSEST_SYNC))
        } finally {
            r.release()
        }
        val painter = StoryCardPainter(this)
        val looks = listOf(
            RecapStyle.Journal to RecapFrame.White,
            RecapStyle.Minimal to RecapFrame.Blush,
            RecapStyle.Clock to RecapFrame.Sage,
            RecapStyle.None to RecapFrame.Lilac,
        )
        looks.forEach { (style, paper) ->
            val content = StoryCardPainter.Content(
                dateLine = "sat 12 dec · 2:10 to 4:10 pm",
                title = "A lovely two hours",
                titleAccent = "lovely",
                statsLine = storyStatsLine(7_200, "exam prep", 7, showTime = style != RecapStyle.Minimal),
                caption = "organic chem, finally",
                paperColor = paper.paperColor().toArgb(),
                tapeColor = paper.tapeColor().toArgb(),
                style = style,
                minimalText = "2h 00m",
                journalText = "ch. 7 done ✓",
            )
            val out = File(filesDir, "spike/still_${style.name.lowercase()}.png")
            out.outputStream().use { painter.drawStill(frame, content, "3:52 pm").compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        val g = painter.geometry(
            StoryCardPainter.Content("d", "A lovely two hours", "lovely", "s", "organic chem, finally", 0, 0, RecapStyle.None, "", ""),
        )
        // A two-line caption: the card shrinks to keep every text in the safe band.
        val long = StoryCardPainter.Content(
            "sat 12 dec · 2:10 to 4:10 pm", "A lovely two hours", "lovely", "2h 00m · exam prep · day 7 in a row",
            "finish chapter 7 problems and then review all of my notes", RecapFrame.White.paperColor().toArgb(),
            RecapFrame.White.tapeColor().toArgb(), RecapStyle.Journal, "", "ch. 7 done ✓",
        )
        File(filesDir, "spike/still_longcaption.png").outputStream().use {
            painter.drawStill(frame, long, null).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        val gl = painter.geometry(long)
        report("LONG CAPTION text from y=${gl.contentTop.toInt()} to ${gl.contentBottom.toInt()}")
        report(
            "STILLS ${looks.size} from ${video.name} (${frame.width}x${frame.height}); text from y=${g.contentTop.toInt()} to " +
                "${g.contentBottom.toInt()} (safe ${StoryCardPainter.SAFE_TOP.toInt()}..${StoryCardPainter.SAFE_BOTTOM.toInt()}), " +
                "polaroid ${g.polaroid.toShortString()}",
        )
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
