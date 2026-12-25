package com.ayan.keepup.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.action.Action
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.glance.appwidget.action.actionStartActivity
import androidx.lifecycle.lifecycleScope
import com.ayan.keepup.MainActivity
import com.ayan.keepup.data.timelapse.AndroidStickerMaker
import com.ayan.keepup.data.timelapse.PostRenderer
import com.ayan.keepup.data.timelapse.RecapPainter
import com.ayan.keepup.data.timelapse.StickerPainter
import com.ayan.keepup.data.timelapse.StoryExporter
import com.ayan.keepup.data.timelapse.TemplatePainter
import com.ayan.keepup.domain.model.GroupWeek
import com.ayan.keepup.domain.model.JourneyStamp
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionBlocks
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.VideoTemplate
import com.ayan.keepup.domain.model.WeekBars
import com.ayan.keepup.domain.usecase.ChartStickers
import com.ayan.keepup.domain.usecase.FocusLine
import com.ayan.keepup.domain.usecase.FocusSpan
import com.ayan.keepup.domain.usecase.RecapCalculator
import com.ayan.keepup.domain.usecase.RecapPeriod
import com.ayan.keepup.feature.recap.recapCards
import com.ayan.keepup.feature.recap.totalsSticker
import com.ayan.keepup.feature.widget.WidgetContent
import com.ayan.keepup.feature.widget.WidgetSession
import com.ayan.keepup.feature.widget.widgetUi
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Debug builds only (Momentum M1, README section 8.1): draws every picture people save or share, from fixed sample
 * data, with the same painters and sizes as the real exports, so the pictures can be compared byte for byte before
 * and after a design-token change:
 *
 *   adb shell am start -S -n com.ayan.keepup/.debug.ExportStillsActivity
 *
 * Writes one PNG per picture into `files/exportstills` and `hashes.txt` (SHA-256 of each file) next to them; logcat
 * `KeepupExportStills` says when it is done. Covered: the 4 video templates (the 720×1280 overlay of the story video),
 * the 4 photo posts (the 1080×1350 overlay), every sticker layout in both inks (the 1080-wide see-through PNG), every
 * recap card of a week (with a study group), a month and a year (1080×1920) and their totals stickers, and the
 * widget's samples (drawn as Glance draws them). Nothing here is ever shown in the app.
 */
@AndroidEntryPoint
class ExportStillsActivity : ComponentActivity() {

