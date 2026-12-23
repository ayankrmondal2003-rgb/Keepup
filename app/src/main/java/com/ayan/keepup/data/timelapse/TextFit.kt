package com.ayan.keepup.data.timelapse

import android.graphics.Paint

/**
 * Text that must fit a template or sticker (T3: the user's own titles and notes can be long).
 * Both use the [paint] as it is set up (size, weight, letter spacing) to measure.
 */
internal object TextFit {
    private const val ELLIPSIS = "…"

    /**
     * Splits [text] into at most [maxLines] lines no wider than [maxWidth], breaking between words
     * (inside a word only when the word alone is too wide). What doesn't fit ends the last line with "…".
     */
    fun wrap(paint: Paint, text: String, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || maxLines <= 0) return emptyList()
        val lines = mutableListOf<String>()
        var current = ""
        var index = 0
        while (index < words.size) {
            val word = words[index]
            val candidate = if (current.isEmpty()) word else "$current $word"
            when {
                paint.measureText(candidate) <= maxWidth -> {
                    current = candidate
                    index++
                }
                current.isEmpty() -> {
                    // One word wider than the line: cut it where it stops fitting.
                    val fits = paint.breakText(word, true, maxWidth, null).coerceAtLeast(1)
                    lines += word.substring(0, fits)
                    if (lines.size == maxLines) return ellipsizeLast(paint, lines, maxWidth, hasMore = true)
                    if (fits < word.length) {
                        // Keep the rest of the word for the next line.
                        val rest = word.substring(fits)
                        val remaining = words.drop(index + 1)
                        return lines + wrap(paint, (listOf(rest) + remaining).joinToString(" "), maxWidth, maxLines - lines.size)
                    }
                    index++
                }
                else -> {
                    lines += current
                    current = ""
                    if (lines.size == maxLines) return ellipsizeLast(paint, lines, maxWidth, hasMore = true)
                }
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }

    /**
     * [text] + [keepEnd] on one line: the size shrinks (down to [minScale] of it) until it fits, then
     * [text] is cut with "…"; [keepEnd] (" / 24 MAY") always stays whole. The paint is left at the size used.
     */
    fun fitOneLine(paint: Paint, text: String, maxWidth: Float, keepEnd: String = "", minScale: Float = 0.72f): String {
        val size = paint.textSize
        val width = paint.measureText(text + keepEnd)
        if (width <= maxWidth) return text + keepEnd
        paint.textSize = size * maxOf(minScale, maxWidth / width) // letter spacing is in ems, so it follows
        if (paint.measureText(text + keepEnd) <= maxWidth) return text + keepEnd
        var cut = text
        while (cut.isNotEmpty() && paint.measureText(cut.trimEnd() + ELLIPSIS + keepEnd) > maxWidth) cut = cut.dropLast(1)
        return cut.trimEnd() + ELLIPSIS + keepEnd
    }

    private fun ellipsizeLast(paint: Paint, lines: List<String>, maxWidth: Float, hasMore: Boolean): List<String> {
        if (!hasMore) return lines
        var last = lines.last()
        while (last.isNotEmpty() && paint.measureText(last.trimEnd() + ELLIPSIS) > maxWidth) last = last.dropLast(1)
        return lines.dropLast(1) + (last.trimEnd() + ELLIPSIS)
    }
}
