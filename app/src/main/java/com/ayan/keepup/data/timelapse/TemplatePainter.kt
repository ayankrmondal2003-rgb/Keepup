package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.domain.model.PostTemplate
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.VideoTemplate
import java.util.Locale

/**
 * Draws a template's overlay over a 9:16 video (Figma "03 · Templates": Halo, Film, Flip,
 * Minimal) or a 4:5 photo (Figma "03b · Photo posts": Ledger, Split, Dial, Stamp): the readability gradient, the texts, the Halo dial, Film's
 * perforations, Flip's tiles and the Stoic logo. Everything else is the video itself.
 *
 * Positions are Figma's, in its 188×334 preview (Halo's numbers are read from the full
 * preview, the others scaled up from their 39.4 wide thumbnails), and scaled to the canvas:
 * the studio's preview, the template tiles and the 720×1280 exported video all use this.
 * Plain Android Canvas, so it works both on screen and in a Media3 overlay bitmap.
 */
class TemplatePainter(context: Context) {
    private val inter: Typeface = requireNotNull(ResourcesCompat.getFont(context, R.font.inter))

    /** Draws [template] over a canvas [width] px wide (height = width × 334 / 188). */
    fun draw(canvas: Canvas, template: VideoTemplate, content: TemplateContent, width: Float) {
        val s = width / DESIGN_WIDTH
        canvas.save()
        canvas.scale(s, s)
        when (template) {
            VideoTemplate.Halo -> halo(canvas, content)
            VideoTemplate.Film -> film(canvas, content)
            VideoTemplate.Flip -> flip(canvas, content)
            VideoTemplate.Minimal -> minimal(canvas, content)
        }
        canvas.restore()
    }

    /** Draws photo post [template] over a canvas [width] px wide (height = width × 320 / 256). */
    fun drawPost(canvas: Canvas, template: PostTemplate, content: TemplateContent, width: Float) {
        val s = width / POST_WIDTH
        canvas.save()
        canvas.scale(s, s)
        when (template) {
            PostTemplate.Ledger -> ledger(canvas, content)
            PostTemplate.Split -> split(canvas, content)
            PostTemplate.Dial -> dial(canvas, content)
            PostTemplate.Stamp -> stamp(canvas, content)
        }
        canvas.restore()
    }

    // ---- the four video templates (design units, 188×334) ----

    private fun halo(c: Canvas, t: TemplateContent) {
        gradient(c, floatArrayOf(0f, 0.38f, 0.61f, 1f), floatArrayOf(0.76f, 0.20f, 0.21f, 0.93f))
        text(c, t.title.caps(), CENTER_X, 24f, 9f, 11f, BOLD, 1.35f, CAPS, Paint.Align.CENTER, maxWidth = 160f)
        story(c, t, CENTER_X, bottom = 232f, maxWidth = 150f, align = Paint.Align.CENTER)
        // The dial: a 94 dp circle, 72 % dark fill, 1.4 dp pale green ring.
        fill.color = withAlpha(TEMPLATE_DARK, 0.72f)
        c.drawCircle(94f, 91f, 46.3f, fill)
        stroke.color = DIAL_RING
        stroke.strokeWidth = 1.4f
        c.drawCircle(94f, 91f, 46.3f, stroke)
        text(c, t.focusShort, CENTER_X, 70f, 25f, 29f, SEMIBOLD, -1.125f, WHITE, Paint.Align.CENTER)
        text(c, "FOCUS TIME", CENTER_X, 106f, 8f, 10f, BOLD, 0.92f, CAPS, Paint.Align.CENTER)
        divider(c, 20f, 240f, 148f)
        text(c, "PAUSES", 58f, 251f, 7.5f, 9f, BOLD, 0.57f, CAPS, Paint.Align.CENTER)
        text(c, t.pauses.toString(), 58f, 265f, 19f, 22f, SEMIBOLD, 0f, WHITE, Paint.Align.CENTER)
        text(c, "BREAK (MIN)", 130f, 251f, 7.5f, 9f, BOLD, 0.57f, CAPS, Paint.Align.CENTER)
        text(c, t.breakMinutes.toString(), 130f, 265f, 19f, 22f, SEMIBOLD, 0f, WHITE, Paint.Align.CENTER)
        logo(c, left = 64.65f, top = 299f, symbol = 16.571f, gap = 3.13f, size = 16.94f, lineHeight = 18.413f, tracking = -0.7365f)
    }

