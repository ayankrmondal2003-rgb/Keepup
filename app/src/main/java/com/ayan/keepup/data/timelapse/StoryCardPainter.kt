package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.domain.model.RecapStyle
import kotlin.math.max
import kotlin.math.min

/** Same shadow as the Recap screen's Minimal time (see `FocusType`/RecapScreen). */
private val MinimalShadow = FocusColors.Ink.copy(alpha = 0.45f)

/**
 * Draws the exported story frame (720×1280): the Recap polaroid from 04_Recap.html on the
 * paper background, scaled up ×[SCALE] (1 CSS px = 1.9 px), with its tape, caption and the
 * chosen style; above it the Recap's date line and title, below it a stats line and
 * "made with Keepup" (owner's design, 13 Dec). The video goes in the polaroid's photo area.
 * All of it is centred in Instagram's safe band ([SAFE_TOP]..[SAFE_BOTTOM]).
 *
 * Used twice, so they always match: [drawCard] makes the overlay laid over the video in
 * the export (with a see-through hole where the photo is), and [drawStill] makes a
 * preview image from one video frame.
 */
class StoryCardPainter(context: Context) {

    /** What to write on the card. Texts the chosen [style] doesn't show are ignored. */
    data class Content(
        /** "sat 12 dec · 2:10 to 4:10 pm" */
        val dateLine: String,
        /** "A lovely two hours", with [titleAccent] ("lovely") in italic sage. */
        val title: String,
        val titleAccent: String,
        /** "2h 00m · exam prep · day 7 in a row" */
        val statsLine: String,
        val caption: String,
        /** The polaroid paper (the Recap's frame colour), as ARGB. */
        val paperColor: Int,
        /** The tape's pastel for that paper (`RecapFrame.tapeColor()`), as ARGB; drawn at 80%. */
        val tapeColor: Int,
        val style: RecapStyle,
        val minimalText: String,
        val journalText: String,
    )

    private val caveat: Typeface = requireNotNull(ResourcesCompat.getFont(context, R.font.caveat))
    private val fraunces: Typeface = requireNotNull(ResourcesCompat.getFont(context, R.font.fraunces))
    private val frauncesItalic: Typeface = requireNotNull(ResourcesCompat.getFont(context, R.font.fraunces_italic))
    private val inter: Typeface = requireNotNull(ResourcesCompat.getFont(context, R.font.inter))

    /**
     * Output px per CSS px for the card being drawn: [SCALE], or less when a long (two-line)
     * caption would push the texts out of the safe band. Set by [geometry]; one card at a time.
     */
    private var scale = SCALE

    private fun px(css: Float) = css * scale
    private fun px(css: Int) = css * scale

    /** Where the photo sits, before the polaroid's 1.5° turn (which is around [pivotX], [pivotY]). */
    class Geometry(
        val polaroid: RectF,
        val photo: RectF,
        val pivotX: Float,
        val pivotY: Float,
        internal val caption: StaticLayout,
        /** Baselines of the texts above and below the polaroid. */
        internal val dateBaseline: Float,
        internal val titleBaseline: Float,
        internal val titleScale: Float,
        internal val statsBaseline: Float,
        internal val madeWithBaseline: Float,
        /** Top of the first text and bottom of the last, for checking the safe band. */
        val contentTop: Float,
        val contentBottom: Float,
        internal val scale: Float,
    ) {
        /**
         * Where the video is drawn: the photo plus 1 px all round, tucked under the paper,
         * so the smoothed (turned) edge of the hole never shows a dark seam.
         */
        val videoRect: RectF get() = RectF(photo.left - 1, photo.top - 1, photo.right + 1, photo.bottom + 1)
    }

    fun geometry(content: Content): Geometry {
        scale = SCALE
        var g = layOut(content)
        val band = SAFE_BOTTOM - SAFE_TOP
        if (g.contentBottom - g.contentTop > band) {
            scale = SCALE * band / (g.contentBottom - g.contentTop) * 0.99f
            g = layOut(content)
        }
        return g
    }