    @Inject lateinit var recaps: RecapCalculator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dir = File(filesDir, "exportstills").apply { deleteRecursively(); mkdirs() }
        lifecycleScope.launch {
            withContext(Dispatchers.Default) {
                videos(dir)
                posts(dir)
                stickers(dir)
                recapCardsAndTotals(dir)
            }
            widgets(dir)
            val hashes = dir.listFiles().orEmpty().filter { it.extension == "png" }.sortedBy { it.name }
                .joinToString("\n") { "${sha256(it)}  ${it.name}" }
            File(dir, "hashes.txt").writeText(hashes + "\n")
            Log.i(TAG, "done: ${hashes.lines().size} pictures in ${dir.path}")
            finish()
        }
    }

    private fun videos(dir: File) {
        val painter = TemplatePainter(this)
        for ((name, content) in templateSamples) for (template in VideoTemplate.entries) {
            png(dir, "video_${template.name}_$name", StoryExporter.WIDTH, StoryExporter.HEIGHT) {
                painter.draw(it, template, content, StoryExporter.WIDTH.toFloat())
            }
        }
    }

    private fun posts(dir: File) {
        val painter = TemplatePainter(this)
        for ((name, content) in templateSamples) for (template in PostTemplate.entries) {
            png(dir, "post_${template.name}_$name", PostRenderer.WIDTH, PostRenderer.HEIGHT) {
                painter.drawPost(it, template, content, PostRenderer.WIDTH.toFloat())
            }
        }
    }

    private fun stickers(dir: File) {
        val painter = StickerPainter(this)
        for ((name, content) in stickerSamples) for (layout in StickerLayout.entries) for (ink in StickerInk.entries) {
            sticker(dir, painter, "sticker_${layout.name}_${ink.name}_$name", layout, ink, content)
        }
    }

    private fun sticker(dir: File, painter: StickerPainter, name: String, layout: StickerLayout, ink: StickerInk, content: StickerContent) {
        val (w, h) = painter.size(layout, content)
        val width = AndroidStickerMaker.PNG_WIDTH
        png(dir, name, width, (width * h / w).toInt()) { painter.draw(it, layout, ink, content, width.toFloat()) }
    }

    private fun recapCardsAndTotals(dir: File) {
        val painter = RecapPainter(this)
        val stickerPainter = StickerPainter(this)
        val periods = listOf(
            "week" to RecapPeriod.Week(LocalDate.of(2026, 12, 14)),
            "month" to RecapPeriod.Month(YearMonth.of(2026, 12)),
            "year" to RecapPeriod.Year(2026),
        )
        for ((name, period) in periods) {
            val recap = checkNotNull(recaps.of(history, period, TODAY, ZONE)) { "no $name recap" }
            val groups = if (period is RecapPeriod.Week) listOf(groupWeek) else emptyList()
            recapCards(recap, ZONE, groups).forEachIndexed { i, card ->
                png(dir, "recap_${name}_${i + 1}", RecapPainter.PNG_WIDTH, RecapPainter.PNG_HEIGHT) {
                    painter.draw(it, card, RecapPainter.PNG_WIDTH.toFloat())
                }
            }
            for (ink in StickerInk.entries) {
                sticker(dir, stickerPainter, "recap_${name}_totals_${ink.name}", StickerLayout.Totals, ink, totalsSticker(recap))
            }
        }
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private suspend fun widgets(dir: File) {
        val action: Action = actionStartActivity(android.content.Intent(this, MainActivity::class.java))
        val wide = DpSize(250.dp, 110.dp)
        val small = DpSize(110.dp, 110.dp)
        val samples = listOf(
            Triple("wide_normal", DpSize(320.dp, 140.dp), widgetUi(7800, 360, 5, WidgetSession.NONE)),
            Triple("wide_goal", DpSize(320.dp, 140.dp), widgetUi(6 * 3600 + 1200, 360, 12, WidgetSession.NONE)),
            Triple("wide_paused", DpSize(320.dp, 140.dp), widgetUi(1500, 360, 2, WidgetSession.PAUSED)),
            Triple("wide_nothing", DpSize(320.dp, 140.dp), widgetUi(0, 360, 0, WidgetSession.NONE)),
            Triple("wide_smallest", wide, widgetUi(37800, 360, 5, WidgetSession.NONE)),
            Triple("small_normal", small, widgetUi(7800, 360, 5, WidgetSession.NONE)),
            Triple("small_paused", small, widgetUi(1500, 360, 2, WidgetSession.PAUSED)),
            Triple("small_tall", DpSize(110.dp, 150.dp), widgetUi(7800, 360, 5, WidgetSession.NONE)),
        )
        for ((name, size, ui) in samples) {
            val result = GlanceRemoteViews().compose(this, size) { WidgetContent(ui, onRecord = action, onOpen = action) }
            val frame = FrameLayout(this)
            val view = result.remoteViews.apply(this, frame)
            val w = px(size.width.value)
            val h = px(size.height.value)
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            png(dir, "widget_$name", w, h) { view.draw(it) }
        }
    }

    private fun png(dir: File, name: String, width: Int, height: Int, draw: (Canvas) -> Unit) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            draw(Canvas(bitmap))
            File(dir, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            bitmap.recycle()
        }
    }

    private fun px(dp: Float) = (dp * resources.displayMetrics.density + 0.5f).toInt()

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val TAG = "KeepupExportStills"
        val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        val TODAY: LocalDate = LocalDate.of(2026, 12, 24)

        /** A month of made-up sessions (debug only): a few evenings and mornings in December 2026. */
        val history: List<ProductivitySession> = listOf(
            Triple(LocalDateTime.of(2026, 12, 1, 18, 10), 95L, "Study"),
            Triple(LocalDateTime.of(2026, 12, 3, 7, 40), 50L, "Reading"),
            Triple(LocalDateTime.of(2026, 12, 8, 20, 5), 130L, "Study"),
            Triple(LocalDateTime.of(2026, 12, 14, 18, 30), 160L, "Deep work"),
            Triple(LocalDateTime.of(2026, 12, 15, 9, 0), 45L, "Reading"),
            Triple(LocalDateTime.of(2026, 12, 16, 19, 15), 120L, "Study"),
            Triple(LocalDateTime.of(2026, 12, 18, 18, 10), 170L, "Deep work"),
            Triple(LocalDateTime.of(2026, 12, 19, 21, 0), 35L, "Study"),
            Triple(LocalDateTime.of(2026, 12, 22, 17, 45), 80L, "Study"),
        ).mapIndexed { i, (start, minutes, subject) ->
            val startMillis = start.atZone(ZONE).toInstant().toEpochMilli()
            ProductivitySession(
                id = i + 1L,
                subject = subject,
                startTimeMillis = startMillis,
                endTimeMillis = startMillis + (minutes + 5) * 60_000,
                status = SessionStatus.SAVED,
                creditedSeconds = minutes * 60,
            )
        }

        /** One study group's saved week (debug only, made-up member IDs and name). */
        val groupWeek = GroupWeek(
            groupId = "sample-group",
            groupName = "Sample Group",
            monday = 20261214,
            uid = "me",
            goalHours = 40,
            seconds = mapOf("me" to 8L * 3600 + 45 * 60, "a" to 12L * 3600, "b" to 5L * 3600 + 20 * 60, "c" to 2L * 3600),
            savedAtMillis = 0,
        )

        private val baseContent = TemplateContent(
            title = "EVENING DEEP WORK",
            category = "Deep work",
            dateLabel = "18 Dec",
            focusShort = "2h 40m",
            focusClock = "02:40:00",
            flipHours = "02",
            flipMinutes = "40",
            pauses = 1,
            breakMinutes = 10,
        )

        val templateSamples = listOf(
            "plain" to baseContent,
            "extras" to baseContent.copy(note = "Finished the second chapter", journey = "Day 47 of exam prep", countdown = "32 days to go"),
        )

        private val stickerBase = run {
            val m = 60_000L
            val h = 3600L
            val spans = listOf(
                FocusSpan(0, 55 * m, com.ayan.keepup.domain.usecase.SpanKind.FOCUS),
                FocusSpan(55 * m, 58 * m, com.ayan.keepup.domain.usecase.SpanKind.PAUSE),
                FocusSpan(58 * m, 110 * m, com.ayan.keepup.domain.usecase.SpanKind.FOCUS),
                FocusSpan(110 * m, 120 * m, com.ayan.keepup.domain.usecase.SpanKind.BREAK),
                FocusSpan(120 * m, 170 * m, com.ayan.keepup.domain.usecase.SpanKind.FOCUS),
            )
            StickerContent(
                title = "Evening Deep Work",
                focusTime = "2h 40m",
                category = "Deep work",
                dateLabel = "Dec 18",
                streakDays = 12,
                spans = spans,
                note = "Finished the second chapter",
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

        val stickerSamples = listOf(
            "plain" to stickerBase,
            "milestone" to stickerBase.copy(
                journey = JourneyStamp("exam prep", 47, 32),
                milestone = MilestoneCard("hours_10", MilestoneCard.Kind.MILESTONE, "10h", "10 hours of focus", "Across 9 sessions since Dec 1"),
            ),
            "record" to stickerBase.copy(
                milestone = MilestoneCard("record_longest_session", MilestoneCard.Kind.RECORD, "", "Longest session yet", "2h 40m · up from 2h 05m"),
            ),
        )
    }
}
