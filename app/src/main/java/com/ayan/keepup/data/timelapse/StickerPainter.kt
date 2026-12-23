package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Canvas
import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.model.StickerContent
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.domain.model.StickerPlacement
import com.ayan.keepup.domain.usecase.SpanKind
import java.util.Locale

/**
 * Draws a transparent stat sticker (Phase 4 T2). Not in Figma: proposed to the owner as phone stills.
 * Each layout is drawn in its own design units ([size]), [STICKER_WIDTH] wide, and scaled to the
 * canvas, so the editor preview and the exported PNG/MP4 use the same code. Only text, the focus
 * line and the Stoic logo are drawn; everything else stays see-through.
 */
class StickerPainter(context: Context) {
    private val inter: Typeface = requireNotNull(ResourcesCompat.getFont(context, R.font.inter))

    /** Design size (width, height) of [layout] with [content] (the Line layout grows with its note). */
    fun size(layout: StickerLayout, content: StickerContent): Pair<Float, Float> = STICKER_WIDTH to when (layout) {
        StickerLayout.Stats -> 268f
        StickerLayout.Line -> 150f + journeyHeight(content) + noteHeight(content)
        StickerLayout.DayCount -> 208f
        StickerLayout.Compact -> 44f
        StickerLayout.FocusChart -> 200f
        StickerLayout.WeekChart -> 210f
        StickerLayout.Milestone -> 196f
        StickerLayout.Totals -> 196f
    }

    /** Draws [layout] into a canvas [width] px wide (height = width × design height / width). */
    fun draw(canvas: Canvas, layout: StickerLayout, ink: StickerInk, content: StickerContent, width: Float) {
        val scale = width / STICKER_WIDTH
        val colors = Colors(ink)
        canvas.save()
        canvas.scale(scale, scale)
        when (layout) {
            StickerLayout.Stats -> stats(canvas, content, colors)
            StickerLayout.Line -> line(canvas, content, colors)
            StickerLayout.DayCount -> dayCount(canvas, content, colors)
            StickerLayout.Compact -> compact(canvas, content, colors)
            StickerLayout.FocusChart -> focusChart(canvas, content, colors)
            StickerLayout.WeekChart -> weekChart(canvas, content, colors)
            StickerLayout.Milestone -> milestone(canvas, content, colors)
            StickerLayout.Totals -> totals(canvas, content, colors)
        }
        canvas.restore()
    }

    /**
     * Draws the sticker where the user put it in a [frameWidth]×[frameHeight] frame ([placement]
     * fractions): the editor's preview and the exported photo/video both use this.
     */
    fun drawPlaced(
        canvas: Canvas, layout: StickerLayout, ink: StickerInk, content: StickerContent,
        placement: StickerPlacement, frameWidth: Float, frameHeight: Float,
    ) {
        val (designWidth, designHeight) = size(layout, content)
        val width = placement.width * frameWidth
        val height = width * designHeight / designWidth
        canvas.save()
        canvas.translate(placement.centerX * frameWidth, placement.centerY * frameHeight)
        canvas.rotate(placement.rotation)
        canvas.translate(-width / 2, -height / 2)
        draw(canvas, layout, ink, content, width)
        canvas.restore()
    }

    // ---- layouts (design units; x = 150 is the centre) ----

    private fun stats(c: Canvas, t: StickerContent, k: Colors) {
        var y = 0f
        listOf(
            "FOCUS TIME" to t.focusTime,
            "CATEGORY" to t.category,
            "STREAK" to if (t.streakDays <= 0) "First day" else "${t.streakDays} ${if (t.streakDays == 1) "day" else "days"}",
        ).forEach { (label, value) ->
            text(c, label, CENTER, y, 10f, 13f, SEMIBOLD, 1.45f, k.soft, k)
            text(c, value, CENTER, y + 15f, 30f, 36f, MEDIUM, -1f, k.main, k)
            y += 13f + 2f + 36f + 14f
        }
        focusLine(c, t, k, left = 40f, top = y + 4f, width = 220f, height = 30f)
        logo(c, k, centerX = CENTER, top = y + 50f, symbol = 16f, textSize = 15f)
    }

