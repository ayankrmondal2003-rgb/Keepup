package com.ayan.keepup.debug

import android.app.Activity
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import android.widget.TextView
import com.ayan.keepup.data.timelapse.KeyframeSampler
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
 */
class TimelapseSpikeActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var text: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        text = TextView(this).apply { textSize = 18f; setPadding(48, 200, 48, 48) }
        setContentView(text)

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
                    "${r.result.width}x${r.result.height} outFrames=${r.result.videoFrameCount} dur=${r.result.durationMs}ms " +
                    "encoder=${r.result.videoEncoderName} battery=${battery}->${batteryTemp()}C"
                report(line)
            } catch (e: Throwable) {
                report("FAILED in=${inDir.name} length=$length method=$method after ${SystemClock.elapsedRealtime() - start}ms: $e")
                Log.e(TAG, "spike failed", e)
            }
        }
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
