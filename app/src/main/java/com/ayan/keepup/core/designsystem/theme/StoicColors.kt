package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Every colour of the "Momentum" look in Sage (ui design/momentum/README.md, section 3): dark only.
 * Screens use these names, never raw hex values. What people save or share keeps its own frozen
 * colours (ShareColors; the widget and notifications have WidgetColors, NotificationColors), so these can change freely.
 */
object StoicColors {
    // ---- Base (3.1) ------------------------------------------------------------------------------
    /** Every page, under the glow ([StoicSurfaces.PageGlow]). */
    val Background = Color(0xFF0A0C0A)
    /** Cards. */
    val Surface = Color(0xFF141714)
    /** Bottom sheets, the sign-in sheet, the raised lower half of Progress. */
    val Sheet = Color(0xFF101410)
    /** Dark buttons ("Skip", "Invite", "Clean up now"), with a 1 dp [RaisedRing]. */
    val Raised = Color(0xFF202720)
    val RaisedRing = Color(0x12FFFFFF) // white 7%
    /** Text fields: 1 dp [BorderForm], [Accent] when focused. */
    val InputFill = Color(0xFF0D110D)
    /** Titles, values. */
    val Ink = Color(0xFFF3F9F3)
    /** Subtitles, second values, unselected tabs. */
    val Soft = Color(0xFFC2C8C1)
    /** Captions, labels, dates. */
    val Muted = Color(0xFF9CA39C)
    /** Secondary text over the camera, bottom bar labels, the streak pill. */
    val OnCamera = Color(0xFFD2E2D1)
    /** Sage: buttons, selected things, links, live dots. */
    val Accent = Color(0xFFAAD6AE)
    /** End of the headline gradient, focus outline. */
    val AccentPale = Color(0xFFE6F1E5)
    /** Text and icons on sage and on the pale card. */
    val OnPrimary = Color(0xFF162319)
    /** Second text on the pale card. */
    val OnPale = Color(0xFF39473A)
    /** The logo only (symbol and wordmark), always this colour (the owner's wish). */
    val Logo = Color(0xFFF8F8F2)
    /** Disabled or empty values ("–"), white 38%: never for text that must be read. */
    val TextFaint = Color(0x61F3F9F3)

    // ---- Lines and see-through colours (3.2) -----------------------------------------------------
    /** Card outline, white 5.5%. */
    val Border = Color(0x0EFFFFFF)
    /** Outline of a tinted card with a rim. */
    val Rim = Color(0x3DB4D4B5)
    /** Text field border, white 12%. */
    val BorderForm = Color(0x1FFFFFFF)
    /** Selected tile border (1.5 dp) and selected template (2 dp + a 5 dp [TemplateRing]). */
    val BorderSelected = Accent
    val TemplateRing = Color(0x24AAD6AE)
    /** Dividers in cards, white 8%. */
    val DividerSoft = Color(0x14FFFFFF)
    /** Small pill ("1h 50m to go"), white 7.5%, with [Soft] text. */
    val PillFill = Color(0x13FFFFFF)
    /** Round button on a sheet or card (close, back), white 8%. */
    val RoundButton = Color(0x14FFFFFF)
    /** Sage 13%: icon tiles, a selected chip or sound tile, small sage-tinted fills (icon in [Accent]). */
    val Tint = Color(0x21AAD6AE)
    val TintTile = Color(0x21AAD6AE)
    /** Behind a photo or clip that is still loading. */
    val TintStage = Color(0xFF141714)
    /** Switch off: track white 15%, thumb [OnCamera]; on: [Accent] track, [OnPrimary] thumb. */
    val ToggleOff = Color(0x26FFFFFF)
    /** Page dots, not current, white 24%. */
    val OnboardingDot = Color(0x3DFFFFFF)
    /** Days still to come: a 1 dp dashed line (month: [FutureDayMonth], the streak's week: [FutureDayStreak]). */
    val FutureDay = Color(0x4DC8DCC7)
    val FutureDayMonth = Color(0x33C8DCC7)
    val FutureDayStreak = Color(0x6BC8DCC7)
    /** Sheet grabber, 42 × 5. */
    val Grabber = Color(0x57E6EEE6)
    /** Dim behind a sheet or dialog over a page, and over the camera ([ScrimCamera]). */
    val ScrimSheet = Color(0xA8050705)
    val ScrimShare = Color(0xA8050705)
    val ScrimCamera = Color(0x8F050705)

