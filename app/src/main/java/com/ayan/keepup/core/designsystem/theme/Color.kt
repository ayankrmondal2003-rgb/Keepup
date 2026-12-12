package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Every colour in the app. Values are copied from the HTML mockups in `ui design/`
 * (the source of truth). Screens must use these names, never raw hex values.
 *
 * Naming: `xxxInk` = text/icon colour designed to sit on top of `xxx`.
 */
object FocusColors {
    // ---- Core light palette -------------------------------------------------
    val Background = Color(0xFFF3EEE4)
    val Card = Color(0xFFFBF8F2)
    val Border = Color(0xFFE5DDCF)
    val Ink = Color(0xFF2D2A26)
    val Muted = Color(0xFF6F685F)
    /** Secondary body text, e.g. unselected sound tiles, "3 notes" button. */
    val InkSoft = Color(0xFF4A453F)
    val White = Color(0xFFFFFFFF)

    // ---- Sage (primary accent) ----------------------------------------------
    val Sage = Color(0xFF5E7A5F)
    val SageLight = Color(0xFFDCE5D6)
    /** Palest sage, used for low-activity calendar days (Journal). */
    val SagePale = Color(0xFFE7EDE2)
    /** Links ("see journal") and Caveat notes on cards. */
    val SageDark = Color(0xFF4F6B52)
    /** Text on SageLight chips (selected nav tab, "✓ Dim screen"). */
    val SageInk = Color(0xFF3A523D)
    /** Text on the SageLight hero card ("today you've studied", "goal 6h"). */
    val SageCardInk = Color(0xFF4A5A47)
    val SageCardInkStrong = Color(0xFF3F4F3C)
    /** Border of an "on" toggle chip; ring round live friend avatars. */
    val SageBorder = Color(0xFFB9C9B2)

    // ---- Pastels -------------------------------------------------------------
    val Blush = Color(0xFFF0D9D2)
    val BlushInk = Color(0xFF6E3A32)
    val BlushIcon = Color(0xFF8A4A40)

    val Lilac = Color(0xFFE3DEEE)
    val LilacInk = Color(0xFF4D4570)
    val LilacAvatarInk = Color(0xFF5D5480)
    val LilacSelectedBorder = Color(0xFF8A80B0)

    val Butter = Color(0xFFF4E6BF)
    /** To-do checkbox border/fill on the butter sticky note. */
    val ButterInk = Color(0xFF6F5A2A)
    val ButterInkSoft = Color(0xFF5E4A1E)

    // ---- Paper & photos ------------------------------------------------------
    /** Grey-beige placeholder inside polaroids before a real image loads. */
    val PhotoPlaceholder = Color(0xFFE9E2D6)
    val PolaroidPaper = White

    // ---- Borders for chips/buttons -------------------------------------------
    /** Border of secondary pill buttons ("Save video") and unselected frame swatches. */
    val BorderStrong = Color(0xFFD9CFBE)
    /** Dashed border of an "off" toggle chip ("+ Lock phone"). */
    val BorderDashed = Color(0xFFCFC5B4)

    /** Washi tape = the pastel at 80% opacity (CSS `…CC`). */
    fun tape(pastel: Color): Color = pastel.copy(alpha = 0xCC / 255f)

    // ---- Journal ----------------------------------------------------------------
    /** Ink of a calendar day with no study (Journal). */
    val MutedLight = Color(0xFF8F887C)
    /** Future calendar days (Journal). */
    val Faint = Color(0xFFA39B8E)
    /** Empty bar in the weekly chart (a day with 0 h). */
    val Track = Color(0xFFEDE6DA)

    // ---- Study circle --------------------------------------------------------
    /** "Study *circle*" title accent. */
    val CircleAccent = Color(0xFF8A6A9E)
    /** Friend colours in the group goal bar; Terracotta is also the "Cheered" fill. */
    val Terracotta = Color(0xFFB06A5C)
    val Mustard = Color(0xFFC9A54E)
    val LilacMid = Color(0xFFB9B1D3)
}

/** Palette for the dark, dimmed recording screen (`03_Recording.html`). */
object RecordingColors {
    val Background = Color(0xFF1C1B18)
    /** Timer digits, sticky-note text. */
    val Text = Color(0xFFE6DFD2)
    /** General body text and icon colour on the dark screen. */
    val Body = Color(0xFFD8D1C4)
    /** Status pill text ("notifications hushed · screen resting"). */
    val Secondary = Color(0xFFB8B0A2)
    /** Seconds part of the timer. */
    val Muted = Color(0xFF8F887C)
    val Accent = Color(0xFFA8B59F)
    val AccentFaint = Accent.copy(alpha = 0x66 / 255f)
    /** Raised surfaces: status pill, sticky note. */
    val Surface = Color(0xFF2A2824)
    /** Outline of the round pause / break buttons. */
    val Outline = Color(0xFF3A3832)
    val InactiveDot = Color(0xFF5A5850)
    val RecDot = Color(0xFFC98577)
    val RecLabel = Color(0xFFD9A79C)
}