    private fun film(c: Canvas, t: TemplateContent) {
        gradient(c, floatArrayOf(0f, 0.40f, 0.58f, 1f), floatArrayOf(0.68f, 0.18f, 0.45f, 0.94f))
        // Perforations along the top and bottom edges, like a strip of film.
        fill.color = PERFORATION
        for (i in 0 until 10) {
            val x = 8f + i * 18f
            c.drawRoundRect(RectF(x, 9f, x + 8f, 12f), 1f, 1f, fill)
            c.drawRoundRect(RectF(x, 322f, x + 8f, 325f), 1f, 1f, fill)
        }
        text(c, "${t.category} / ${t.dateLabel}".caps(), 15f, 21f, 8f, 10f, BOLD, 1.35f, CAPS, maxWidth = 158f)
        story(c, t, 16f, bottom = 203f, maxWidth = 156f)
        text(c, "FOCUS TIME", 16f, 209f, 8f, 10f, BOLD, 1.35f, CAPS)
        text(c, t.focusClock, 15f, 226f, 29f, 34f, BOLD, -1.305f, WHITE)
        divider(c, 16f, 266f, 156f)
        text(c, "PAUSES", 17f, 274f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.pauses.toString(), 17f, 288f, 14f, 16f, SEMIBOLD, 0f, WHITE)
        text(c, "BREAK (MIN)", 94f, 274f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.breakMinutes.toString(), 94f, 288f, 14f, 16f, SEMIBOLD, 0f, WHITE)
        logo(c, left = 114f, top = 289f, symbol = 15.71f, gap = 2.97f, size = 16.07f, lineHeight = 17.46f, tracking = -0.7f)
    }

    private fun flip(c: Canvas, t: TemplateContent) {
        gradient(c, floatArrayOf(0f, 0.40f, 0.63f, 1f), floatArrayOf(0.83f, 0.48f, 0.19f, 0.84f))
        text(c, t.title.caps(), CENTER_X, 22f, 9f, 11f, BOLD, 1.35f, CAPS, Paint.Align.CENTER, maxWidth = 160f)
        story(c, t, CENTER_X, bottom = 245f, maxWidth = 150f, align = Paint.Align.CENTER)
        flipTile(c, 36f, t.flipHours)
        flipTile(c, 99f, t.flipMinutes)
        text(c, "FOCUS HOURS / MINUTES", CENTER_X, 115f, 7.5f, 9f, BOLD, 0.86f, CAPS, Paint.Align.CENTER)
        text(c, "PAUSES", 55.5f, 253f, 7.5f, 9f, BOLD, 0.57f, CAPS, Paint.Align.CENTER)
        text(c, t.pauses.toString(), 55.5f, 267f, 19f, 22f, SEMIBOLD, 0f, WHITE, Paint.Align.CENTER)
        text(c, "BREAK (MIN)", 132.5f, 253f, 7.5f, 9f, BOLD, 0.57f, CAPS, Paint.Align.CENTER)
        text(c, t.breakMinutes.toString(), 132.5f, 267f, 19f, 22f, SEMIBOLD, 0f, WHITE, Paint.Align.CENTER)
        logo(c, left = 64.65f, top = 299f, symbol = 16.571f, gap = 3.13f, size = 16.94f, lineHeight = 18.413f, tracking = -0.7365f)
    }

    private fun minimal(c: Canvas, t: TemplateContent) {
        gradient(c, floatArrayOf(0f, 0.36f, 0.63f, 1f), floatArrayOf(0.68f, 0.12f, 0.38f, 0.95f))
        text(c, t.title.caps(), 15f, 21f, 8f, 10f, BOLD, 1.35f, CAPS, maxWidth = 158f, keepEnd = " / ${t.dateLabel}".caps())
        story(c, t, 16f, bottom = 206f, maxWidth = 156f)
        text(c, "FOCUS TIME", 16f, 212f, 8f, 10f, BOLD, 1.35f, CAPS)
        text(c, t.focusShort, 13f, 226f, 40f, 46f, MEDIUM, -1.8f, WHITE)
        divider(c, 17f, 273f, 154f)
        text(c, "PAUSES", 17f, 282f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.pauses.toString(), 17f, 296f, 14f, 16f, SEMIBOLD, 0f, WHITE)
        text(c, "BREAK (MIN)", 88.5f, 282f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.breakMinutes.toString(), 88.5f, 296f, 14f, 16f, SEMIBOLD, 0f, WHITE)
        logo(c, left = 114f, top = 296f, symbol = 15.43f, gap = 2.92f, size = 15.77f, lineHeight = 17.14f, tracking = -0.69f)
    }