    // ---- Charts and people (3.3) -----------------------------------------------------------------
    /** Activity days and the heatmap, from no focus to the most focus. */
    val ActivityLevels = listOf(
        Color(0x0DFFFFFF),
        Color(0xFF293E2E),
        Color(0xFF4C6E52),
        Color(0xFF7EA482),
        Color(0xFFB6DDB7),
    )
    /** The date on each activity level: light levels get dark text. */
    val ActivityText = listOf(Muted, OnCamera, Ink, OnPrimary, OnPrimary)
    /** Today in the month calendar: a ring 2 dp outside the cell. */
    val ActivityTodayRing = Ink
    /** Categories in order; everything after them gets [CategoryRest]. */
    val Categories = listOf(Color(0xFFB1DBB3), Color(0xFF7EA482), Color(0xFF4C6E52), Color(0xFFCFDDCF))
    val CategoryRest = Color(0xFF6A776B)
    /** Your own picture (145°): pale to sage. */
    val AvatarYou = listOf(Color(0xFFE6F1E5), Color(0xFFAAD6AE))
    /** Other people's pictures (145°), one pair picked by their user ID so it never changes. */
    val AvatarOthers = listOf(
        listOf(Color(0xFFCADBC9), Color(0xFF80A081)),
        listOf(Color(0xFFACBCB1), Color(0xFF597264)),
        listOf(Color(0xFFCBD5C4), Color(0xFF818F73)),
        listOf(Color(0xFFB2C4B9), Color(0xFF6B746F)),
        listOf(Color(0xFFCAD5CD), Color(0xFF738C7B)),
    )
    /** Shares of the group goal: you first, then the others in turn; "N others" in [GoalShareOthers]. */
    val GoalShares = listOf(Color(0xFFB6DDB7), Color(0xFF7EA482), Color(0xFF4C6E52), Color(0xFFCFDDCF))
    val GoalShareOthers = Color(0xFF6A776B)
    /** Someone focusing now: a sage dot with a 4 dp [LiveDotRing]; nobody: [LiveDotIdle]. */
    val LiveDot = Accent
    val LiveDotRing = Color(0x2EAAD6AE)
    val LiveDotIdle = Muted
    /** A badge: sage 10% inside a sage ring; not earned yet: no fill, a white 15% ring and [Muted] text. */
    val BadgeFill = Color(0x1AAAD6AE)
    val BadgeRingOff = Color(0x26FFFFFF)

    // ---- Studio, Creating, Time-lapse studio, share (drawings 04–04e) ----------------------------
    /** Over a clip's photo: nearly clear at the top, dark at the bottom where its white text sits. */
    val ClipShade = listOf(0.34f to Color(0x1A0A0C0A), 1.00f to Color(0xE00A0C0A))
    /** The Latest card's shade: a little dark at the top (for the pills), dark at the bottom (for the title). */
    val LatestShade = listOf(
        0.00f to Color(0x6B0A0C0A),
        0.30f to Color(0x000A0C0A),
        0.48f to Color(0x1F0A0C0A),
        1.00f to Color(0xED0A0C0A),
    )
    /** The faint light ring inside a clip; the Latest card's and the big pictures' a little stronger. */
    val ClipRing = Color(0x29E4F0E4)
    val PictureRing = Color(0x33E4F0E4)
    /** A dark pill on a photo ("30s clip"), with [Ink] text. */
    val ClipPill = Color(0xA80A0C0A)
    /** The play button on a clip: dark glass, a light ring, a sage play mark. */
    val PlayFill = Color(0x940C150D)
    val PlayRing = Color(0x99E4F0E4)
    /** A clip being made (or one that can't play): its photo dimmed; the progress line's track. */
    val MakingVeil = Color(0x9E0A0C0A)
    val MakingTrack = Color(0x2EFFFFFF)
    /** An unselected chip on a page (template looks, categories): [Surface] with a white 9% ring. */
    val ChipRing = Color(0x17FFFFFF)
    /** The empty part of a score ring (focus quality), white 10%. */
    val ScoreTrack = Color(0x1AFFFFFF)
    /** The share sheet's icon tiles after the first (which is sage): sage 12%, icon in [Accent]. */
    val ShareTile = Color(0x1FAAD6AE)

    // ---- Profile, Settings and the pushed pages (drawings 05–05c) --------------------------------
    /** An unselected choice in Settings (daily goal, full recordings): white 6% with a white 5% ring. */
    val ChoiceFill = Color(0x0FFFFFFF)
    val ChoiceRing = Color(0x0DFFFFFF)
    /** Profile's streak card: a day not yet done is a dashed outline (light sage 42%). */
    val StreakTubeOff = Color(0x6BC8DCC7)
    /** A part of a page's segment bar not done yet (the weekly streak): white 12%. */
    val SegmentOff = Color(0x1FFFFFFF)
}