    private fun line(c: Canvas, t: StickerContent, k: Colors) {
        // The journey (T4) in small capitals above the title: "DAY 47 OF JEE PREP · 32 DAYS TO GO".
        t.journey?.let { journey ->
            setUp(10f, SEMIBOLD, 1.45f)
            val end = journey.countdown?.let { " · $it" }.orEmpty().caps()
            val shown = TextFit.fitOneLine(textPaint, journey.dayLine.caps(), 290f, keepEnd = end, minScale = 1f)
            text(c, shown, CENTER, 0f, 10f, 13f, SEMIBOLD, 1.45f, k.soft, k)
        }
        val top = journeyHeight(t)
        // A long title of the user's own shrinks (keeping its line height), then is cut with "…".
        setUp(20f, SEMIBOLD, -0.4f)
        val title = TextFit.fitOneLine(textPaint, t.title, 290f)
        val titleSize = textPaint.textSize
        text(c, title, CENTER, top, titleSize, 25f, SEMIBOLD, -0.4f * titleSize / 20f, k.main, k)
        text(c, "${t.focusTime} · ${t.dateLabel}", CENTER, top + 28f, 13f, 17f, MEDIUM, 0f, k.soft, k)
        // The note (T3): up to two lines under the time and date; everything below moves down.
        noteLines(t).forEachIndexed { i, line ->
            text(c, line, CENTER, top + 52f + i * NOTE_LINE_HEIGHT, NOTE_SIZE, NOTE_LINE_HEIGHT, REGULAR, 0f, k.main, k)
        }
        val shift = top + noteHeight(t)
        focusLine(c, t, k, left = 10f, top = 58f + shift, width = 280f, height = 56f)
        logo(c, k, centerX = CENTER, top = 128f + shift, symbol = 16f, textSize = 15f)
    }

    /** The room the journey line takes at the top of the Line layout. */
    private fun journeyHeight(t: StickerContent): Float = if (t.journey != null) 20f else 0f

    private fun noteLines(t: StickerContent): List<String> {
        val note = t.note?.takeIf { it.isNotBlank() } ?: return emptyList()
        setUp(NOTE_SIZE, REGULAR, 0f)
        return TextFit.wrap(textPaint, note, 280f, 2)
    }

    /** The room the note takes in the Line layout: its lines and a gap, or nothing. */
    private fun noteHeight(t: StickerContent): Float = noteLines(t).let { if (it.isEmpty()) 0f else it.size * NOTE_LINE_HEIGHT + 8f }

    private fun dayCount(c: Canvas, t: StickerContent, k: Colors) {
        // A journey's day (T4: "Day 47 of JEE prep"), else the day of the streak.
        val day = t.journey?.day ?: t.streakDays
        setUp(20f, SEMIBOLD, -0.4f)
        val what = t.journey?.name?.let { TextFit.fitOneLine(textPaint, it, 290f, minScale = 1f) } ?: "Focus streak"
        val under = listOfNotNull(t.journey?.countdown, "${t.focusTime} today").joinToString(" · ")
        text(c, "DAY", CENTER, 0f, 12f, 15f, SEMIBOLD, 2.4f, k.soft, k)
        text(c, day.toString(), CENTER, 14f, 96f, 104f, MEDIUM, -4f, k.main, k)
        text(c, what, CENTER, 122f, 20f, 25f, SEMIBOLD, -0.4f, k.main, k)
        text(c, under, CENTER, 150f, 13f, 17f, MEDIUM, 0f, k.soft, k)
        logo(c, k, centerX = CENTER, top = 186f, symbol = 16f, textSize = 15f)
    }