    // ---- the four photo post templates (design units, 256×320; Figma "03b") ----

    private fun ledger(c: Canvas, t: TemplateContent) {
        gradient(c, floatArrayOf(0f, 0.38f, 0.61f, 1f), floatArrayOf(0.76f, 0.20f, 0.21f, 0.93f), POST_WIDTH, POST_HEIGHT)
        text(c, "SESSION NOTES  /  ${t.dateLabel.caps()}", 18f, 20f, 8f, 10f, BOLD, 1.35f, CAPS)
        story(c, t, 19f, bottom = 173f, maxWidth = 218f)
        text(c, t.title.caps(), 19f, 179f, 8f, 10f, BOLD, 1.35f, CAPS, maxWidth = 218f)
        text(c, t.focusShort, 16f, 193f, 42f, 48f, SEMIBOLD, -1.89f, WHITE)
        text(c, "FOCUS TIME", 20f, 247f, 8f, 10f, BOLD, 1.35f, CAPS)
        text(c, "PAUSES", 147f, 244f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.pauses.toString(), 147f, 258f, 16f, 19f, SEMIBOLD, 0f, WHITE)
        text(c, "BREAK (MIN)", 195f, 244f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.breakMinutes.toString(), 195f, 258f, 16f, 19f, SEMIBOLD, 0f, WHITE)
        logo(c, left = 19f, top = 286f, symbol = 17.714f, gap = 3.346f, size = 18.108f, lineHeight = 19.683f, tracking = -0.7873f)
    }

    private fun split(c: Canvas, t: TemplateContent) {
        gradient(c, floatArrayOf(0f, 0.36f, 0.63f, 1f), floatArrayOf(0.68f, 0.12f, 0.38f, 0.95f), POST_WIDTH, POST_HEIGHT)
        text(c, t.title.caps(), 18f, 21f, 8f, 10f, BOLD, 1.35f, CAPS, maxWidth = 220f)
        story(c, t, 17f, bottom = 209f, maxWidth = 222f)
        divider(c, 16f, 217f, 224f)
        text(c, "FOCUS TIME", 17f, 232f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.focusShort, 17f, 246f, 19f, 22f, SEMIBOLD, 0f, WHITE)
        text(c, "PAUSES", 91f, 232f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.pauses.toString(), 91f, 246f, 19f, 22f, SEMIBOLD, 0f, WHITE)
        text(c, "BREAK (MIN)", 165f, 232f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.breakMinutes.toString(), 165f, 246f, 19f, 22f, SEMIBOLD, 0f, WHITE)
        logo(c, left = 17f, top = 280f, symbol = 19.143f, gap = 3.616f, size = 19.568f, lineHeight = 21.27f, tracking = -0.8508f)
    }

