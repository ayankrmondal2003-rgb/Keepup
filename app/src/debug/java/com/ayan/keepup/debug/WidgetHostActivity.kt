package com.ayan.keepup.debug

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.activity.ComponentActivity
import androidx.glance.action.Action
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.glance.appwidget.action.actionStartActivity
import androidx.lifecycle.lifecycleScope
import com.ayan.keepup.MainActivity
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.feature.widget.StoicWidgetReceiver
import com.ayan.keepup.feature.widget.WidgetContent
import com.ayan.keepup.feature.widget.WidgetSession
import com.ayan.keepup.feature.widget.widgetUi
import java.io.File
import kotlinx.coroutines.launch

/**
 * Debug builds only: shows the home-screen widget (A6) inside the app, so it can be checked on
 * a phone without putting anything on the owner's home screen.
 *
 * - `adb shell am start -n com.ayan.keepup/.debug.WidgetHostActivity` – sample widgets (both sizes,
 *   a few states) drawn with Glance; `--ez savePreview true` also writes the widget picker's
 *   preview to `files/widget_preview.png`.
 * - `--es mode live` – the real widget, bound to this screen as a launcher would (first run
 *   `adb shell appwidget grantbind --package com.ayan.keepup`): it updates and its buttons work.
 *   `--ei width 340 --ei height 150` (dp) sets its size.
 * - `--es mode remove` – deletes the widget this screen bound (do this before revoking).
 */
class WidgetHostActivity : ComponentActivity() {

    private var host: AppWidgetHost? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(56), px(16), px(32))
        }
        setContentView(
            ScrollView(this).apply {
                setBackgroundColor(StoicCameraColors.Frame.toArgb())
                addView(column)
            },
        )
        when (intent.getStringExtra("mode")) {
            "live" -> showLive(column, intent.getIntExtra("width", 340), intent.getIntExtra("height", 150))
            "remove" -> {
                AppWidgetHost(this, HOST_ID).deleteHost()
                prefs().edit().remove(KEY_ID).apply()
                column.addView(label("Removed the hosted widget."))
            }
            else -> showSamples(column, intent.getBooleanExtra("savePreview", false))
        }
    }

    override fun onStart() {
        super.onStart()
        host?.startListening()
    }

    override fun onStop() {
        super.onStop()
        host?.stopListening()
    }

    // ---- samples -------------------------------------------------------------------------------

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun showSamples(column: LinearLayout, savePreview: Boolean) {
        val samples = listOf(
            Triple("4×2 · a normal day", WIDE, widgetUi(7800, 360, 5, WidgetSession.NONE)),
            Triple("4×2 · goal reached", WIDE, widgetUi(6 * 3600 + 1200, 360, 12, WidgetSession.NONE)),
            Triple("4×2 · session paused", WIDE, widgetUi(1500, 360, 2, WidgetSession.PAUSED)),
            Triple("4×2 · nothing yet", WIDE, widgetUi(0, 360, 0, WidgetSession.NONE)),
            Triple("2×2 · a normal day", SMALL, widgetUi(7800, 360, 5, WidgetSession.NONE)),
            Triple("2×2 · session paused", SMALL, widgetUi(1500, 360, 2, WidgetSession.PAUSED)),
            // The smallest sizes a launcher may give (Glance draws the buckets at exactly these).
            Triple("4×2 at its smallest · 250×110", DpSize(250.dp, 110.dp), widgetUi(37800, 360, 5, WidgetSession.NONE)),
            Triple("4×2 · 320×110", DpSize(320.dp, 110.dp), widgetUi(37800, 600, 5, WidgetSession.NONE)),
            Triple("2×2 at its smallest · 110×110", DpSize(110.dp, 110.dp), widgetUi(7800, 360, 5, WidgetSession.NONE)),
            Triple("2×2 with the line · 110×150", DpSize(110.dp, 150.dp), widgetUi(7800, 360, 5, WidgetSession.NONE)),
        )
        val action: Action = actionStartActivity(android.content.Intent(this, MainActivity::class.java))
        lifecycleScope.launch {
            samples.forEachIndexed { i, (title, size, ui) ->
                val result = GlanceRemoteViews().compose(this@WidgetHostActivity, size) {
                    WidgetContent(ui, onRecord = action, onOpen = action)
                }
                val frame = FrameLayout(this@WidgetHostActivity)
                val view = result.remoteViews.apply(this@WidgetHostActivity, frame)
                frame.addView(view, FrameLayout.LayoutParams(px(size.width.value), px(size.height.value)))
                column.addView(label(title))
                column.addView(frame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                if (savePreview && i == 0) view.post { savePreview(view) }
            }
        }
    }

    /** The widget picker's preview: the first sample on a see-through background. */
    private fun savePreview(view: View) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(filesDir, "widget_preview.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        android.util.Log.i("StoicWidget", "preview saved ${bitmap.width}x${bitmap.height}")
    }

    // ---- live ----------------------------------------------------------------------------------

    private fun showLive(column: LinearLayout, widthDp: Int, heightDp: Int) {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, StoicWidgetReceiver::class.java)
        val widgetHost = AppWidgetHost(this, HOST_ID).also { host = it }
        var id = prefs().getInt(KEY_ID, 0)
        if (id == 0) {
            id = widgetHost.allocateAppWidgetId()
            if (!manager.bindAppWidgetIdIfAllowed(id, provider)) {
                widgetHost.deleteAppWidgetId(id)
                column.addView(label("Not allowed to bind. Run: adb shell appwidget grantbind --package com.ayan.keepup"))
                return
            }
            prefs().edit().putInt(KEY_ID, id).apply()
        }
        val view = widgetHost.createView(applicationContext, id, manager.getAppWidgetInfo(id))
        // AppWidgetHostView adds Android's old default widget padding; launchers draw widgets
        // edge to edge in their cell, so take it off to see the real size.
        view.setPadding(0, 0, 0, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            view.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())))
        } else {
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(Bundle(), widthDp, heightDp, widthDp, heightDp)
        }
        column.addView(label("Live widget #$id · ${widthDp}×$heightDp dp"))
        column.addView(view, LinearLayout.LayoutParams(px(widthDp.toFloat()), px(heightDp.toFloat())))
    }

    // ---- helpers -------------------------------------------------------------------------------

    private fun prefs() = getSharedPreferences("debug_widget_host", MODE_PRIVATE)

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        setTextColor(StoicColors.Background.toArgb())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setPadding(0, px(18), 0, px(8))
    }

    private fun px(dp: Float): Int = (dp * resources.displayMetrics.density).toInt()
    private fun px(dp: Int): Int = px(dp.toFloat())

    private companion object {
        const val HOST_ID = 4711
        const val KEY_ID = "widget_id"
        val WIDE = DpSize(340.dp, 150.dp)
        val SMALL = DpSize(160.dp, 150.dp)
    }
}
