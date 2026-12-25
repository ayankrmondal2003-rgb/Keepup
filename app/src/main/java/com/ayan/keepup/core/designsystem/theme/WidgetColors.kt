package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/*
 * What Android draws outside the app, in the Momentum look (M8; not drawn, so shown to the owner as
 * stills first). Kept apart from StoicColors because Android, not Compose, draws them: the widget
 * through RemoteViews, the notifications through Android's own templates. The widget's card and
 * button are drawables (`res/drawable/widget_card.xml`, `widget_sage_button.xml`) with their colours
 * in `res/values/colors.xml` (`widget_*`).
 */

/** The home-screen widget: dark, as the app (StoicColors' values, named here). */
object WidgetColors {
    /** Time (Ink), "Today" and the streak (Soft), the goal line (Muted). */
    val Ink = Color(0xFFF3F9F3)
    val Soft = Color(0xFFC2C8C1)
    val Muted = Color(0xFF9CA39C)
    /** The symbol: the logo's own colour, always. */
    val Logo = Color(0xFFF8F8F2)
    /** The streak pill's flame (the pill itself, white 7.5%, is `widget_pill` in colors.xml). */
    val Accent = Color(0xFFAAD6AE)
    /** The goal line: sage on white 12% (as a segment bar's empty part). */
    val ProgressFill = Color(0xFFAAD6AE)
    val ProgressTrack = Color(0x1FFFFFFF)
    /** Text and the record dot on the sage button (OnPrimary). */
    val OnButton = Color(0xFF162319)
}

/**
 * Stoic's notifications: the accent Android tints the small icon with. Sage, as the app; Android
 * darkens it by itself where the shade is light, so it stays readable there.
 */
object NotificationColors {
    val Accent = Color(0xFFAAD6AE)
}
