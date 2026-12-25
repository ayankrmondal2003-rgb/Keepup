package com.ayan.keepup.debug

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.data.timelapse.StickerPainter
import com.ayan.keepup.domain.model.JourneyStamp
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.domain.model.SessionBlocks
import com.ayan.keepup.domain.model.WeekBars
import com.ayan.keepup.domain.usecase.ChartStickers
import com.ayan.keepup.domain.usecase.FocusLine
import com.ayan.keepup.domain.usecase.FocusSpan
import com.ayan.keepup.domain.usecase.SpanKind
import java.io.File

/**
 * Debug builds only: the T2 sticker proposals for the owner's approval (phone stills instead of Figma).
 * `adb shell am start -n com.ayan.keepup/.debug.StickerStillActivity [--ez dark true] [--ez t4 true [--ez record true]]`:
 * `t4` adds T4's journey ("Day 47 of JEE prep · 32 days to go") and a milestone ("10 hours of focus", or with
 * `record` a new record) to the sample.
 */
class StickerStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = intent.getBooleanExtra("dark", false)
        val content = if (!intent.getBooleanExtra("t4", false)) sample else sample.copy(
            journey = JourneyStamp("JEE prep", 47, 32),
            milestone = if (intent.getBooleanExtra("record", false)) {
                MilestoneCard("record_longest_session", MilestoneCard.Kind.RECORD, "", "Longest session yet", "2h 40m · up from 2h 05m")
            } else {
                MilestoneCard("hours_10", MilestoneCard.Kind.MILESTONE, "10h", "10 hours of focus", "Across 9 sessions since Dec 1")
            },
        )
        setContent { StoicTheme(uiScale = stillUiScale(), light = stillLight()) { Still(dark, content) } }
    }
}

private val sample = run {
    val m = 60_000L
    val h = 3600L
    val spans = listOf(
        FocusSpan(0, 55 * m, SpanKind.FOCUS),
        FocusSpan(55 * m, 58 * m, SpanKind.PAUSE),
        FocusSpan(58 * m, 110 * m, SpanKind.FOCUS),
        FocusSpan(110 * m, 120 * m, SpanKind.BREAK),
        FocusSpan(120 * m, 170 * m, SpanKind.FOCUS),
    )
    StickerContent(
        title = "Evening Deep Work",
        focusTime = "2h 40m",
        category = "Deep work",
        dateLabel = "Dec 18",
        streakDays = 12,
        spans = spans,
        // T5's chart stickers: the same session (Friday, Dec 18) and its week so far.
        blocks = SessionBlocks(FocusLine.blocks(spans, ChartStickers.BLOCK_COUNT), "6:10 pm", "9:00 pm", "92% focused · 1 pause · 1 break"),
        week = WeekBars(
            dailySeconds = listOf(2 * h + 10 * 60, 0, 3 * h + 5 * 60, h + 40 * 60, 2 * h + 40 * 60, 0, 0),
            dayIndex = 4,
            mondayLabel = "Dec 14",
            total = "9h 35m",
            dayTotal = "2h 40m",
            summary = "4 days of focus · 7 sessions",
        ),
    )
}

@Composable
private fun Still(dark: Boolean, sample: StickerContent) {
    val context = LocalContext.current
    val painter = remember { StickerPainter(context) }
    val photo = remember {
        File(context.filesDir, "thumbnails").listFiles()?.maxByOrNull { it.length() }
            ?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
    }
    Column(
        Modifier.fillMaxSize().background(StoicColors.Background).windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(if (dark) "Stickers · dark ink (see-through PNG)" else "Stickers · over your photo", style = StoicType.SectionTitle, color = StoicColors.Ink)
        StickerLayout.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { layout ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(StoicShapes.ClipCard).background(StoicColors.TintStage)) {
                            if (!dark && photo != null) Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            if (dark) Checkerboard()
                            Canvas(Modifier.fillMaxSize()) {
                                val (w, h) = painter.size(layout, sample)
                                val width = size.width * 0.78f
                                val height = width * h / w
                                val canvas = drawContext.canvas.nativeCanvas
                                canvas.save()
                                canvas.translate((size.width - width) / 2, size.height * 0.62f - height / 2)
                                painter.draw(canvas, layout, if (dark) StickerInk.Dark else StickerInk.Light, sample, width)
                                canvas.restore()
                            }
                        }
                        Text(layout.name, style = StoicType.LabelStrong, color = StoicColors.Ink)
                    }
                }
            }
        }
    }
}

/** Grey-and-white squares that show where a PNG is see-through. */
@Composable
private fun Checkerboard() {
    val colors = StoicColors.current
    Canvas(Modifier.fillMaxSize()) {
        val cell = 8.dp.toPx()
        drawRect(colors.Surface)
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else cell
            while (x < size.width) {
                drawRect(colors.Tint, topLeft = androidx.compose.ui.geometry.Offset(x, y), size = androidx.compose.ui.geometry.Size(cell, cell))
                x += cell * 2
            }
            y += cell; row++
        }
    }
}