    private fun layOut(content: Content): Geometry {
        val caption = StaticLayout.Builder
            .obtain(content.caption, 0, content.caption.length, caveatPaint(22f, FocusColors.Ink.toArgb()), px(PHOTO_W).toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        // CSS: border 1 + padding 10 / photo 268×270 / caption padding 6 top, 10 bottom / border 1.
        val width = px(1 + 10 + PHOTO_W + 10 + 1)
        val height = px(1 + 10 + PHOTO_H + 6) + caption.height + px(10 + 1)

        // The column, top to bottom (line boxes from the fonts' own metrics):
        val date = interPaint(12f, 0).fontMetrics
        val titleScale = titleFit(content)
        val title = titlePaint(fraunces, titleScale, 0).fontMetrics
        val stats = interPaint(13f, 0).fontMetrics
        val made = caveatPaint(18f, 0).fontMetrics
        val dateH = date.descent - date.ascent
        val titleH = title.descent - title.ascent
        val statsH = stats.descent - stats.ascent
        val madeH = made.descent - made.ascent
        val total = dateH + px(2f) + titleH + px(GAP_ABOVE) + height + px(GAP_BELOW) + statsH + px(2f) + madeH

        // Centred on the whole frame (it looked high centred in the safe band, whose bottom
        // margin is bigger), but never outside the safe band.
        var y = ((HEIGHT - total) / 2).coerceIn(SAFE_TOP, maxOf(SAFE_TOP, SAFE_BOTTOM - total))
        val contentTop = y
        val dateBaseline = y - date.ascent
        y += dateH + px(2f)
        val titleBaseline = y - title.ascent
        y += titleH + px(GAP_ABOVE)
        val left = (WIDTH - width) / 2
        val polaroid = RectF(left, y, left + width, y + height)
        y += height + px(GAP_BELOW)
        val statsBaseline = y - stats.ascent
        y += statsH + px(2f)
        val madeWithBaseline = y - made.ascent
        y += madeH

        val photo = RectF(left + px(11f), polaroid.top + px(11f), left + px(11 + PHOTO_W), polaroid.top + px(11 + PHOTO_H))
        return Geometry(
            polaroid, photo, polaroid.centerX(), polaroid.centerY(), caption,
            dateBaseline, titleBaseline, titleScale, statsBaseline, madeWithBaseline, contentTop, y, scale,
        )
    }

    /** Title size factor: 1, or smaller if the title would be wider than the text column. */
    private fun titleFit(content: Content): Float {
        val width = titleWidth(content, 1f)
        return if (width <= TEXT_WIDTH) 1f else TEXT_WIDTH / width
    }

    private fun titleParts(content: Content): Triple<String, String, String> {
        val i = content.title.indexOf(content.titleAccent)
        if (content.titleAccent.isEmpty() || i < 0) return Triple(content.title, "", "")
        return Triple(content.title.substring(0, i), content.titleAccent, content.title.substring(i + content.titleAccent.length))
    }

    private fun titleWidth(content: Content, scale: Float): Float {
        val (before, accent, after) = titleParts(content)
        val plain = titlePaint(fraunces, scale, 0)
        return plain.measureText(before) + titlePaint(frauncesItalic, scale, 0).measureText(accent) + plain.measureText(after)
    }

    /** Date line, title (italic accent word), stats line and "made with Keepup", centred. */
    private fun drawTexts(canvas: Canvas, content: Content, g: Geometry) {
        val date = interPaint(12f, FocusColors.Muted.toArgb()).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(content.dateLine, WIDTH / 2, g.dateBaseline, date)

        val (before, accent, after) = titleParts(content)
        val plain = titlePaint(fraunces, g.titleScale, FocusColors.Ink.toArgb())
        val italic = titlePaint(frauncesItalic, g.titleScale, FocusColors.Sage.toArgb())
        var x = (WIDTH - titleWidth(content, g.titleScale)) / 2
        canvas.drawText(before, x, g.titleBaseline, plain)
        x += plain.measureText(before)
        canvas.drawText(accent, x, g.titleBaseline, italic)
        x += italic.measureText(accent)
        canvas.drawText(after, x, g.titleBaseline, plain)

        val stats = interPaint(13f, FocusColors.InkSoft.toArgb()).apply { textAlign = Paint.Align.CENTER }
        val statsText = TextUtils.ellipsize(content.statsLine, stats, TEXT_WIDTH, TextUtils.TruncateAt.END).toString()
        canvas.drawText(statsText, WIDTH / 2, g.statsBaseline, stats)
        val made = caveatPaint(18f, FocusColors.Muted.toArgb()).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("made with Keepup", WIDTH / 2, g.madeWithBaseline, made)
    }

    /**
     * Everything but the video, on a transparent [WIDTH]×[HEIGHT] canvas: the photo area is
     * left see-through so the video shows. Clock text changes every frame: see [drawClock].
     */
    fun drawCard(canvas: Canvas, content: Content, g: Geometry = geometry(content)) {
        scale = g.scale
        canvas.drawColor(FocusColors.Background.toArgb())
        drawTexts(canvas, content, g)
        canvas.save()
        canvas.rotate(ROTATION, g.pivotX, g.pivotY)

        // Polaroid paper with its 1 px border, then cut the photo hole out of everything.
        canvas.drawRect(g.polaroid, fill(FocusColors.Border.toArgb()))
        canvas.drawRect(inset(g.polaroid, px(1f)), fill(content.paperColor))
        canvas.drawRect(g.photo, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })

        // Caption under the photo.
        canvas.save()
        canvas.translate(g.photo.left, g.photo.bottom + px(6f))
        g.caption.draw(canvas)
        canvas.restore()

        // Washi tape: 60×18, 104 from the padding box's left, 9 above it, turned 4°.
        val tapeLeft = g.polaroid.left + px(1 + 104f)
        val tapeTop = g.polaroid.top + px(1 - 9f)
        val tape = RectF(tapeLeft, tapeTop, tapeLeft + px(60f), tapeTop + px(18f))
        canvas.save()
        canvas.rotate(4f, tape.centerX(), tape.centerY())
        canvas.drawRect(tape, fill(FocusColors.tape(androidx.compose.ui.graphics.Color(content.tapeColor)).toArgb()))
        canvas.restore()

        when (content.style) {
            RecapStyle.Minimal -> drawMinimal(canvas, g, content.minimalText)
            RecapStyle.Journal -> drawJournal(canvas, g, content.journalText)
            RecapStyle.Clock, RecapStyle.None -> Unit
        }
        canvas.restore()
    }

