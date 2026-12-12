package com.ayan.keepup.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Corner shapes used in the mockups (CSS border-radius → dp, 1:1). */
object FocusShapes {
    /** Hero card on Home, goal card on Circle (26). */
    val HeroCard = RoundedCornerShape(26.dp)
    /** Content cards: chart, calendar, live-friends card (24). */
    val Card = RoundedCornerShape(24.dp)
    /** Small tinted cards: stats tiles, "in the library" card (20). */
    val CardSmall = RoundedCornerShape(20.dp)
    /** Sound tiles on Setup (18). */
    val Tile = RoundedCornerShape(18.dp)
    /** Warning banner on Recap (16). */
    val Banner = RoundedCornerShape(16.dp)
    /** Pills: buttons, chips, status pill, bottom nav. */
    val Pill = CircleShape

    /** Butter sticky note: 4 4 14 4 (only the bottom-right corner is rounder). */
    val StickyNote = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 4.dp)
    /** Dark sticky note on the recording screen: 4 4 16 4. */
    val StickyNoteDark = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 4.dp)
}

/** Shared spacing values that appear on every screen. */
object FocusSpacing {
    /** Horizontal screen padding (20). */
    val ScreenHorizontal = 20.dp
    /** Top padding on tab screens (Home/Journal/Circle) = 30; pushed screens (Setup/Recap) = 24. */
    val ScreenTopTab = 30.dp
    val ScreenTopPushed = 24.dp
    /** Vertical gap between sections in the main column (14). */
    val SectionGap = 14.dp
    /** Minimum touch target required by the brief (mockups draw some at 44). */
    val MinTouchTarget = 48.dp
}