/**
 * Light and surfaces (README 3.4): gradients and glows, as colour stops. The shared parts draw
 * them (StoicPage, the cards, the buttons, the sheet).
 */
object StoicSurfaces {
    /** The page glow: an ellipse of light centred on the top left corner (radii 150% × 70%). */
    val PageGlow = listOf(
        0.00f to Color(0xFF405642),
        0.24f to Color(0xFF334334),
        0.46f to Color(0xDB212C22),
        0.64f to Color(0x80121E13),
        0.86f to Color(0x000A0C0A),
    )
    /** The grain tile over the glow, drawn at this alpha. */
    const val GRAIN_ALPHA = 0.5f

    /** First launch and sign-in (06b): the corner glow a little smaller and brighter (radii 120% × 60%). */
    val FirstLaunchGlow = listOf(
        0.00f to Color(0xFF405642),
        0.34f to Color(0xFF334334),
        0.68f to Color(0x660E160F),
        0.90f to Color(0x000A0C0A),
    )
    /** The splash (06): the glow round the middle of the screen (radii 110% × 62%). */
    val SplashGlow = listOf(
        0.00f to Color(0xFF405642),
        0.34f to Color(0xB8334334),
        0.68f to Color(0x38334334),
        1.00f to Color(0x000A0C0A),
    )
    /** First launch: the sage light behind each page's picture (an ellipse 52% × 46% of its 400 dp box). */
    val FirstLaunchLight = listOf(0f to Color(0x4DAAD6AE), 1f to Color(0x00AAD6AE))
    /**
     * First launch page 2 (not drawn): a made-up evening desk behind the template cards, so the
     * templates show without anyone's photo: dusk green from the top, a lamp's light, dark below.
     */
    val FirstLaunchScene = listOf(0f to Color(0xFF55785A), 0.42f to Color(0xFF2E4834), 1f to Color(0xFF121B13))
    val FirstLaunchLamp = listOf(0f to Color(0x8CE6F1E5), 0.45f to Color(0x26B1DBB3), 1f to Color(0x00B1DBB3))

    /** Tinted card: over [StoicColors.Surface], from the top. */
    val TintedCard = listOf(
        0.00f to Color(0x6B435A45),
        0.38f to Color(0x3D232E24),
        0.78f to Color(0x00141714),
    )
    /** The light line on a tinted card's top edge (fades out 16% from each side) and its specks. */
    val CardEdge = Color(0xCCECF7EC)
    val Speck = Color(0xFFE3F1E2)

    /** Pale card (Ready to focus): 103°. */
    val PaleCard = listOf(
        0.00f to Color(0xFFEEF6EE),
        0.40f to Color(0xFFE4EFE3),
        0.66f to Color(0xFFB3CCB3),
        1.00f to Color(0xFF7D9D7F),
    )

    /** Sage button: 100°, a white 45% line on the top edge, a soft sage glow (blur 26, 8 down). */
    val SageButton = listOf(
        0.00f to Color(0xFF9EC7A2),
        0.58f to Color(0xFFB1DBB3),
        1.00f to Color(0xFFAAD6AE),
    )
    val SageButtonEdge = Color(0x73FFFFFF)
    val SageButtonGlow = Color(0x29AAD6AE)

    /** Bottom sheet and dialog: from the top, 0 → 150 dp → 300 dp ([SHEET_RAMP_DP]); a light line on top. */
    val SheetTop = Color(0xFF202B21)
    val SheetMiddle = Color(0xFF131B14)
    val SheetBottom = Color(0xFF101410)
    val SheetEdge = Color(0x4DE8F3E7)
    const val SHEET_RAMP_DP = 300f

    /** Unselected tab: fill, a white 6% ring, an inner shade black 34% (blur 12, 5 down). */
    val TabFill = Color(0x70060C07)
    val TabRing = Color(0x0FFFFFFF)
    val TabShade = Color(0x57000000)

    /** Glass on a page: fill, a 1 dp ring, an inner shade black 28% (blur 14, 6 down). */
    val Glass = Color(0x6B0C150D)
    val GlassRing = Color(0x38C6DDC6)
    val GlassShade = Color(0x47000000)

    /** The selected bottom bar item: a pill from white 17% to 7.5% with a white 20% top line, sage icon and label. */
    val NavSelectedTop = Color(0x2BFFFFFF)
    val NavSelectedBottom = Color(0x13FFFFFF)
    val NavSelectedEdge = Color(0x33FFFFFF)