    private fun dial(c: Canvas, t: TemplateContent) {
        gradient(c, floatArrayOf(0f, 0.40f, 0.63f, 1f), floatArrayOf(0.83f, 0.48f, 0.19f, 0.84f), POST_WIDTH, POST_HEIGHT)
        text(c, t.title.caps(), 128f, 21f, 9f, 11f, BOLD, 1.18f, WHITE, Paint.Align.CENTER, maxWidth = 220f, keepEnd = "  /  ${t.dateLabel}".caps())
        story(c, t, 128f, bottom = 217f, maxWidth = 200f, align = Paint.Align.CENTER)
        // The analog dial: a 106 dp ring, then 24 dots every 15° (bigger at 12, 3, 6 and 9 o'clock).
        fill.color = POST_DIAL_FILL
        c.drawCircle(128f, 97f, 52.4f, fill)
        stroke.color = DIAL_RING
        stroke.strokeWidth = 1.2f
        c.drawCircle(128f, 97f, 52.4f, stroke)
        fill.color = POST_DIAL_TICK
        for (i in 0 until 24) {
            val angle = Math.toRadians(i * 15.0)
            val radius = if (i % 6 == 0) 1.5f else 0.85f
            c.drawCircle(128f + 46f * kotlin.math.sin(angle).toFloat(), 97f - 46f * kotlin.math.cos(angle).toFloat(), radius, fill)
        }
        text(c, t.focusShort, 128f, 80f, 25f, 29f, SEMIBOLD, -1.125f, WHITE, Paint.Align.CENTER)
        text(c, "FOCUS TIME", 128f, 108f, 7.5f, 9f, BOLD, 1f, CAPS, Paint.Align.CENTER)
        divider(c, 42f, 225f, 172f)
        text(c, "PAUSES", 87f, 239f, 7.5f, 9f, BOLD, 0.57f, CAPS, Paint.Align.CENTER)
        text(c, t.pauses.toString(), 87f, 253f, 19f, 22f, SEMIBOLD, 0f, WHITE, Paint.Align.CENTER)
        text(c, "BREAK (MIN)", 169f, 239f, 7.5f, 9f, BOLD, 0.57f, CAPS, Paint.Align.CENTER)
        text(c, t.breakMinutes.toString(), 169f, 253f, 19f, 22f, SEMIBOLD, 0f, WHITE, Paint.Align.CENTER)
        logo(c, left = 96.97f, top = 284f, symbol = 17.714f, gap = 3.346f, size = 18.108f, lineHeight = 19.683f, tracking = -0.7873f)
    }

    private fun stamp(c: Canvas, t: TemplateContent) {
        gradient(c, floatArrayOf(0f, 0.36f, 0.63f, 1f), floatArrayOf(0.68f, 0.12f, 0.38f, 0.95f), POST_WIDTH, POST_HEIGHT)
        // The translucent "stamp": 218×119, radius 2, with a 1 dp pale green border.
        val box = RectF(19.5f, 182.5f, 236.5f, 300.5f)
        fill.color = STAMP_FILL
        c.drawRoundRect(box, 2f, 2f, fill)
        stroke.color = STAMP_BORDER
        stroke.strokeWidth = 1f
        c.drawRoundRect(box, 2f, 2f, stroke)
        story(c, t, 21f, bottom = 175f, maxWidth = 214f)
        text(c, "${t.category} session  /  ${t.dateLabel}".caps(), 30f, 191f, 8f, 10f, BOLD, 1.35f, CAPS, maxWidth = 196f)
        text(c, t.focusShort, 28f, 207f, 29f, 34f, BOLD, -1.305f, WHITE)
        text(c, "FOCUS TIME", 33f, 250f, 8f, 10f, BOLD, 1.35f, CAPS)
        text(c, "PAUSES", 135f, 229f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.pauses.toString(), 135f, 243f, 17f, 20f, SEMIBOLD, 0f, WHITE)
        text(c, "BREAK (MIN)", 179f, 229f, 7.5f, 9f, BOLD, 0.57f, CAPS)
        text(c, t.breakMinutes.toString(), 179f, 243f, 17f, 20f, SEMIBOLD, 0f, WHITE)
        logo(c, left = 32f, top = 270f, symbol = 16.857f, gap = 3.184f, size = 17.232f, lineHeight = 18.73f, tracking = -0.7492f)
    }

    // ---- pieces ----

    /** The dark readability gradient over the whole frame (#15221B at the given opacities). */
    private fun gradient(c: Canvas, stops: FloatArray, alphas: FloatArray, width: Float = DESIGN_WIDTH, height: Float = DESIGN_HEIGHT) {
        val colors = IntArray(alphas.size) { withAlpha(TEMPLATE_DARK, alphas[it]) }
        fill.shader = LinearGradient(0f, 0f, 0f, height, colors, stops, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, width, height, fill)
        fill.shader = null
    }

    private fun divider(c: Canvas, left: Float, top: Float, width: Float) {
        fill.color = DIVIDER
        c.drawRect(left, top, left + width, top + 1f, fill)
    }