    private fun compact(c: Canvas, t: StickerContent, k: Colors) {
        // symbol · "2h 40m" · divider · "12-day streak", centred as one row.
        val time = measure(t.focusTime, 26f, MEDIUM, -0.8f)
        val symbol = 22f
        val left = symbol + 10f + time + 14f + 1.5f + 14f
        // With a journey (T4): "Day 47 · JEE prep" (a long name is cut to fit) instead of the streak.
        setUp(15f, MEDIUM, 0f)
        val streak = t.journey?.let { TextFit.fitOneLine(textPaint, "Day ${it.day} · ${it.name}", STICKER_WIDTH - 8f - left, minScale = 1f) }
            ?: streakText(t.streakDays)
        val streakWidth = measure(streak, 15f, MEDIUM, 0f)
        val total = left + streakWidth
        var x = CENTER - total / 2
        symbol(c, k, x, (44f - symbol) / 2, symbol)
        x += symbol + 10f
        text(c, t.focusTime, x, 4f, 26f, 36f, MEDIUM, -0.8f, k.main, k, Paint.Align.LEFT)
        x += time + 14f
        fill.color = k.soft
        fill.clearShadowLayer()
        c.drawRect(x, 12f, x + 1.5f, 32f, fill)
        x += 1.5f + 14f
        text(c, streak, x, 13.5f, 15f, 17f, MEDIUM, 0f, k.soft, k, Paint.Align.LEFT)
    }

    private fun streakText(days: Int) = if (days <= 0) "First day" else "$days-day streak"

    /**
     * A milestone or new record (T4): "MILESTONE · DEC 13" over a ring with the badge ("2h", "10h";
     * a star for a record), the milestone's name and its detail, then the logo. Without a
     * milestone (never offered then) it falls back to the Stats layout's content.
     */
    private fun milestone(c: Canvas, t: StickerContent, k: Colors) {
        val m = t.milestone ?: return stats(c, t, k)
        val record = m.kind == MilestoneCard.Kind.RECORD
        text(c, "${if (record) "NEW RECORD" else "MILESTONE"} · ${t.dateLabel.caps()}", CENTER, 0f, 10f, 13f, SEMIBOLD, 1.45f, k.soft, k)
        // The badge: a 76-unit ring.
        stroke.color = k.main
        stroke.strokeWidth = 2.5f
        k.shadow(stroke)
        c.drawCircle(CENTER, 61f, 38f, stroke)
        if (record) {
            fill.color = k.main
            k.shadow(fill)
            c.drawPath(star(CENTER, 62f, 21f), fill)
        } else {
            setUp(30f, MEDIUM, -1f)
            val badge = TextFit.fitOneLine(textPaint, m.badge, 58f)
            val size = textPaint.textSize
            text(c, badge, CENTER, 61f - 18f, size, 36f, MEDIUM, -1f * size / 30f, k.main, k)
        }
        setUp(22f, SEMIBOLD, -0.5f)
        val title = TextFit.fitOneLine(textPaint, m.title, 290f)
        val titleSize = textPaint.textSize
        text(c, title, CENTER, 110f, titleSize, 27f, SEMIBOLD, -0.5f * titleSize / 22f, k.main, k)
        setUp(13f, MEDIUM, 0f)
        text(c, TextFit.fitOneLine(textPaint, m.detail, 290f, minScale = 1f), CENTER, 139f, 13f, 17f, MEDIUM, 0f, k.soft, k)
        logo(c, k, centerX = CENTER, top = 178f, symbol = 16f, textSize = 15f)
    }

    /**
     * The Focus chart (T5, Strava's splits sticker for a session): "NIGHT PHYSICS · DEC 13", the focus
     * time, "94% focused · 1 break", then 12 bars (`ChartStickers.BLOCK_COUNT`), each filled up to its
     * block's share of focus over a faint full-height track, with the start and end times under it.
     */
    private fun focusChart(c: Canvas, t: StickerContent, k: Colors) {
        val blocks = t.blocks ?: return stats(c, t, k)
        header(c, t.title.caps(), " · ${t.dateLabel.caps()}", t.focusTime, blocks.summary, k)
        val top = 86f
        val height = 62f
        val slot = CHART_WIDTH / blocks.shares.size.coerceAtLeast(1)
        val bar = minOf(12f, slot * 0.52f)
        blocks.shares.forEachIndexed { i, share ->
            val left = CHART_LEFT + slot * i + (slot - bar) / 2
            bar(c, left, top, bar, height, k.track, shadow = false, k)
            if (share > 0f) {
                val h = maxOf(3f, height * share)
                bar(c, left, top + height - h, bar, h, k.main, shadow = true, k)
            }
        }
        text(c, blocks.startClock, CHART_LEFT, 154f, 11f, 14f, MEDIUM, 0f, k.soft, k, Paint.Align.LEFT)
        text(c, blocks.endClock, CHART_LEFT + CHART_WIDTH, 154f, 11f, 14f, MEDIUM, 0f, k.soft, k, Paint.Align.RIGHT)
        logo(c, k, centerX = CENTER, top = 184f, symbol = 16f, textSize = 15f)
    }

