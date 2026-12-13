package com.ayan.keepup.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Icons copied path-for-path from the SVGs in the HTML mockups (24×24 viewBox).
 * Draw them with `Icon(FocusIcons.Back, tint = …)`: the tint replaces the black
 * used here, exactly like CSS `stroke="currentColor"`.
 */
object FocusIcons {
    /** Setup header back chevron (stroke 1.8). */
    val Back: ImageVector by lazy { strokeIcon("Back", 1.8f, "m15 18-6-6 6-6") }

    /** Switch front/rear camera, top-right of the preview (stroke 1.8). */
    val SwitchCamera: ImageVector by lazy {
        strokeIcon(
            "SwitchCamera", 1.8f,
            "M20 11a8 8 0 0 0-14.3-4.9L4 8", "M4 3v5h5",
            "M4 13a8 8 0 0 0 14.3 4.9L20 16", "M20 21v-5h-5",
        )
    }

    /** Recap "discard recording" (stroke 1.7). */
    val Trash: ImageVector by lazy {
        strokeIcon("Trash", 1.7f, "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
    }

    /** Recap warning banner (stroke 1.7). */
    val Thermometer: ImageVector by lazy {
        strokeIcon("Thermometer", 1.7f, "M14 14.8V4a2 2 0 0 0-4 0v10.8a4 4 0 1 0 4 0z")
    }

    /** "Start a study session" sparkle (stroke 1.8). */
    val Sparkle: ImageVector by lazy {
        strokeIcon(
            "Sparkle", 1.8f,
            "M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M5.6 18.4l2.1-2.1M16.3 7.7l2.1-2.1",
        )
    }

    /** Recording pause: two filled rounded bars (rect 4×14, rx 2). */
    val Pause: ImageVector by lazy {
        fillIcon(
            "Pause",
            "M8 5a2 2 0 0 1 2 2v10a2 2 0 0 1-4 0V7a2 2 0 0 1 2-2z",
            "M16 5a2 2 0 0 1 2 2v10a2 2 0 0 1-4 0V7a2 2 0 0 1 2-2z",
        )
    }

    /**
     * Resume (not drawn in the mockups): a filled, softly rounded triangle sized
     * to sit with the pause bars.
     */
    val Play: ImageVector by lazy {
        fillIcon("Play", "M8 5.6v12.8a1.2 1.2 0 0 0 1.8 1l10-6.4a1.2 1.2 0 0 0 0-2l-10-6.4a1.2 1.2 0 0 0-1.8 1z")
    }

    // ---- Bottom nav (stroke 1.8) ---------------------------------------------
    val Home: ImageVector by lazy { strokeIcon("Home", 1.8f, "M3 10.5 12 3l9 7.5V21h-6v-6H9v6H3z") }
    val Journal: ImageVector by lazy {
        strokeIcon("Journal", 1.8f, "M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2z", "M4 19V5")
    }
    val Circle: ImageVector by lazy {
        strokeIcon(
            "Circle", 1.8f,
            "M9 4.5a3.5 3.5 0 1 1 0 7a3.5 3.5 0 0 1 0-7z", "M2.5 20a6.5 6.5 0 0 1 13 0",
            "M17 6.5a2.5 2.5 0 1 1 0 5a2.5 2.5 0 0 1 0-5z", "M16 14.5a5 5 0 0 1 5.5 5",
        )
    }

    /** Journal settings button (stroke 1.7). */
    val Settings: ImageVector by lazy {
        strokeIcon(
            "Settings", 1.7f,
            "M12 9a3 3 0 1 1 0 6a3 3 0 0 1 0-6z",
            "M12 2v3M12 19v3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M2 12h3M19 12h3M4.9 19.1 7 17M17 7l2.1-2.1",
        )
    }

    // ---- Background sounds (Setup tiles, stroke 1.7) ------------------------
    val Silence: ImageVector by lazy { strokeIcon("Silence", 1.7f, "M5 9v6h4l5 4V5L9 9zM17 9l4 6M21 9l-4 6") }
    val Rain: ImageVector by lazy {
        strokeIcon("Rain", 1.7f, "M7 15a4 4 0 0 1 .5-8 5 5 0 0 1 9.5 1.5A3.5 3.5 0 0 1 17 15M8 18l-1 2M12 18l-1 2M16 18l-1 2")
    }
    val LoFi: ImageVector by lazy { strokeIcon("LoFi", 1.7f, "M3 14v-2a9 9 0 0 1 18 0v2M3 14h3v5H3zM18 14h3v5h-3z") }
    val Cafe: ImageVector by lazy {
        strokeIcon("Cafe", 1.7f, "M4 8h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10h2a2 2 0 0 1 0 4h-2M8 3v2M12 3v2")
    }

    /** Recording "take a break" cup (stroke 1.7). */
    val Cup: ImageVector by lazy {
        strokeIcon("Cup", 1.7f, "M4 8h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10h2a2 2 0 0 1 0 4h-2")
    }

    /** Info / warning glyph for error messages (not in mockups; same stroke style). */
    /** Remove a to-do (not in the mockups; drawn to match the 1.7 strokes). */
    val Close: ImageVector by lazy { strokeIcon("Close", 1.7f, "M6 6l12 12", "M18 6 6 18") }

    val Info: ImageVector by lazy {
        strokeIcon("Info", 1.7f, "M12 21a9 9 0 1 0 0-18a9 9 0 0 0 0 18z", "M12 11v5", "M12 8h.01")
    }

    // ---- builders ------------------------------------------------------------

    private fun strokeIcon(name: String, strokeWidth: Float, vararg paths: String) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private fun fillIcon(name: String, vararg paths: String) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d -> addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)) }
        }.build()
}