    /** One Flip tile: 54×51, radius 8, with its two digits and the seam across the middle. */
    private fun flipTile(c: Canvas, left: Float, digits: String) {
        fill.color = FLIP_TILE
        c.drawRoundRect(RectF(left, 52f, left + 54f, 103f), 8f, 8f, fill)
        text(c, digits, left + 27f, 60f, 29f, 34f, BOLD, -1.305f, WHITE, Paint.Align.CENTER)
        fill.color = FLIP_SEAM
        c.drawRect(left, 77f, left + 54f, 78f, fill)
    }

    /**
     * The Stoic lockup: the hourglass-S symbol (drawn at 66.7 % × 71.1 % of its square box,
     * as in the logo frame) and "Stoic" in Inter Medium, both white, centred on one line.
     */
    private fun logo(c: Canvas, left: Float, top: Float, symbol: Float, gap: Float, size: Float, lineHeight: Float, tracking: Float) {
        val rowHeight = maxOf(symbol, lineHeight)
        val boxTop = top + (rowHeight - symbol) / 2
        c.save()
        c.translate(left + symbol * SYMBOL_INSET_X, boxTop + symbol * SYMBOL_INSET_Y)
        c.scale(symbol * (1 - 2 * SYMBOL_INSET_X) / 60f, symbol * (1 - 2 * SYMBOL_INSET_Y) / 64f)
        fill.color = WHITE
        c.drawPath(SYMBOL, fill)
        c.restore()
        text(c, "Stoic", left + symbol + gap, top + (rowHeight - lineHeight) / 2, size, lineHeight, MEDIUM, tracking, WHITE)
    }

    /**
     * One line of text in a Figma text box: [top] is the box's top, [lineHeight] its height;
     * the glyphs are centred in it (as Figma and our Compose styles do). [x] is the left
     * edge, or the centre with [Paint.Align.CENTER].
     */
    private fun text(
        c: Canvas, value: String, x: Float, top: Float, size: Float, lineHeight: Float,
        weight: Int, tracking: Float, color: Int, align: Paint.Align = Paint.Align.LEFT,
        maxWidth: Float? = null,
        /** Always shown after [value] (" / 24 MAY"): only [value] is shortened to fit. */
        keepEnd: String = "",
    ) {
        val paint = textPaint
        paint.textSize = size
        paint.fontVariationSettings = "'wght' $weight, 'opsz' 14"
        paint.letterSpacing = tracking / size // Android measures letter spacing in ems
        paint.color = color
        paint.textAlign = align
        // A long title of the user's own shrinks a little, then is cut with "…" (T3).
        val shown = if (maxWidth != null) {
            TextFit.fitOneLine(paint, value, maxWidth, keepEnd)
        } else {
            value + keepEnd
        }
        val fm = paint.fontMetrics
        val baseline = top + lineHeight / 2 - (fm.ascent + fm.descent) / 2
        c.drawText(shown, x, baseline, paint)
    }

    /**
     * The story above each template's numbers, standing on [bottom] (one line sits as low as three
     * would end, so the gap to the numbers stays the same): the user's note (T3, up to three lines of
     * Medium 9/12 white, wrapped to [maxWidth]) and above it the journey (T4) in small capitals,
     * "DAY 47 OF JEE PREP · 32 DAYS TO GO". A soft shadow keeps both readable over a light video.
     */
    private fun story(c: Canvas, t: TemplateContent, x: Float, bottom: Float, maxWidth: Float, align: Paint.Align = Paint.Align.LEFT) {
        val paint = textPaint
        var top = bottom
        if (!t.note.isNullOrBlank()) {
            paint.textSize = NOTE_SIZE
            paint.fontVariationSettings = "'wght' $MEDIUM, 'opsz' 14"
            paint.letterSpacing = 0f
            paint.color = WHITE
            paint.textAlign = align
            val lines = TextFit.wrap(paint, t.note, maxWidth, NOTE_MAX_LINES)
            paint.setShadowLayer(2.5f, 0f, 0.6f, NOTE_SHADOW)
            val fm = paint.fontMetrics
            lines.forEachIndexed { i, line ->
                val lineTop = bottom - (lines.size - i) * NOTE_LINE_HEIGHT
                c.drawText(line, x, lineTop + NOTE_LINE_HEIGHT / 2 - (fm.ascent + fm.descent) / 2, paint)
            }
            paint.clearShadowLayer()
            top = bottom - lines.size * NOTE_LINE_HEIGHT - JOURNEY_GAP
        }
        val journey = t.journey ?: return
        paint.textSize = JOURNEY_SIZE
        paint.fontVariationSettings = "'wght' $BOLD, 'opsz' 14"
        paint.letterSpacing = JOURNEY_TRACKING / JOURNEY_SIZE
        paint.color = CAPS
        paint.textAlign = align
        // A long journey name shrinks, then is cut with "…"; the countdown always stays whole.
        val shown = TextFit.fitOneLine(paint, journey.caps(), maxWidth, keepEnd = t.countdown?.let { " · $it" }.orEmpty().caps())
        paint.setShadowLayer(2.5f, 0f, 0.6f, NOTE_SHADOW)
        val fm = paint.fontMetrics
        val lineTop = top - JOURNEY_LINE_HEIGHT
        c.drawText(shown, x, lineTop + JOURNEY_LINE_HEIGHT / 2 - (fm.ascent + fm.descent) / 2, paint)
        paint.clearShadowLayer()
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = inter }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private fun String.caps() = uppercase(Locale.ENGLISH)