    /**
     * The Week chart (T5): "WEEK OF DEC 7", the week's total, "4 days of focus · 7 sessions", then a
     * bar a day (Monday first) scaled to the best day; the session's day is full ink with its total
     * above it, the others softer, empty days a short stub. Days after the session stay empty.
     */
    private fun weekChart(c: Canvas, t: StickerContent, k: Colors) {
        val week = t.week ?: return stats(c, t, k)
        header(c, "WEEK OF ${week.mondayLabel.caps()}", "", week.total, week.summary, k)
        val top = 100f
        val height = 56f
        val slot = CHART_WIDTH / 7
        val bar = 22f
        val most = week.dailySeconds.maxOrNull()?.takeIf { it > 0 } ?: 1L
        week.dailySeconds.forEachIndexed { i, seconds ->
            val left = CHART_LEFT + slot * i + (slot - bar) / 2
            val today = i == week.dayIndex
            val h = if (seconds <= 0) STUB else maxOf(STUB, height * seconds / most)
            when {
                seconds <= 0 -> bar(c, left, top + height - h, bar, h, k.track, shadow = false, k)
                today -> bar(c, left, top + height - h, bar, h, k.main, shadow = true, k)
                else -> bar(c, left, top + height - h, bar, h, k.barSoft, shadow = true, k)
            }
            if (today) text(c, week.dayTotal, left + bar / 2, top + height - h - 18f, 11f, 14f, SEMIBOLD, 0f, k.main, k)
            text(c, WEEKDAYS[i], left + bar / 2, 162f, 11f, 14f, if (today) SEMIBOLD else MEDIUM, 0f, if (today) k.main else k.soft, k)
        }
        logo(c, k, centerX = CENTER, top = 192f, symbol = 16f, textSize = 15f)
    }

    /**
     * A recap's totals (T9): "YEAR IN FOCUS · 2026", the total in big numbers ("1,392 hours"),
     * "312 sessions · 41-day streak", then a bar per day or month (the best one in full ink), and the logo.
     */
    private fun totals(c: Canvas, t: StickerContent, k: Colors) {
        val totals = t.totals ?: return stats(c, t, k)
        setUp(12f, SEMIBOLD, 2.4f)
        text(c, TextFit.fitOneLine(textPaint, totals.label.caps(), 290f, minScale = 1f), CENTER, 0f, 12f, 15f, SEMIBOLD, 2.4f, k.soft, k)
        setUp(60f, MEDIUM, -2.4f)
        val total = TextFit.fitOneLine(textPaint, totals.total, 290f, minScale = 0.55f)
        val size = textPaint.textSize
        text(c, total, CENTER, 16f, size, 68f, MEDIUM, -2.4f * size / 60f, k.main, k)
        setUp(15f, MEDIUM, 0f)
        text(c, TextFit.fitOneLine(textPaint, totals.line, 290f, minScale = 1f), CENTER, 88f, 15f, 19f, MEDIUM, 0f, k.soft, k)
        val top = 120f
        val height = 40f
        val slot = CHART_WIDTH / totals.bars.size.coerceAtLeast(1)
        val bar = minOf(14f, slot * 0.6f)
        val most = totals.bars.maxOrNull()?.takeIf { it > 0 } ?: 1L
        totals.bars.forEachIndexed { i, seconds ->
            val left = CHART_LEFT + slot * i + (slot - bar) / 2
            val h = if (seconds <= 0) STUB else maxOf(STUB, height * seconds / most)
            val color = when {
                seconds <= 0 -> k.track
                i == totals.best -> k.main
                else -> k.barSoft
            }
            bar(c, left, top + height - h, bar, h, color, shadow = seconds > 0, k)
        }
        logo(c, k, centerX = CENTER, top = 178f, symbol = 16f, textSize = 15f)
    }