    /** The floating bottom bar (README 6): fill from the top, a white 13% ring, a white 24% top line, a deep shadow. */
    val NavBarTop = Color(0xED2F3A2F)
    val NavBarBottom = Color(0xF7141914)
    val NavBarRing = Color(0x21FFFFFF)
    val NavBarEdge = Color(0x3DFFFFFF)
    val NavBarShadow = Color(0x99000000)
    /** Under the bar the page fades into the background (132 dp: 0 → 80% at 44% → 100% at 78%). */
    val NavFade = listOf(
        0.00f to Color(0x000A0C0A),
        0.44f to Color(0xCC0A0C0A),
        0.78f to Color(0xFF0A0C0A),
    )

    /** The round sage button (Record, Start, Stop): radial from 42% of its height, a white ring, a dark halo, a glow. */
    val RoundSage = listOf(
        0.00f to Color(0xFFDBEFDB),
        0.48f to Color(0xFFB3DBB5),
        1.00f to Color(0xFF97C29C),
    )
    val RoundSageRing = Color(0x80FFFFFF)
    val RoundSageHalo = Color(0x8C0A0C0A)
    val RoundSageGlow = Color(0x57AAD6AE)

    /** Focus tubes (README 3.3), from the top: the best day, ≥ 66% of the goal, ≥ 45%, less. */
    val TubeBest = listOf(0.00f to Color(0xFFB0D8AF), 0.34f to Color(0xFF8DB38F), 0.72f to Color(0xFF557759), 1.00f to Color(0xFF314E38))
    val TubeHigh = listOf(0.00f to Color(0xFF8EB590), 0.42f to Color(0xFF55785A), 1.00f to Color(0xFF2E4834))
    val TubeMid = listOf(0.00f to Color(0xFF719775), 0.46f to Color(0xFF416148), 1.00f to Color(0xFF263C2C))
    val TubeLow = listOf(0.00f to Color(0xFF47684E), 0.50f to Color(0xFF2E4935), 1.00f to Color(0xFF1E3123))
    /** The empty glass, its 1 dp outline from the top, the shade inside the fills, the best day's glows. */
    val TubeGlass = Color(0xFF181C18)
    val TubeOutlineTop = Color(0x9EAAD6AE)
    val TubeOutlineBottom = Color(0x2BFFFFFF)
    val TubeShade = Color(0xE6142117)
    val TubeBestInnerGlow = Color(0xFFA0CBA3)
    val TubeBestGlow = Color(0x59AAD6AE)
    /** The month's thin bars: what is behind them, and the best day's glow. */
    val MonthBarTrack = Color(0x13FFFFFF)
    val MonthBarBestGlow = Color(0x8CAAD6AE)
    /** The little key under a chart ("A full tube is your daily goal"). */
    val TubeKey = listOf(Color(0xFFB0D8AF), Color(0xFF557759))

    /** The goal tube (Today, goals, storage): fill from the top, its inner glow and ring, the soft glow outside. */
    val GoalTube = listOf(0.00f to Color(0xFFA4C8A5), 0.50f to Color(0xFFC2DEC3), 1.00f to Color(0xFF9FC3A0))
    val GoalTubeInnerGlow = Color(0xFF729876)
    val GoalTubeRing = Color(0xFF7EA482)
    val GoalTubeGlow = Color(0x38AAD6AE)
    /** What is still to go: 1 dp lines every 5 dp at 104° over white 3.5%, a white 5% ring. */
    val HatchLine = Color(0x57E6EEE6)
    val HatchBase = Color(0x09FFFFFF)
    val HatchRing = Color(0x0DFFFFFF)

    /** The start card ("Ready to focus?"): a white 50% ring, and its dark button's shadow. */
    val StartCardRing = Color(0x80FFFFFF)
    val StartButtonShadow = Color(0x47162319)
    /** The headline's coloured word: sage to pale, left to right. */
    val Headline = listOf(Color(0xFFAAD6AE), Color(0xFFE6F1E5))
    /** The raised lower half of Progress: [StoicColors.Sheet] with a white 9% line on top. */
    val RaisedHalfEdge = Color(0x17FFFFFF)

    /** Podium blocks of the others (Ranks): a darker sage from the top, a faint ring, a dark inner shade. */
    val PodiumOthers = listOf(0.00f to Color(0xFF719073), 0.42f to Color(0xFF456149), 1.00f to Color(0xFF223426))
    val PodiumRing = Color(0x33BBDCBC)
    val PodiumShade = Color(0xB3131F16)
    /** Your podium block is the best-day tube ([TubeBest], [TubeBestInnerGlow]) with this glow around it. */
    val PodiumYouGlow = Color(0x42AAD6AE)
    /** The ring round a picture sits 3 dp out, with the page colour in the gap. */
    val AvatarRingGap = StoicColors.Background