    companion object {
        /** Figma's template preview: 188 × 334 (9:16). */
        const val DESIGN_WIDTH = 188f
        const val DESIGN_HEIGHT = 334f

        /** Figma's photo post preview: 256 × 320 (4:5). */
        const val POST_WIDTH = 256f
        const val POST_HEIGHT = 320f
        private const val CENTER_X = DESIGN_WIDTH / 2

        private const val MEDIUM = 500
        private const val NOTE_SIZE = 9f
        private const val NOTE_LINE_HEIGHT = 12f
        private const val NOTE_MAX_LINES = 3
        private const val JOURNEY_SIZE = 8f
        private const val JOURNEY_LINE_HEIGHT = 10f
        private const val JOURNEY_TRACKING = 1f
        private const val JOURNEY_GAP = 3f
        private const val SEMIBOLD = 600
        private const val BOLD = 700

        // Colours: the design-system tokens (StoicCameraColors), as ARGB ints for Canvas.
        private val TEMPLATE_DARK = StoicCameraColors.TemplateBase.toArgb()
        private val WHITE = StoicCameraColors.Text.toArgb()
        private val CAPS = StoicCameraColors.TemplateCaps.toArgb()
        private val DIVIDER = StoicCameraColors.TemplateDivider.toArgb()
        private val DIAL_RING = StoicCameraColors.DialRing.toArgb()
        private val FLIP_TILE = StoicCameraColors.FlipTile.toArgb()
        private val FLIP_SEAM = StoicCameraColors.FlipSeam.toArgb()
        private val PERFORATION = StoicCameraColors.FilmPerforation.toArgb()
        private val POST_DIAL_FILL = StoicCameraColors.PostDialFill.toArgb()
        private val POST_DIAL_TICK = StoicCameraColors.PostDialTick.toArgb()
        private val STAMP_FILL = StoicCameraColors.StampFill.toArgb()
        private val STAMP_BORDER = StoicCameraColors.StampBorder.toArgb()
        private val NOTE_SHADOW = StoicCameraColors.StickerShadow.toArgb()

        // The symbol sits 14.44 % in from the top and bottom, 16.67 % from the sides of its box.
        private const val SYMBOL_INSET_X = 0.1667f
        private const val SYMBOL_INSET_Y = 0.1444f

        /** The hourglass S (viewBox 60×64), from `ui design/stoic/assets/stoic_symbol.svg`. */
        private val SYMBOL = Path().apply {
            moveTo(0f, 0f); lineTo(60f, 0f); lineTo(60f, 15f); lineTo(21f, 15f); lineTo(39f, 25f); lineTo(19f, 35f); lineTo(0f, 25f); close()
            moveTo(60f, 64f); lineTo(0f, 64f); lineTo(0f, 49f); lineTo(39f, 49f); lineTo(21f, 39f); lineTo(41f, 29f); lineTo(60f, 39f); close()
        }

        private fun withAlpha(color: Int, alpha: Float): Int = ((alpha * 255).toInt() shl 24) or (color and 0xFFFFFF)
    }
}