    /** The chart stickers' top: a caps label (its [keepEnd] never cut), the big number and a summary line. */
    private fun header(c: Canvas, label: String, keepEnd: String, number: String, summary: String, k: Colors) {
        setUp(10f, SEMIBOLD, 1.45f)
        val shown = TextFit.fitOneLine(textPaint, label, 290f, keepEnd = keepEnd, minScale = 1f)
        text(c, shown, CENTER, 0f, 10f, 13f, SEMIBOLD, 1.45f, k.soft, k)
        text(c, number, CENTER, 17f, 30f, 36f, MEDIUM, -1f, k.main, k)
        setUp(13f, MEDIUM, 0f)
        text(c, TextFit.fitOneLine(textPaint, summary, 290f, minScale = 1f), CENTER, 55f, 13f, 17f, MEDIUM, 0f, k.soft, k)
    }

    /** A chart bar with rounded corners (radius 4, less when it is shorter than 8). */
    private fun bar(c: Canvas, left: Float, top: Float, width: Float, height: Float, color: Int, shadow: Boolean, k: Colors) {
        fill.color = color
        if (shadow) k.shadow(fill) else fill.clearShadowLayer()
        val r = minOf(4f, height / 2, width / 2)
        c.drawRoundRect(left, top, left + width, top + height, r, r, fill)
    }

    /** A five-pointed star centred on ([cx], [cy]) with points [radius] out. */
    private fun star(cx: Float, cy: Float, radius: Float): Path = Path().apply {
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) radius else radius * 0.45f
            val angle = Math.toRadians(-90.0 + i * 36.0)
            val x = cx + r * kotlin.math.cos(angle).toFloat()
            val y = cy + r * kotlin.math.sin(angle).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun String.caps() = uppercase(Locale.ENGLISH)

    // ---- parts ----

    /**
     * The focus line: flat while focused, dipping for a pause (60 % down) or a break (all the way),
     * with rounded corners; a dot marks the start, a ring the end (like a route's start and finish).
     */
    private fun focusLine(c: Canvas, t: StickerContent, k: Colors, left: Float, top: Float, width: Float, height: Float) {
        val path = Path()
        val high = top + 3f
        val spans = t.spans.filter { it.durationMillis > 0 }
        if (spans.isEmpty()) {
            path.moveTo(left, high); path.lineTo(left + width, high)
        } else {
            val start = spans.first().startMillis
            val total = (spans.last().endMillis - start).toFloat()
            fun x(ms: Long) = left + width * (ms - start) / total
            path.moveTo(left, high)
            for (span in spans) {
                val y = when (span.kind) {
                    SpanKind.FOCUS -> high
                    SpanKind.PAUSE -> high + (height - 6f) * 0.6f
                    SpanKind.BREAK -> top + height - 3f
                }
                // Short slopes so even a brief pause shows as a small notch.
                val a = x(span.startMillis)
                val b = x(span.endMillis)
                val ramp = minOf(3f, (b - a) / 3f)
                path.lineTo(a + ramp, y)
                path.lineTo(b - ramp, y)
            }
            path.lineTo(left + width, high)
        }
        stroke.color = k.main
        stroke.strokeWidth = 3f
        stroke.pathEffect = CornerPathEffect(6f)
        k.shadow(stroke)
        c.drawPath(path, stroke)
        stroke.pathEffect = null
        fill.color = k.main
        k.shadow(fill)
        c.drawCircle(left, high, 4.5f, fill)
        stroke.strokeWidth = 2.5f
        c.drawCircle(left + width, high, 4.5f, stroke)
    }

