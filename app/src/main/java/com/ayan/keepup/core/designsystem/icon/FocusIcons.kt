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

    /** Info / warning glyph for error messages (not in mockups; same stroke style). */
    val Info: ImageVector by lazy {
        strokeIcon("Info", 1.7f, "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M12 11v5", "M12 8h.01")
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
