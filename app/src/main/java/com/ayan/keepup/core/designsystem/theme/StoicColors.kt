package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Every colour of the Stoic redesign, read from the Figma frames (see CLAUDE.md,
 * "Stoic design tokens"). Screens must use these names, never raw hex values.
 */
object StoicColors {
    // ---- Surfaces -------------------------------------------------------------
    /** Screens, bottom sheets, the bottom bar, floating menus. */
    val Background = Color(0xFFF8F8F2)
    /** Cards, unselected chips, "Edit profile" badge. */
    val Surface = Color(0xFFFEFEFA)
    /** The white sheet under "Welcome back" (Log in / Sign up). */
    val FormSheet = Color(0xFFFCFCF7)
    /** Text field fill. */
    val InputFill = Color(0xFFF6F8F3)
    /** Logo and title on the dark masthead of Log in / Sign up (on [PrimaryDark]). */
    val OnMasthead = Color(0xFFF8F8F2)

    // ---- Text -----------------------------------------------------------------
    /** Titles, values, row titles. */
    val Ink = Color(0xFF252D26)
    /** Labels and captions on most screens. */
    val Muted = Color(0xFF59655A)
    /** Labels and placeholders on the forms and in the Time-lapse studio. */
    val MutedForm = Color(0xFF526057)

    // ---- Greens ---------------------------------------------------------------
    /** Main buttons, Log in masthead, selected studio tab, selected break tile. */
    val PrimaryDark = Color(0xFF31463A)
    /** Selected chip/nav text, toggles "on", the logo, icons, "Done". */
    val Primary = Color(0xFF3E5846)
    /** Form links ("Show", "Forgot password?") and the selected tab underline. */
    val Link = Color(0xFF42614C)
    /** Text and icons on PrimaryDark / Primary buttons. */
    val OnPrimary = Color(0xFFFEFEFA)
    /** Faded text: days a date picker doesn't offer (not in Figma, T4). */
    val TextFaint = Color(0xFFADB8AC)
    /** Dark-ink chart stickers (T5): the empty part of a bar, ink at 14%. */
    val StickerTrack = Color(0x24252D26)
    /** Dark-ink Week chart: the other days' bars, ink at 45% (the session's day is full ink). */
    val StickerBarSoft = Color(0x73252D26)
    /** Light green: selected chips and nav item, hero cards, close buttons, badges. */
    val Tint = Color(0xFFE8EEE4)
    /** Template thumbnails in the studio. */
    val TintTile = Color(0xFFE7EDE3)
    /** Preview stage behind the time-lapse in the studio. */
    val TintStage = Color(0xFFE5EBE0)

    // ---- Lines ----------------------------------------------------------------
    /** Card and chip borders, list dividers. */
    val Border = Color(0xFFDCE2D7)
    /** Text field border and the unselected tab underline. */
    val BorderForm = Color(0xFFD7DFD5)
    /** Borders in the Time-lapse studio. */
    val BorderStudio = Color(0xFFD2DDD0)
    /** Border of a selected chip (Week). */
    val BorderSelected = Color(0xFFC8D6C8)
    /** Divider between preference rows. */
    val DividerSoft = Color(0xFFE1E7DE)
    /** Outline of the selected template thumbnail. */
    val TemplateSelected = Color(0xFF4D6D52)

    // ---- Controls -------------------------------------------------------------
    val ToggleOff = Color(0xFFD1DAD0)
    val Grabber = Color(0xFF9CA99B)
    /** Dims the screen behind a bottom sheet (25%). */
    val ScrimSheet = Color(0x400B110D)
    /** Dims the camera behind the break menu (24%). */
    val ScrimMenu = Color(0x3D101711)

    // ---- Charts (Productivity) --------------------------------------------------
    val ChartBar = Color(0xFF8AA48C)
    /** The best day's bar. */
    val ChartBarBest = Primary
    val ChartGuide = Color(0xFFCCD7CA)
    /** Activity days from no focus to the most focus. */
    val ActivityLevels = listOf(
        Color(0xFFEDF0E9),
        Color(0xFFD9E5D7),
        Color(0xFFCADBC9),
        Color(0xFFBFD2BD),
        Color(0xFF8BA68D),
    )
    /** Today's activity cell: fill and 1 dp border. */
    val ActivityToday = Color(0xFFE3EBDF)
    val ActivityTodayBorder = Color(0xFF76917A)

    // ---- Time-lapse studio (03a Creating, 03c Share sheet) ------------------------------
    val ProgressTrack = Color(0xFFD9E4D8)
    val ProgressFill = Color(0xFF719178)

    // ---- Study groups (Part C step 15b) ----------------------------------------------------
    /** Figma's "Active status" dot before "3 focusing now" (32:227). */
    val LiveDot = Color(0xFF76917A)
    /** The same dot when nobody is focusing (the toggle's off track). */
    val LiveDotIdle = Color(0xFFD1DAD0)
    /**
     * The group goal's bar (not in Figma, the chart greens): the user's share in [Primary], other
     * members in these in turn, "3 others" in [ChartGuide], on a [Tint] track.
     */
    val GoalShares = listOf(Color(0xFF719178), Color(0xFF8AA48C), Color(0xFFBFD2BD))
    /** Dims the studio behind the share sheet (30%). */
    val ScrimShare = Color(0x4D19241D)

