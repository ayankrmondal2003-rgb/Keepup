package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/*
 * Colours frozen for Momentum M1 (ui design/momentum/README.md, section 8). The app's own tokens
 * (StoicColors, StoicCameraColors) change to the dark "Momentum" look; these copies keep the old
 * values for what must not change with it. Each value is exactly the token it was copied from
 * (named in its comment). Change them only on purpose, with stills first (M8).
 */

/**
 * Everything people save or share: video templates, photo posts, stickers and recap cards
 * (`data/timelapse` TemplatePainter, StickerPainter, RecapPainter). These pictures keep today's
 * look; `debug/ExportStillsActivity` proves they stay byte-identical.
 */
object ShareColors {
    // ---- Light pictures (paper cards, dark-ink stickers) ------------------------------------
    /** Paper behind a light recap card (was StoicColors.Background). */
    val Paper = Color(0xFFF8F8F2)
    /** Titles and values (was StoicColors.Ink). */
    val Ink = Color(0xFF252D26)
    /** Labels (was StoicColors.Muted). */
    val Muted = Color(0xFF59655A)
    /** Faded text (was StoicColors.TextFaint). */
    val TextFaint = Color(0xFFADB8AC)
    /** Accents and the logo on light cards (was StoicColors.Primary). */
    val Green = Color(0xFF3E5846)
    /** A dark recap card's background (was StoicColors.PrimaryDark). */
    val DeepGreen = Color(0xFF31463A)
    /** A tinted recap card's background (was StoicColors.Tint). */
    val Tint = Color(0xFFE8EEE4)
    /** Chart bars, guides and the light cards' progress line (were ChartBar, ChartGuide, ProgressTrack, ProgressFill). */
    val ChartBar = Color(0xFF8AA48C)
    val ChartGuide = Color(0xFFCCD7CA)
    val ProgressTrack = Color(0xFFD9E4D8)
    val ProgressFill = Color(0xFF719178)
    /** Activity days from no focus to the most focus (was StoicColors.ActivityLevels). */
    val ActivityLevels = listOf(
        Color(0xFFEDF0E9),
        Color(0xFFD9E5D7),
        Color(0xFFCADBC9),
        Color(0xFFBFD2BD),
        Color(0xFF8BA68D),
    )
    /** Dark-ink stickers: the empty part of a bar, ink at 14% (was StoicColors.StickerTrack). */
    val InkTrack = Color(0x24252D26)
    /** Dark-ink Week chart: the other days' bars, ink at 45% (was StoicColors.StickerBarSoft). */
    val InkBarSoft = Color(0x73252D26)

    // ---- Dark pictures and white over photos (was StoicCameraColors) -------------------------
    /** White text and lines (was StoicCameraColors.Text). */
    val White = Color(0xFFFEFEFA)
    /** Shadow under white sticker text (was StickerShadow). */
    val WhiteShadow = Color(0x80000000)
    /** Light stickers' secondary text, white at 82% (was StickerSoft). */
    val WhiteSoft = Color(0xD1FEFEFA)
    /** Light stickers: the empty part of a bar, white at 32% (was StickerTrack). */
    val WhiteTrack = Color(0x52FEFEFA)
    /** Light Week chart: the other days' bars, white at 55% (was StickerBarSoft). */
    val WhiteBarSoft = Color(0x8CFEFEFA)
    /** The video templates' dark base (was TemplateBase). */
    val TemplateBase = Color(0xFF15221B)
    /** Small caps text "FOCUS TIME" (was TemplateCaps). */
    val TemplateCaps = Color(0xFFDCEADA)
    /** 68% (was TemplateDivider). */
    val TemplateDivider = Color(0xADB6C8B7)
    /** (was DialRing) */
    val DialRing = Color(0xFFC2DEC0)
    /** 93% and 63% (were FlipTile, FlipSeam). */
    val FlipTile = Color(0xED263B2E)
    val FlipSeam = Color(0xA179947E)
    /** Film's perforations, 61% (was FilmPerforation). */
    val FilmPerforation = Color(0x9CFEFEFA)
    /** Photo post "Dial": the ring's fill (82%) and its dots (95%) (were PostDialFill, PostDialTick). */
    val PostDialFill = Color(0xD123372A)
    val PostDialTick = Color(0xF2C2DEC0)
    /** Photo post "Stamp": the translucent box and its border, 77% (were StampFill, StampBorder). */
    val StampFill = Color(0xC41C2D23)
    val StampBorder = Color(0xC4C2DEC0)
}

/**
 * The home-screen widget keeps today's light look until M8 restyles it (with stills first). Copied
 * from StoicColors / StoicCameraColors as named.
 */
object WidgetColors {
    /** The card (was StoicColors.Background). */
    val Card = Color(0xFFF8F8F2)
    /** Time (was Ink) and labels (was Muted). */
    val Ink = Color(0xFF252D26)
    val Muted = Color(0xFF59655A)
    /** The symbol and the streak pill's text (was Primary). */
    val Green = Color(0xFF3E5846)
    /** The streak pill (was Tint). */
    val Pill = Color(0xFFE8EEE4)
    /** The goal line (were ProgressFill, ProgressTrack). */
    val ProgressFill = Color(0xFF719178)
    val ProgressTrack = Color(0xFFD9E4D8)
    /** "Start session": button (was PrimaryDark), its dot (was StoicCameraColors.RecordFill), text (was OnPrimary). */
    val Button = Color(0xFF31463A)
    val ButtonDot = Color(0xFFAEC4AC)
    val OnButton = Color(0xFFFEFEFA)
}

/** Stoic's notifications keep today's accent until M8 (was StoicColors.Primary). */
object NotificationColors {
    val Accent = Color(0xFF3E5846)
}
