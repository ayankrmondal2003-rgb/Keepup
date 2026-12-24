package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.domain.model.DayGrid
import com.ayan.keepup.domain.model.RecapCard
import com.ayan.keepup.domain.model.RecapTone
import kotlin.math.ceil

/**
 * Draws the recap story cards (Phase 4 T9; not in Figma: proposed to the owner as phone stills).
 * Each card is designed [WIDTH]×[HEIGHT] units (9:16) and scaled to the canvas, so the page's
 * preview and the 1080×1920 PNG use the same code. Everything that matters sits between y 150 and
 * 520, clear of what Instagram draws over the top and bottom of a story.
 */
class RecapPainter(context: Context) {
    private val inter: Typeface = requireNotNull(ResourcesCompat.getFont(context, R.font.inter))

    /** Draws [card] into a canvas [width] px wide (and 16/9 of that tall). */
    fun draw(canvas: Canvas, card: RecapCard, width: Float) {
        val k = Palette(card.tone)
        canvas.save()
        canvas.scale(width / WIDTH, width / WIDTH)
        fill.color = k.background
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, fill)
        if (card !is RecapCard.Cover) topRow(canvas, card.corner, k)
        when (card) {
            is RecapCard.Cover -> cover(canvas, card, k)
            is RecapCard.Total -> total(canvas, card, k)
            is RecapCard.LongestSession -> longestSession(canvas, card, k)
            is RecapCard.TopCategory -> topCategory(canvas, card, k)
            is RecapCard.Trophies -> trophies(canvas, card, k)
            is RecapCard.FocusDays -> focusDays(canvas, card, k)
            is RecapCard.FocusBest -> focusBest(canvas, card, k)
            is RecapCard.Group -> group(canvas, card, k)
            is RecapCard.Summary -> summary(canvas, card, k)
        }
        canvas.restore()
    }

    // ---- cards (design units; content between x 30 and 330) ----

    /** The big logo, "YOUR MONTH IN FOCUS", "December" (or "2026"), the dates and the total. */
    private fun cover(c: Canvas, card: RecapCard.Cover, k: Palette) {
        logo(c, k, centerX = CENTER, top = 118f, symbol = 46f, textSize = 38f)
        fitted(c, card.overline, CENTER, 236f, 13f, 17f, SEMIBOLD, 2.2f, k.soft, CONTENT, Paint.Align.CENTER, minScale = 0.8f)
        // A year is four digits and can be bigger than a month's name.
        val year = card.title.all(Char::isDigit)
        val size = if (year) 128f else 84f
        val lineHeight = if (year) 132f else 96f
        fitted(c, card.title, CENTER, 258f, size, lineHeight, MEDIUM, -size * 0.04f, k.main, CONTENT, Paint.Align.CENTER, minScale = 0.55f)
        val spanTop = 258f + lineHeight + 8f
        fitted(c, card.span, CENTER, spanTop, 18f, 24f, REGULAR, 0f, k.soft, CONTENT, Paint.Align.CENTER)
        fill.color = k.accent
        c.drawRoundRect(CENTER - 20f, 436f, CENTER + 20f, 439f, 1.5f, 1.5f, fill)
        fitted(c, card.total, CENTER, 452f, 28f, 34f, MEDIUM, -0.8f, k.main, CONTENT, Paint.Align.CENTER)
    }

    /** "TOTAL FOCUS", the total, the sessions, how it compares, then a bar per day or month and the best one. */
    private fun total(c: Canvas, card: RecapCard.Total, k: Palette) {
        overline(c, "TOTAL FOCUS", k)
        bigNumber(c, card.total, 170f, 80f, 88f, k.main)
        fitted(c, card.line, LEFT, 262f, 17f, 22f, REGULAR, 0f, k.soft, CONTENT)
        card.comparison?.let { fitted(c, it, LEFT, 288f, 15f, 20f, SEMIBOLD, 0f, k.accent, CONTENT) }
        val top = 330f
        val height = 110f
        val slot = CONTENT / card.bars.size.coerceAtLeast(1)
        val barWidth = minOf(18f, slot * 0.62f)
        val most = card.bars.maxOrNull()?.takeIf { it > 0 } ?: 1L
        card.bars.forEachIndexed { i, seconds ->
            val left = LEFT + slot * i + (slot - barWidth) / 2
            val h = if (seconds <= 0) STUB else maxOf(STUB, height * seconds / most)
            val color = when {
                seconds <= 0 -> k.track
                i == card.best -> k.accent
                else -> k.bar
            }
            bar(c, left, top + height - h, barWidth, h, color)
            card.barLabels.getOrNull(i)?.takeIf { it.isNotEmpty() }?.let {
                text(c, it, left + barWidth / 2, top + height + 8f, 11f, 14f, MEDIUM, 0f, k.soft, Paint.Align.CENTER)
            }
        }
        card.note?.let { fitted(c, it, LEFT, 482f, 15f, 20f, MEDIUM, 0f, k.main, CONTENT) }
    }

    /** "YOUR LONGEST SESSION", its length in big numbers, its title and when it was. */
    private fun longestSession(c: Canvas, card: RecapCard.LongestSession, k: Palette) {
        overline(c, "YOUR LONGEST SESSION", k)
        bigNumber(c, card.time, 176f, 104f, 112f, k.main)
        fitted(c, card.title, LEFT, 304f, 26f, 32f, SEMIBOLD, -0.5f, k.main, CONTENT)
        fitted(c, card.line, LEFT, 342f, 17f, 22f, REGULAR, 0f, k.soft, CONTENT)
    }

    /** "MOST OF YOUR FOCUS WENT TO", the category, its share, then up to four categories as bars. */
    private fun topCategory(c: Canvas, card: RecapCard.TopCategory, k: Palette) {
        overline(c, "MOST OF YOUR FOCUS WENT TO", k)
        bigNumber(c, card.name, 170f, 68f, 76f, k.main)
        fitted(c, card.line, LEFT, 252f, 17f, 22f, REGULAR, 0f, k.soft, CONTENT)
        card.rows.take(MAX_CATEGORIES).forEachIndexed { i, row ->
            val y = 304f + i * 54f
            val time = measure(row.time, 15f, MEDIUM, 0f)
            fitted(c, row.name, LEFT, y, 15f, 20f, MEDIUM, 0f, k.main, CONTENT - time - 16f, minScale = 1f)
            text(c, row.time, LEFT + CONTENT, y, 15f, 20f, MEDIUM, 0f, k.soft, Paint.Align.RIGHT)
            bar(c, LEFT, y + 28f, CONTENT, 8f, k.barTrack)
            bar(c, LEFT, y + 28f, maxOf(8f, CONTENT * row.fraction.coerceIn(0f, 1f)), 8f, if (i == 0) k.accent else k.barFill)
        }
    }

    /** "NEW IN DECEMBER", "1 badge · 5 records", the badges' rings with their names, then the records. */
    private fun trophies(c: Canvas, card: RecapCard.Trophies, k: Palette) {
        overline(c, card.overline, k)
        fitted(c, card.title, LEFT, 170f, 36f, 42f, MEDIUM, -1.2f, k.main, CONTENT)
        var y = 236f
        val badges = card.badges.take(MAX_BADGES)
        if (badges.isNotEmpty()) {
            val slot = 75f
            val start = CENTER - badges.size * slot / 2
            badges.forEachIndexed { i, (ring, name) ->
                val cx = start + slot * i + slot / 2
                stroke.color = k.accent
                stroke.strokeWidth = 2.5f
                c.drawCircle(cx, y + 28f, 28f, stroke)
                fitted(c, ring, cx, y + 16f, 20f, 24f, MEDIUM, -0.6f, k.main, 44f, Paint.Align.CENTER, minScale = 0.6f)
                fitted(c, name, cx, y + 64f, 11f, 14f, MEDIUM, 0f, k.soft, slot - 4f, Paint.Align.CENTER, minScale = 0.8f)
            }
            y += 100f
        }
        val records = card.records.take(MAX_RECORDS)
        records.forEachIndexed { i, (name, value) ->
            val width = measure(value, 15f, SEMIBOLD, 0f)
            fitted(c, name, LEFT, y + 7f, 15f, 20f, REGULAR, 0f, k.soft, CONTENT - width - 16f, minScale = 1f)
            text(c, value, LEFT + CONTENT, y + 7f, 15f, 20f, SEMIBOLD, 0f, k.main, Paint.Align.RIGHT)
            if (i < records.lastIndex) {
                fill.color = k.track
                c.drawRect(LEFT, y + 34f, LEFT + CONTENT, y + 35f, fill)
            }
            y += 34f
        }
    }

    /** "DAYS YOU FOCUSED", the count, "out of 31", the longest streak, then every day as a square. */
    private fun focusDays(c: Canvas, card: RecapCard.FocusDays, k: Palette) {
        overline(c, "DAYS YOU FOCUSED", k)
        bigNumber(c, card.days, 170f, 80f, 88f, k.main)
        fitted(c, card.line, LEFT, 262f, 17f, 22f, REGULAR, 0f, k.soft, CONTENT)
        card.streak?.let { fitted(c, it, LEFT, 288f, 15f, 20f, SEMIBOLD, 0f, k.accent, CONTENT) }
        when (val grid = card.grid) {
            is DayGrid.Calendar -> calendar(c, grid, 330f, k)
            is DayGrid.Year -> yearGrid(c, grid, 330f, k)
            is DayGrid.Week -> weekRow(c, grid, 330f, k)
        }
    }

    /** A week (step 19): seven tall squares, Monday first, with the weekday above and the date inside. */
    private fun weekRow(c: Canvas, grid: DayGrid.Week, top: Float, k: Palette) {
        val pitch = CONTENT / 7
        val cell = pitch - 6f
        grid.levels.forEachIndexed { i, level ->
            val left = LEFT + pitch * i + (pitch - cell) / 2
            text(c, WEEKDAYS[i], left + cell / 2, top, 11f, 14f, MEDIUM, 0f, k.soft, Paint.Align.CENTER)
            square(c, left, top + 22f, cell, 64f, level, radius = 8f)
            val future = level == DayGrid.FUTURE
            text(c, "${grid.dates.getOrElse(i) { 0 }}", left + cell / 2, top + 22f, 14f, 64f, MEDIUM, 0f, if (future) k.faint else k.main, Paint.Align.CENTER)
        }
    }

    /**
     * A study group's week (step 19): "STUDY GROUP · 6 MEMBERS", its name, the total, "of 60h together",
     * a bar filled to the total with the user's part first, the legend, then the user's place and the goal.
     */
    private fun group(c: Canvas, card: RecapCard.Group, k: Palette) {
        overline(c, card.overline, k)
        fitted(c, card.name, LEFT, 170f, 36f, 42f, MEDIUM, -1.2f, k.main, CONTENT, minScale = 0.6f)
        bigNumber(c, card.total, 226f, 72f, 80f, k.main)
        fitted(c, card.line, LEFT, 308f, 17f, 22f, REGULAR, 0f, k.soft, CONTENT)
        val barTop = 352f
        bar(c, LEFT, barTop, CONTENT, 12f, k.barTrack)
        if (card.filled > 0f) bar(c, LEFT, barTop, maxOf(12f, CONTENT * card.filled), 12f, k.barFill)
        if (card.mine > 0f) bar(c, LEFT, barTop, maxOf(12f, CONTENT * card.mine), 12f, k.accent)
        card.legend.take(2).forEachIndexed { i, entry ->
            val y = barTop + 28f + i * 24f
            fill.color = if (i == 0) k.accent else k.barFill
            c.drawCircle(LEFT + 5f, y + 10f, 5f, fill)
            fitted(c, entry, LEFT + 18f, y, 15f, 20f, MEDIUM, 0f, k.main, CONTENT - 18f)
        }
        var y = 444f
        card.rows.take(2).forEachIndexed { i, (name, value) ->
            val width = measure(value, 15f, SEMIBOLD, 0f)
            fitted(c, name, LEFT, y + 7f, 15f, 20f, REGULAR, 0f, k.soft, CONTENT - width - 16f, minScale = 1f)
            text(c, value, LEFT + CONTENT, y + 7f, 15f, 20f, SEMIBOLD, 0f, k.main, Paint.Align.RIGHT)
            if (i < card.rows.size - 1) {
                fill.color = k.track
                c.drawRect(LEFT, y + 34f, LEFT + CONTENT, y + 35f, fill)
            }
            y += 34f
        }
    }

    /** A month, Monday first, with each day's number in its square. */
    private fun calendar(c: Canvas, grid: DayGrid.Calendar, top: Float, k: Palette) {
        val pitch = CONTENT / 7
        val cell = pitch - 4.8f
        WEEKDAYS.forEachIndexed { i, letter ->
            text(c, letter, LEFT + pitch * i + pitch / 2, top, 11f, 14f, MEDIUM, 0f, k.soft, Paint.Align.CENTER)
        }
        val rows = ceil((grid.offset + grid.levels.size) / 7.0).toInt()
        val rowPitch = if (rows > 5) 28f else 32f
        grid.levels.forEachIndexed { i, level ->
            val slot = grid.offset + i
            val left = LEFT + pitch * (slot % 7) + (pitch - cell) / 2
            val y = top + 20f + rowPitch * (slot / 7)
            square(c, left, y, cell, rowPitch - 4f, level, radius = 6f)
            val future = level == DayGrid.FUTURE
            text(c, "${i + 1}", left + cell / 2, y, 10f, rowPitch - 4f, MEDIUM, 0f, if (future) k.faint else k.main, Paint.Align.CENTER)
        }
    }

    /** A year as twelve rows (January on top), a small square per day. */
    private fun yearGrid(c: Canvas, grid: DayGrid.Year, top: Float, k: Palette) {
        val labels = 16f
        val pitch = (CONTENT - labels) / 31
        val cell = pitch * 0.8f
        val rowPitch = 14f
        grid.months.forEachIndexed { m, days ->
            val y = top + rowPitch * m
            text(c, MONTH_LETTERS[m], LEFT, y, 10f, rowPitch - 3f, MEDIUM, 0f, k.soft, Paint.Align.LEFT)
            days.forEachIndexed { d, level -> square(c, LEFT + labels + pitch * d, y, cell, rowPitch - 3.5f, level, radius = 2f) }
        }
    }

    /** "YOU FOCUS BEST ON", the weekday, the hours, and the weekday × hour grid (as on Productivity, T8). */
    private fun focusBest(c: Canvas, card: RecapCard.FocusBest, k: Palette) {
        overline(c, "YOU FOCUS BEST ON", k)
        bigNumber(c, card.day, 170f, 68f, 76f, k.main)
        fitted(c, card.window, LEFT, 248f, 40f, 48f, MEDIUM, -1.4f, k.accent, CONTENT)
        val top = 326f
        val letters = 16f
        val pitch = (CONTENT - letters) / 24
        val cell = pitch - 1.8f
        val rowPitch = 15f
        for (day in 0 until 7) {
            val y = top + rowPitch * day
            text(c, WEEKDAYS[day], LEFT, y, 10f, rowPitch - 2.5f, MEDIUM, 0f, k.soft, Paint.Align.LEFT)
            for (hour in 0 until 24) {
                square(c, LEFT + letters + pitch * hour, y, cell, rowPitch - 2.5f, card.levels.getOrElse(day * 24 + hour) { 0 }, radius = 2.5f)
            }
        }
        listOf(0 to "12 am", 6 to "6 am", 12 to "12 pm", 18 to "6 pm").forEach { (hour, label) ->
            text(c, label, LEFT + letters + pitch * hour, top + rowPitch * 7 + 6f, 10f, 13f, MEDIUM, 0f, k.soft, Paint.Align.LEFT)
        }
        fitted(c, "Each square is an hour of your week.", LEFT, 476f, 14f, 18f, REGULAR, 0f, k.soft, CONTENT)
    }

    /** "DECEMBER 2026", "My month in focus", then six labelled numbers in two columns. */
    private fun summary(c: Canvas, card: RecapCard.Summary, k: Palette) {
        overline(c, card.overline, k)
        fitted(c, card.title, LEFT, 170f, 36f, 42f, MEDIUM, -1.2f, k.main, CONTENT)
        val column = (CONTENT - 20f) / 2
        card.cells.take(6).forEachIndexed { i, cell ->
            val x = LEFT + (i % 2) * (column + 20f)
            val y = 240f + (i / 2) * 88f
            if (i >= 2 && i % 2 == 0) {
                fill.color = k.track
                c.drawRect(LEFT, y - 14f, LEFT + CONTENT, y - 13f, fill)
            }
            fitted(c, cell.label, x, y, 10f, 13f, SEMIBOLD, 1.4f, k.soft, column, minScale = 0.8f)
            fitted(c, cell.value, x, y + 17f, 28f, 34f, MEDIUM, -0.8f, k.main, column, minScale = 0.6f)
            cell.sub?.let { fitted(c, it, x, y + 52f, 13f, 17f, REGULAR, 0f, k.soft, column) }
        }
    }

    // ---- parts ----

    /** The small logo top left and the month or year top right, on every card but the cover. */
    private fun topRow(c: Canvas, corner: String, k: Palette) {
        logo(c, k, left = LEFT, top = 92f, symbol = 20f, textSize = 17f)
        text(c, corner, LEFT + CONTENT, 92f, 11f, 20f, SEMIBOLD, 1.6f, k.soft, Paint.Align.RIGHT)
    }

    private fun overline(c: Canvas, value: String, k: Palette) =
        fitted(c, value, LEFT, 150f, 12f, 15f, SEMIBOLD, 1.8f, k.soft, CONTENT, minScale = 0.8f)

    /** A card's big number or word, shrunk to fit the width. */
    private fun bigNumber(c: Canvas, value: String, top: Float, size: Float, lineHeight: Float, color: Int) =
        fitted(c, value, LEFT, top, size, lineHeight, MEDIUM, -size * 0.035f, color, CONTENT, minScale = 0.5f)

    /** A rounded square of a day or hour: a colour step (0–4), or an outline for one still to come. */
    private fun square(c: Canvas, left: Float, top: Float, width: Float, height: Float, level: Int, radius: Float) {
        if (level == DayGrid.FUTURE) {
            stroke.color = StoicColors.ChartGuide.toArgb()
            stroke.strokeWidth = 1f
            c.drawRoundRect(left + 0.5f, top + 0.5f, left + width - 0.5f, top + height - 0.5f, radius, radius, stroke)
            return
        }
        fill.color = LEVELS[level.coerceIn(0, LEVELS.lastIndex)]
        c.drawRoundRect(left, top, left + width, top + height, radius, radius, fill)
    }

    private fun bar(c: Canvas, left: Float, top: Float, width: Float, height: Float, color: Int) {
        fill.color = color
        val r = minOf(4f, height / 2, width / 2)
        c.drawRoundRect(left, top, left + width, top + height, r, r, fill)
    }

    /** The Stoic logo: the hourglass S and "Stoic", from [left] or centred on [centerX]. */
    private fun logo(c: Canvas, k: Palette, top: Float, symbol: Float, textSize: Float, left: Float? = null, centerX: Float? = null) {
        val gap = symbol * 0.19f
        val tracking = textSize * -0.0435f
        val word = measure("Stoic", textSize, MEDIUM, tracking)
        val x = left ?: ((centerX ?: CENTER) - (symbol + gap + word) / 2)
        c.save()
        c.translate(x + symbol * 0.1667f, top + symbol * 0.1444f)
        c.scale(symbol * (1 - 2 * 0.1667f) / 60f, symbol * (1 - 2 * 0.1444f) / 64f)
        fill.color = k.logo
        c.drawPath(StickerPainter.SYMBOL, fill)
        c.restore()
        text(c, "Stoic", x + symbol + gap, top + (symbol - textSize * 1.087f) / 2, textSize, textSize * 1.087f, MEDIUM, tracking, k.logo, Paint.Align.LEFT)
    }

    /** [value] on one line: shrunk down to [minScale] to fit [maxWidth], then cut with "…". */
    private fun fitted(
        c: Canvas, value: String, x: Float, top: Float, size: Float, lineHeight: Float, weight: Int, tracking: Float,
        color: Int, maxWidth: Float, align: Paint.Align = Paint.Align.LEFT, minScale: Float = 0.85f,
    ) {
        setUp(size, weight, tracking)
        val shown = TextFit.fitOneLine(textPaint, value, maxWidth, minScale = minScale)
        val used = textPaint.textSize
        text(c, shown, x, top, used, lineHeight, weight, tracking * used / size, color, align)
    }

    private fun text(
        c: Canvas, value: String, x: Float, top: Float, size: Float, lineHeight: Float,
        weight: Int, tracking: Float, color: Int, align: Paint.Align = Paint.Align.LEFT,
    ) {
        setUp(size, weight, tracking)
        textPaint.color = color
        textPaint.textAlign = align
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

    /** The card's colours, all Stoic tokens: light text on the dark tones, ink on the light ones. */
    private class Palette(tone: RecapTone) {
        private val dark = tone == RecapTone.Dark || tone == RecapTone.Deep
        val background = when (tone) {
            RecapTone.Dark -> StoicColors.PrimaryDark
            RecapTone.Deep -> StoicCameraColors.TemplateBase
            RecapTone.Light -> StoicColors.Background
            RecapTone.Tint -> StoicColors.Tint
        }.toArgb()
        val main = (if (dark) StoicCameraColors.Text else StoicColors.Ink).toArgb()
        val soft = (if (dark) StoicCameraColors.TemplateCaps else StoicColors.Muted).toArgb()
        val faint = (if (dark) StoicCameraColors.StickerTrack else StoicColors.TextFaint).toArgb()
        val accent = (if (dark) StoicCameraColors.DialRing else StoicColors.Primary).toArgb()
        val track = (if (dark) StoicCameraColors.StickerTrack else StoicColors.ChartGuide).toArgb()
        val bar = (if (dark) StoicCameraColors.StickerBarSoft else StoicColors.ChartBar).toArgb()
        val barTrack = (if (dark) StoicCameraColors.StickerTrack else StoicColors.ProgressTrack).toArgb()
        val barFill = (if (dark) StoicCameraColors.StickerBarSoft else StoicColors.ProgressFill).toArgb()
        val logo = (if (dark) StoicCameraColors.Text else StoicColors.Primary).toArgb()
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = inter }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    companion object {
        /** Every card is designed 360×640 units (9:16). */
        const val WIDTH = 360f
        const val HEIGHT = 640f

        /** The exported PNG: 1080×1920, a full-screen story. */
        const val PNG_WIDTH = 1080
        const val PNG_HEIGHT = 1920

        private const val LEFT = 30f
        private const val CONTENT = 300f
        private const val CENTER = WIDTH / 2
        private const val STUB = 3f
        private const val REGULAR = 400
        private const val MEDIUM = 500
        private const val SEMIBOLD = 600
        private const val MAX_CATEGORIES = 4
        private const val MAX_BADGES = 4
        private const val MAX_RECORDS = 5
        private val WEEKDAYS = listOf("M", "T", "W", "T", "F", "S", "S")
        private val MONTH_LETTERS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

        /** The colour steps of the day and hour squares: Productivity's Activity colours. */
        private val LEVELS = StoicColors.ActivityLevels.map { it.toArgb() }
    }
}