    /** The template carousel's player (04c): a deep shadow under it (blur 50, 20 down); the stills beside it see-through. */
    val PlayerShadow = Color(0x8C000000)
    const val CAROUSEL_SIDE_ALPHA = 0.42f
    /** Creating (04b): the picture above the line dimmed and greyer; the line's sage glow; the picture's shadow. */
    const val CREATING_BRIGHTNESS = 0.42f
    const val CREATING_SATURATION = 0.7f
    val CreatingLineGlow = Color(0x80AAD6AE)
    val PictureShadow = Color(0x80000000)
    /** The celebration (04f): a radial light at the top over a dark green, its top line, a deep shadow. */
    val CelebrationBase = Color(0xFF131B14)
    val CelebrationLight = listOf(
        0.00f to Color(0x6B86AB89),
        0.60f to Color(0x33374B39),
        1.00f to Color(0x00131B14),
    )
    val CelebrationEdge = Color(0xF2ECF7EC)
    val CelebrationShadow = Color(0x99000000)
    /** The star's disc: the round sage with a 9 dp sage 13% ring and a wide sage glow. */
    val StarHalo = Color(0x21AAD6AE)
    val StarGlow = Color(0x6BAAD6AE)

    /** The journey's pale card (Profile, the journey page): 150°, stops 0 / 34 / 70 / 100; a white 50% ring. */
    val JourneyCard = listOf(
        0.00f to Color(0xFFEEF6EE),
        0.34f to Color(0xFFE4EFE3),
        0.70f to Color(0xFFB3CCB3),
        1.00f to Color(0xFF7D9D7F),
    )
    val JourneyCardRing = Color(0x80FFFFFF)
    /** Profile's streak card: a filled day is a small tube (from the top) with a light glow inside. */
    val StreakTube = listOf(0.00f to Color(0xFFB0D8AF), 0.36f to Color(0xFF8DB38F), 1.00f to Color(0xFF557759))
    val StreakTubeGlow = Color(0xFFA0CBA3)
    /** The soft sage light behind "2026" on Profile's recap card (sage 36% → clear). */
    val RecapGlow = listOf(0.00f to Color(0x5CAAD6AE), 0.70f to Color(0x00AAD6AE))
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

/** Colours drawn over the live camera (Record, In session, breaks, resting), since M4. */
object StoicCameraColors {
    // ---- Record, in session, breaks, resting (Momentum, README 3.4) ----------------------------
    /** Glass over the camera: a see-through fill, a faint ring and a white 12% line on its top edge. */
    val Glass = Color(0x9E141C14)
    val GlassRing = Color(0x3DE4F0E4)
    val GlassEdge = Color(0x1FFFFFFF)
    /** Shade over the camera before recording: dark at the top and the bottom, clear in the middle. */
    val ReadyShade: Brush = Brush.verticalGradient(
        0.00f to Color(0xB80A0C0A),
        0.20f to Color(0x330A0C0A),
        0.40f to Color(0x000A0C0A),
        0.64f to Color(0x6B0A0C0A),
        0.88f to Color(0xF20A0C0A),
        1.00f to Color(0xF20A0C0A),
    )
    /** Shade during a session: darker at the top, where the timer is. */
    val SessionShade: Brush = Brush.verticalGradient(
        0.00f to Color(0xE60A0C0A),
        0.28f to Color(0x990A0C0A),
        0.48f to Color(0x140A0C0A),
        0.66f to Color(0x800A0C0A),
        0.90f to Color(0xF50A0C0A),
        1.00f to Color(0xF50A0C0A),
    )
    /** The viewfinder's four corners. */
    val Corners = Color(0xDBF3F9F3)
    /** Start's white ring and its glow; Stop's glow. */
    val ShutterRing = Color(0xFFF3F9F3)
    val StartGlow = Color(0x4DAAD6AE)
    val StopGlow = Color(0x47AAD6AE)
    /** Rounds still to come in the segment bar. */
    val SegmentEmpty = Color(0x1FFFFFFF)
    /** The break page: a radial shade over the camera, centred 42% down; ticks of the time already gone. */
    val BreakShade = listOf(0.00f to Color(0xE6304031), 0.72f to Color(0xF20D150D), 1.00f to Color(0xF70A0C0A))
    val TickOff = Color(0x33E6EEE6)
    /** The resting screen: pure black; the time in [StoicColors.Muted], the dot and the bar a darker sage (the bar at 50%). */
    val Resting = Color(0xFF000000)
    val RestingAccent = Color(0xFF7EA482)
}