    private fun logo(c: Canvas, k: Colors, centerX: Float, top: Float, symbol: Float, textSize: Float) {
        val gap = symbol * 0.19f
        val word = measure("Stoic", textSize, MEDIUM, textSize * -0.0435f)
        val left = centerX - (symbol + gap + word) / 2
        symbol(c, k, left, top, symbol)
        text(c, "Stoic", left + symbol + gap, top + (symbol - textSize * 1.087f) / 2, textSize, textSize * 1.087f, MEDIUM, textSize * -0.0435f, k.main, k, Paint.Align.LEFT)
    }

    /** The hourglass S in a [box]-sized square (inset as in the logo frame). */
    private fun symbol(c: Canvas, k: Colors, left: Float, top: Float, box: Float) {
        c.save()
        c.translate(left + box * 0.1667f, top + box * 0.1444f)
        c.scale(box * (1 - 2 * 0.1667f) / 60f, box * (1 - 2 * 0.1444f) / 64f)
        fill.color = k.main
        k.shadow(fill)
        c.drawPath(SYMBOL, fill)
        c.restore()
    }

    private fun text(
        c: Canvas, value: String, x: Float, top: Float, size: Float, lineHeight: Float,
        weight: Int, tracking: Float, color: Int, k: Colors, align: Paint.Align = Paint.Align.CENTER,
    ) {
        setUp(size, weight, tracking)
        textPaint.color = color
        textPaint.textAlign = align
        k.shadow(textPaint)
        val fm = textPaint.fontMetrics
        c.drawText(value, x, top + lineHeight / 2 - (fm.ascent + fm.descent) / 2, textPaint)
    }

    private fun measure(value: String, size: Float, weight: Int, tracking: Float): Float {
        setUp(size, weight, tracking)
        return textPaint.measureText(value)
    }

    private fun setUp(size: Float, weight: Int, tracking: Float) {
        textPaint.textSize = size
        textPaint.fontVariationSettings = "'wght' $weight, 'opsz' 14"
        textPaint.letterSpacing = tracking / size
    }

    /** Light = white with a soft shadow; Dark = ink, no shadow. */
    private class Colors(ink: StickerInk) {
        private val light = ink == StickerInk.Light
        val main = if (light) StoicCameraColors.Text.toArgb() else StoicColors.Ink.toArgb()
        val soft = if (light) StoicCameraColors.StickerSoft.toArgb() else StoicColors.Muted.toArgb()
        val track = if (light) StoicCameraColors.StickerTrack.toArgb() else StoicColors.StickerTrack.toArgb()
        val barSoft = if (light) StoicCameraColors.StickerBarSoft.toArgb() else StoicColors.StickerBarSoft.toArgb()
        fun shadow(paint: Paint) {
            if (light) paint.setShadowLayer(6f, 0f, 1.5f, StoicCameraColors.StickerShadow.toArgb()) else paint.clearShadowLayer()
        }
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = inter }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    companion object {
        /** Every sticker is designed 300 units wide; heights from [size]. */
        const val STICKER_WIDTH = 300f
        private const val CENTER = STICKER_WIDTH / 2
        private const val REGULAR = 400
        private const val MEDIUM = 500
        private const val SEMIBOLD = 600
        private const val NOTE_SIZE = 14f
        private const val NOTE_LINE_HEIGHT = 18f
        /** The chart stickers' plot area (T5): x 10..290. */
        private const val CHART_LEFT = 10f
        private const val CHART_WIDTH = 280f
        /** An empty day on the Week chart. */
        private const val STUB = 3f
        private val WEEKDAYS = listOf("M", "T", "W", "T", "F", "S", "S")

        /** The hourglass S (viewBox 60×64), as in [TemplatePainter]; also drawn by [RecapPainter]. */
        internal val SYMBOL = Path().apply {
            moveTo(0f, 0f); lineTo(60f, 0f); lineTo(60f, 15f); lineTo(21f, 15f); lineTo(39f, 25f); lineTo(19f, 35f); lineTo(0f, 25f); close()
            moveTo(60f, 64f); lineTo(0f, 64f); lineTo(0f, 49f); lineTo(39f, 49f); lineTo(21f, 39f); lineTo(41f, 29f); lineTo(60f, 39f); close()
        }

    }
}