    // ---- Onboarding 01–04 (illustrations and step dots) --------------------------------------
    /** Step dots that aren't the current one (the current one is [Primary]). */
    val OnboardingDot = Color(0xFFBFCFC0)
    /** Outline of the illustration cards and of the Skip button. */
    val IllustrationBorder = Color(0xFFD0DCD0)
    /** Camera viewfinder (01) and the tilted card behind the story (02). */
    val IllustrationFill = Color(0xFFCEDDCC)
    /** The recording card (01). */
    val IllustrationCard = Color(0xFFF3F6EF)
    /** Camera badge in the viewfinder (01). */
    val IllustrationBadge = Color(0xFFF2F6ED)
    /** Corner marks in the viewfinder (01). */
    val IllustrationCrop = Color(0xFF6F8D73)
    /** The story's picture (02): sky, horizon band, lower band, text on it, play circle. */
    val StorySky = Color(0xFFCBDCCB)
    val StoryHorizon = Color(0xFFAEC4AE)
    val StoryGround = Color(0xFF91AD95)
    val StoryInk = Color(0xFF26372A)
    val StoryPlay = Color(0xFFF1F5ED)
    /** Bars of the example week (04); the best day is [Primary]. */
    val IllustrationBar = Color(0xFF8BA88E)
    val ShareGrabber = Color(0xFF9DAF9D)
    val ShareDivider = Color(0xFFD4DFD1)
    /** Instagram rows: tile and icon. */
    val ShareInstagramTile = Color(0xFFF0E6EA)
    val ShareInstagramInk = Color(0xFF7A4759)
    /** WhatsApp row: tile and icon. */
    val ShareWhatsAppTile = Color(0xFFE5EFE5)
    val ShareWhatsAppInk = Color(0xFF3E6647)
    /** More apps / Save MP4: tile (icons in PrimaryDark). */
    val ShareNeutralTile = Color(0xFFE9ECE6)
}

/**
 * Google's own colours, only for its "G" mark on "Continue with Google" (Part C). Google's sign-in
 * branding asks for the mark unchanged, in these colours, on white.
 */
object GoogleBrandColors {
    val Blue = Color(0xFF4285F4)
    val Green = Color(0xFF34A853)
    val Yellow = Color(0xFFFBBC05)
    val Red = Color(0xFFEA4335)
    val MarkBackground = Color(0xFFFFFFFF)
}

/** Colours drawn over the live camera (Record, In session, breaks) and in the video templates. */
object StoicCameraColors {
    /** Behind the camera preview before it starts. */
    val Frame = Color(0xFF262A24)
    val Text = Color(0xFFFEFEFA)
    /** Soft shadow under white sticker text and lines, so they read on any photo (50% black, not in Figma). */
    val StickerShadow = Color(0x80000000)
    /** Light stickers' secondary text (labels, dates): white at 82%. */
    val StickerSoft = Color(0xD1FEFEFA)
    /** Light chart stickers (T5): the empty part of a bar, white at 32%. */
    val StickerTrack = Color(0x52FEFEFA)
    /** Light Week chart: the other days' bars, white at 55% (the session's day is full white). */
    val StickerBarSoft = Color(0x8CFEFEFA)
    /** "Rear camera · 720p", "Time-lapse". */
    val TextSecondary = Color(0xFFF0F3ED)

    /** Start button fill and the stop square. */
    val RecordFill = Color(0xFFAEC4AC)
    val ShutterRing = Color(0xFFFEFEFA)
    val PauseFill = Color(0xE827382D) // #27382D at 91%
    val PauseRing = Color(0xFFD5E3D2)
    /** Pause icon and label. */
    val PauseInk = Color(0xFFF8F8F2)
    val RecordingPill = Color(0xDB242E24) // #242E24 at 86%
    val RecordingDot = Color(0xFFBBD0B8)
    /** Dot of the pill while paused (not in Figma: the pale ring colour, dimmed). */
    val PausedDot = Color(0x99D5E3D2)
    /** The dimmed recording screen (not in Figma): the camera shade at full strength. */
    val Dimmed = Color(0xFF101711)
    /** Break countdown / Break complete: shade over the camera (#17231B at 63%). */
    val BreakShade = Color(0xA117231B)
    /** Text on the break screens. */
    val BreakText = Color(0xFFF8F8F2)

    /** Top and bottom shade over the camera so the white text stays readable. */
    private val ScrimBase = Color(0xFF101711)
    val ControlsScrim: Brush = Brush.verticalGradient(
        0.00f to ScrimBase.copy(alpha = 0.67f),
        0.26f to ScrimBase.copy(alpha = 0.05f),
        0.62f to ScrimBase.copy(alpha = 0.02f),
        1.00f to ScrimBase.copy(alpha = 0.87f),
    )

    // ---- Video templates (data/timelapse/TemplatePainter) ---------------------------------------------
    val TemplateBase = Color(0xFF15221B)
    /** Small caps text ("FOCUS TIME"). */
    val TemplateCaps = Color(0xFFDCEADA)
    val TemplateDivider = Color(0xADB6C8B7) // 68%
    val DialRing = Color(0xFFC2DEC0)
    val FlipTile = Color(0xED263B2E) // 93%
    val FlipSeam = Color(0xA179947E) // 63%
    /** Film's perforations (61%). */
    val FilmPerforation = Color(0x9CFEFEFA)
    /** Photo post "Dial": the ring's fill (#23372A at 82%) and its dots (95%). */
    val PostDialFill = Color(0xD123372A)
    val PostDialTick = Color(0xF2C2DEC0)
    /** Photo post "Stamp": the translucent box and its border (77%). */
    val StampFill = Color(0xC41C2D23)
    val StampBorder = Color(0xC4C2DEC0)
}