    /** The Clock style's pill (top right of the photo), drawn per frame over [drawCard]'s output. */
    fun drawClock(canvas: Canvas, g: Geometry, text: String) {
        scale = g.scale
        canvas.save()
        canvas.rotate(ROTATION, g.pivotX, g.pivotY)
        val paint = frauncesPaint(15f, FocusColors.Ink.toArgb())
        val fm = paint.fontMetrics
        val w = paint.measureText(text) + px(20f)
        val h = (fm.descent - fm.ascent) + px(8f)
        val right = g.photo.right - px(10f)
        val top = g.photo.top + px(10f)
        val pill = RectF(right - w, top, right, top + h)
        canvas.drawRoundRect(pill, h / 2, h / 2, fill(FocusColors.Card.copy(alpha = 0xE6 / 255f).toArgb()))
        canvas.drawText(text, pill.left + px(10f), pill.top + px(4f) - fm.ascent, paint)
        canvas.restore()
    }

    /** A preview of one exported frame: [frame] cropped into the photo, then the card on top. */
    fun drawStill(frame: Bitmap, content: Content, clockText: String?): Bitmap {
        val out = Bitmap.createBitmap(WIDTH.toInt(), HEIGHT.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val g = geometry(content)
        canvas.drawColor(android.graphics.Color.BLACK)
        canvas.save()
        canvas.rotate(ROTATION, g.pivotX, g.pivotY)
        canvas.drawBitmap(frame, centerCrop(frame.width, frame.height, g.photo.width() / g.photo.height()), g.videoRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
        val card = Bitmap.createBitmap(WIDTH.toInt(), HEIGHT.toInt(), Bitmap.Config.ARGB_8888)
        drawCard(Canvas(card), content, g)
        canvas.drawBitmap(card, 0f, 0f, null)
        if (content.style == RecapStyle.Clock && clockText != null) drawClock(canvas, g, clockText)
        return out
    }

    private fun drawMinimal(canvas: Canvas, g: Geometry, text: String) {
        // Fraunces 26 white, centred, its line box 14 above the photo's bottom; a soft ink
        // shadow keeps it readable on bright photos.
        val paint = frauncesPaint(26f, FocusColors.White.toArgb()).apply {
            textAlign = Paint.Align.CENTER
            setShadowLayer(px(MINIMAL_SHADOW_BLUR), 0f, px(MINIMAL_SHADOW_Y), MinimalShadow.toArgb())
        }
        canvas.drawText(text, g.photo.centerX(), g.photo.bottom - px(14f) - paint.fontMetrics.descent, paint)
    }

    private fun drawJournal(canvas: Canvas, g: Geometry, text: String) {
        // Butter sticker 10 from the photo's left and bottom, padding 6/10, Caveat 19, turned −3°.
        val paint = caveatPaint(19f, FocusColors.Ink.toArgb())
        val fm = paint.fontMetrics
        val maxText = g.photo.width() - px(20f + 20f)
        val shown = TextUtils.ellipsize(text, paint, maxText, TextUtils.TruncateAt.END).toString()
        val w = paint.measureText(shown) + px(20f)
        val h = (fm.descent - fm.ascent) + px(12f)
        val sticker = RectF(g.photo.left + px(10f), g.photo.bottom - px(10f) - h, g.photo.left + px(10f) + w, g.photo.bottom - px(10f))
        canvas.save()
        canvas.rotate(-3f, sticker.centerX(), sticker.centerY())
        canvas.drawRect(sticker, fill(FocusColors.Butter.toArgb()))
        canvas.drawText(shown, sticker.left + px(10f), sticker.top + px(6f) - fm.ascent, paint)
        canvas.restore()
    }

    // Caveat only ships weights 500/600; unset CSS weight renders as 500 (see CLAUDE.md).
    private fun caveatPaint(sizeCss: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = caveat
        fontVariationSettings = "'wght' 500"
        textSize = px(sizeCss)
        this.color = color
    }

    // Recap title: Fraunces 28 (TitleRecap), regular or italic, weight 400.
    private fun titlePaint(face: Typeface, scale: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        fontVariationSettings = "'wght' 400, 'opsz' 28"
        textSize = px(28f) * scale
        this.color = color
    }

    private fun interPaint(sizeCss: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = inter
        fontVariationSettings = "'wght' 400"
        textSize = px(sizeCss)
        this.color = color
    }

    // The Fraunces file defaults to weight 900: always pass 400, and the optical size the
    // browser would use for this CSS size.
    private fun frauncesPaint(sizeCss: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fraunces
        fontVariationSettings = "'wght' 400, 'opsz' ${sizeCss.coerceIn(9f, 144f)}"
        textSize = px(sizeCss)
        this.color = color
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun inset(r: RectF, by: Float) = RectF(r.left + by, r.top + by, r.right - by, r.bottom - by)

    companion object {
        const val WIDTH = 720f
        const val HEIGHT = 1280f
        /**
         * Output px per CSS px: the 290-px-wide mockup polaroid becomes 522 px of 720. (Smaller
         * than 2.2 so the texts above and below fit the safe band, and 1.8 rather than 1.9 so
         * the group can sit centred on the frame, a little lower, and still fit.)
         */
        const val SCALE = 1.8f

        /** The Minimal time's shadow (CSS px): soft, slightly below. */
        private const val MINIMAL_SHADOW_BLUR = 6f
        private const val MINIMAL_SHADOW_Y = 1f

        /** Instagram covers the top ~170 px and bottom ~220 px of a story with its own UI. */
        const val SAFE_TOP = 170f
        const val SAFE_BOTTOM = HEIGHT - 220f

        /** Widest a line of text may be (24 px margins). */
        private const val TEXT_WIDTH = WIDTH - 48f

        /** CSS px between the title and the polaroid (its tape pokes up 9), and under it. */
        private const val GAP_ABOVE = 22f
        private const val GAP_BELOW = 18f
        const val ROTATION = 1.5f
        const val PHOTO_W = 268f
        const val PHOTO_H = 270f


        /** The middle part of a w×h image with the given width/height [ratio]. */
        fun centerCrop(w: Int, h: Int, ratio: Float): Rect =
            if (w.toFloat() / h > ratio) {
                val cw = (h * ratio).toInt()
                Rect((w - cw) / 2, 0, (w - cw) / 2 + cw, h)
            } else {
                val ch = min(h, max(1, (w / ratio).toInt()))
                Rect(0, (h - ch) / 2, w, (h - ch) / 2 + ch)
            }
    }
}
