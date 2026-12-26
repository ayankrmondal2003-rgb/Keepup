package com.ayan.keepup.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.GoogleBrandColors

/**
 * Stoic icons, copied path-for-path from the Figma SVGs saved in `ui design/stoic/assets/`.
 * Each keeps its Figma box size and stroke width (Figma scales strokes with the icon, so
 * the same chevron is 0.84 wide at 13 dp and 1.16 at 18 dp). Draw them with
 * `Icon(StoicIcons.Close, tint = …)`: the tint replaces the black used here.
 */
object StoicIcons {
    // ---- Bottom bar (Momentum: 22 dp, stroke 1.6, on Figma's 18-unit paths) ------------
    val NavProgress: ImageVector by lazy {
        navIcon("NavProgress", "M3 14.25H15M4.5 11.25V8.25M9 11.25V3.75M13.5 11.25V6")
    }
    val NavRanks: ImageVector by lazy {
        navIcon(
            "NavRanks",
            "M12 3.75C12.5967 3.75 13.169 3.98705 13.591 4.40901C14.0129 4.83097 14.25 5.40326 14.25 6" +
                "C14.25 6.59674 14.0129 7.16903 13.591 7.59099C13.169 8.01295 12.5967 8.25 12 8.25" +
                "M1.5 15V13.5C1.5 12.5054 1.89509 11.5516 2.59835 10.8483C3.30161 10.1451 4.25544 9.75 5.25 9.75" +
                "H6.75C7.24246 9.75 7.73009 9.847 8.18506 10.0355C8.64003 10.2239 9.05343 10.5001 9.40165 10.8483" +
                "C9.74987 11.1966 10.0261 11.61 10.2145 12.0649C10.403 12.5199 10.5 13.0075 10.5 13.5V15" +
                "M12.75 9.75C13.7446 9.75 14.6984 10.1451 15.4017 10.8483C16.1049 11.5516 16.5 12.5054 16.5 13.5V15" +
                "M6 3A2.25 2.25 0 1 0 6 7.5A2.25 2.25 0 1 0 6 3Z",
        )
    }
    val NavRecord: ImageVector by lazy {
        navIcon(
            "NavRecord",
            "M9 2.25A6.75 6.75 0 1 0 9 15.75A6.75 6.75 0 1 0 9 2.25Z",
            "M9 6.75A2.25 2.25 0 1 0 9 11.25A2.25 2.25 0 1 0 9 6.75Z",
        )
    }
    val NavStudio: ImageVector by lazy {
        navIcon("NavStudio", "M3 7.5H15M6 3.75L8.25 7.5M10.5 3.75L12.75 7.5M3 3.75H15V14.25H3V3.75Z")
    }
    val NavProfile: ImageVector by lazy {
        navIcon(
            "NavProfile",
            "M3 15.75V14.25C3 13.2554 3.39509 12.3016 4.09835 11.5983C4.80161 10.8951 5.75544 10.5 6.75 10.5" +
                "H11.25C12.2446 10.5 13.1984 10.8951 13.9017 11.5983C14.6049 12.3016 15 13.2554 15 14.25V15.75",
            "M9 3A3 3 0 1 0 9 9A3 3 0 1 0 9 3Z",
        )
    }

    // ---- Lists and cards ----------------------------------------------------------------
    /** Film icon in a session row's tile (16 dp). */
    val Film: ImageVector by lazy {
        strokeIcon(
            "Film", 16f, 1.0333f,
            "M2.66667 6.66667H13.3333M5.33333 3.33333L7.33333 6.66667M9.33333 3.33333L11.3333 6.66667" +
                "M2.66667 3.33333H13.3333V12.6667H2.66667V3.33333Z",
        )
    }
    /** Row chevron "›" (13 dp). */
    val Next: ImageVector by lazy { strokeIcon("Next", 13f, 0.8396f, "M4.875 3.25L8.125 6.5L4.875 9.75") }
    /** Back on pushed screens (Settings, About): Figma's "next" chevron mirrored, drawn at 18 dp (not in Figma). */
    val Back: ImageVector by lazy { strokeIcon("Back", 18f, 1.25f, "M11.25 4.5L6.75 9L11.25 13.5") }
    /** Group card icon (19 dp). */
    val Group: ImageVector by lazy {
        strokeIcon(
            "Group", 19f, 1.2271f,
            "M12.6667 3.95833C13.2966 3.95833 13.9006 4.20856 14.346 4.65395C14.7914 5.09935 15.0417 5.70344 15.0417 6.33333" +
                "C15.0417 6.96322 14.7914 7.56731 14.346 8.01271C13.9006 8.45811 13.2966 8.70833 12.6667 8.70833" +
                "M1.58333 15.8333V14.25C1.58333 13.2002 2.00037 12.1934 2.7427 11.451C3.48503 10.7087 4.49185 10.2917 5.54167 10.2917" +
                "H7.125C7.64482 10.2917 8.15954 10.3941 8.63979 10.593C9.12004 10.7919 9.5564 11.0835 9.92396 11.451" +
                "C10.2915 11.8186 10.5831 12.255 10.782 12.7352C10.9809 13.2155 11.0833 13.7302 11.0833 14.25V15.8333" +
                "M13.4583 10.2917C14.5081 10.2917 15.515 10.7087 16.2573 11.451C16.9996 12.1934 17.4167 13.2002 17.4167 14.25V15.8333" +
                "M6.33333 3.16667A2.375 2.375 0 1 0 6.33333 7.91667A2.375 2.375 0 1 0 6.33333 3.16667Z",
        )
    }
    /**
     * Settings gear (not in Figma; drawn on a 24 grid in the same thin stroke style and shown
     * at 19 dp like the group icon).
     */
    val Settings: ImageVector by lazy {
        strokeIcon(
            "Settings", 19f, 1.5f,
            "M12 9A3 3 0 1 0 12 15A3 3 0 1 0 12 9Z",
            "M12 2V5M12 19V22M4.9 4.9L7 7M17 17L19.1 19.1M2 12H5M19 12H22M4.9 19.1L7 17M17 7L19.1 4.9",
            viewport = 24f,
        )
    }
    /** "Daily goal reached" tick (15 dp). */
    val Check: ImageVector by lazy { strokeIcon("Check", 15f, 0.96875f, "M3.125 7.5L5.625 10L11.875 3.75") }
    /** Tick inside the 15 dp badge of the selected template (10 dp). */
    val CheckSmall: ImageVector by lazy { strokeIcon("CheckSmall", 10f, 0.6875f, "M2.08333 5L3.75 6.66667L7.91667 2.5") }
    /** "Share video" (16 dp). */
    val Share: ImageVector by lazy {
        strokeIcon("Share", 16f, 1.1f, "M8 10.6667V2M11.3333 5.33333L8 2L4.66667 5.33333M3.33333 8V13.3333H12.6667V8")
    }

    // ---- Share sheet (03c, 18 dp, in 36 dp tiles) ------------------------------------------
    /** Instagram Story. */
    val Camera: ImageVector by lazy {
        strokeIcon(
            "Camera", 18f, 1.275f,
            "M12.75 4.5H12.825M5.25 2.25H12.75C13.5456 2.25 14.3087 2.56607 14.8713 3.12868C15.4339 3.69129 15.75 4.45435 15.75 5.25V12.75C15.75 13.5456 15.4339 14.3087 14.8713 14.8713C14.3087 15.4339 13.5456 15.75 12.75 15.75H5.25C4.45435 15.75 3.69129 15.4339 3.12868 14.8713C2.56607 14.3087 2.25 13.5456 2.25 12.75V5.25C2.25 4.45435 2.56607 3.69129 3.12868 3.12868C3.69129 2.56607 4.45435 2.25 5.25 2.25ZM9 6C8.20435 6 7.44129 6.31607 6.87868 6.87868C6.31607 7.44129 6 8.20435 6 9C6 9.79565 6.31607 10.5587 6.87868 11.1213C7.44129 11.6839 8.20435 12 9 12C9.79565 12 10.5587 11.6839 11.1213 11.1213C11.6839 10.5587 12 9.79565 12 9C12 8.20435 11.6839 7.44129 11.1213 6.87868C10.5587 6.31607 9.79565 6 9 6Z",
        )
    }
    /** Instagram Reel, and (at 29 dp) "Creating your time-lapse". */
    val Clip: ImageVector by lazy {
        strokeIcon("Clip", 18f, 1.275f, "M3 7.5H15M6 3.75L8.25 7.5M10.5 3.75L12.75 7.5M3 3.75H15V14.25H3V3.75Z")
    }
    /** Instagram Story of a photo post (03d). */
    val Photo: ImageVector by lazy {
        strokeIcon("Photo", 18f, 1.275f, "M3 12.75L6.75 9L9.75 12L12 9.75L15 12.75M12 6H12.0075M2.25 3H15.75V15H2.25V3Z")
    }
    /** WhatsApp Status. */
    val Message: ImageVector by lazy {
        strokeIcon(
            "Message", 18f, 1.275f,
            "M6.75 6.75L8.25 9L10.5 10.5M15 8.25C15.0095 9.30778 14.7392 10.3493 14.2165 11.2689C13.6938 12.1886 12.9372 12.9537 12.0235 13.4867C11.1097 14.0197 10.0713 14.3016 9.01353 14.304C7.95571 14.3063 6.91608 14.029 6 13.5L3 14.25L3.75 11.25C3.30891 10.4523 3.05538 9.56452 3.00866 8.65416C2.96195 7.7438 3.12327 6.83476 3.48039 5.99607C3.83751 5.15738 4.38103 4.41108 5.06968 3.81385C5.75834 3.21661 6.57402 2.78414 7.4548 2.54926C8.33558 2.31439 9.2583 2.28329 10.1529 2.45832C11.0475 2.63336 11.8904 3.00993 12.6177 3.55944C13.3451 4.10896 13.9376 4.81696 14.3504 5.62971C14.7631 6.44245 14.9853 7.33856 15 8.25Z",
        )
    }
    /** More apps (three dots). */
    val More: ImageVector by lazy { strokeIcon("More", 18f, 1.275f, "M3.75 9H3.825M9 9H9.075M14.25 9H14.325") }
    /** Save MP4. */
    val Download: ImageVector by lazy {
        strokeIcon("Download", 18f, 1.275f, "M9 2.25V11.25M12.75 7.5L9 11.25L5.25 7.5M3.75 12.75V15.75H14.25V12.75")
    }

    // ---- Milestones and journeys (Phase 4 T4; not in Figma) ------------------------------------
    /** A new record's badge: a filled five-pointed star (18 dp). */
    val Star: ImageVector by lazy {
        ImageVector.Builder("Star", 18.dp, 18.dp, 18f, 18f).apply {
            addPath(
                pathData = addPathNodes("M9.00 1.40L11.17 6.61L16.80 7.07L12.51 10.74L13.82 16.23L9.00 13.29L4.18 16.23L5.49 10.74L1.20 7.07L6.83 6.61Z"),
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1f,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    /** A journey: a small flag on a pole (18 dp, Profile's journey card). */
    val Flag: ImageVector by lazy { strokeIcon("Flag", 18f, 1.275f, "M4.5 15.75V2.25M4.5 3H13.5L11.25 6.375L13.5 9.75H4.5") }

    /** The trophy case (T6; not in Figma): a cup with handles on a stand. */
    val Trophy: ImageVector by lazy {
        strokeIcon(
            "Trophy", 18f, 1.275f,
            "M5.25 2.25H12.75V6.75A3.75 3.75 0 0 1 5.25 6.75Z",
            "M5.25 3.75H3.375V5.25A2.25 2.25 0 0 0 5.625 7.5M12.75 3.75H14.625V5.25A2.25 2.25 0 0 1 12.375 7.5",
            "M9 10.5V13.5M6.375 13.5H11.625V15.75H6.375Z",
        )
    }

    // ---- Breaks ---------------------------------------------------------------------------
    /** "On a break" (28 dp, in a 60 dp circle). */
    val Clock: ImageVector by lazy {
        strokeIcon(
            "Clock", 28f, 2.1f,
            "M14 8.16667V14L17.5 16.3333M14 3.5C12.6211 3.5 11.2557 3.77159 9.98182 4.29927C8.70791 4.82694 7.55039 5.60036 6.57538 6.57538C5.60036 7.55039 4.82694 8.70791 4.29927 9.98182C3.77159 11.2557 3.5 12.6211 3.5 14C3.5 15.3789 3.77159 16.7443 4.29927 18.0182C4.82694 19.2921 5.60036 20.4496 6.57538 21.4246C7.55039 22.3996 8.70791 23.1731 9.98182 23.7007C11.2557 24.2284 12.6211 24.5 14 24.5C15.3789 24.5 16.7443 24.2284 18.0182 23.7007C19.2921 23.1731 20.4496 22.3996 21.4246 21.4246C22.3996 20.4496 23.1731 19.2921 23.7007 18.0182C24.2284 16.7443 24.5 15.3789 24.5 14C24.5 12.6211 24.2284 11.2557 23.7007 9.98182C23.1731 8.70791 22.3996 7.55039 21.4246 6.57538C20.4496 5.60036 19.2921 4.82694 18.0182 4.29927C16.7443 3.77159 15.3789 3.5 14 3.5Z",
        )
    }
    /** "Break complete" (28 dp, in a 60 dp circle). */
    val CheckLarge: ImageVector by lazy { strokeIcon("CheckLarge", 28f, 2.1f, "M5.83333 14L10.5 18.6667L22.1667 7") }

    // ---- Sheets and menus -------------------------------------------------------------------
    /** Close a bottom sheet (18 dp, in a 40 dp circle). */
    val Close: ImageVector by lazy { strokeIcon("Close", 18f, 1.2375f, "M4.5 4.5L13.5 13.5M13.5 4.5L4.5 13.5") }
    /** Close a floating menu (16 dp, in a 36 dp circle). */
    val CloseSmall: ImageVector by lazy { strokeIcon("CloseSmall", 16f, 1.2f, "M4 4L12 12M12 4L4 12") }

    // ---- Camera -------------------------------------------------------------------------------
    /** "Swipe up for preferences" chevron (16 dp). */
    val Up: ImageVector by lazy { strokeIcon("Up", 16f, 1.1f, "M4 10L8 6L12 10") }
    /** Pause bars inside the round pause control (28 dp). */
    val Pause: ImageVector by lazy { strokeIcon("Pause", 28f, 2.1f, "M10.5 5.83333V22.1667M17.5 5.83333V22.1667") }

    /**
     * Resume (not in Figma): a play triangle drawn like the pause bars (28 dp, 2.1 stroke,
     * round joins), filled so it weighs about the same as the two bars.
     */
    val Resume: ImageVector by lazy {
        ImageVector.Builder("Resume", 28.dp, 28.dp, 28f, 28f).apply {
            addPath(
                pathData = addPathNodes("M10.5 7.5L20.5 14L10.5 20.5Z"),
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    // ---- Background sounds (not in Figma; the Phase 1 line icons, 24 viewBox, stroke 1.7) ------
    val Silence: ImageVector by lazy { strokeIcon("Silence", 24f, 1.7f, "M5 9v6h4l5 4V5L9 9zM17 9l4 6M21 9l-4 6") }
    val Rain: ImageVector by lazy {
        strokeIcon("Rain", 24f, 1.7f, "M7 15a4 4 0 0 1 .5-8 5 5 0 0 1 9.5 1.5A3.5 3.5 0 0 1 17 15M8 18l-1 2M12 18l-1 2M16 18l-1 2")
    }
    val LoFi: ImageVector by lazy { strokeIcon("LoFi", 24f, 1.7f, "M3 14v-2a9 9 0 0 1 18 0v2M3 14h3v5H3zM18 14h3v5h-3z") }
    val Cafe: ImageVector by lazy {
        strokeIcon("Cafe", 24f, 1.7f, "M4 8h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10h2a2 2 0 0 1 0 4h-2M8 3v2M12 3v2")
    }

    // ---- Logo ----------------------------------------------------------------------------------
    /**
     * The "hourglass S" symbol (two filled shapes, viewBox 60×64). Figma draws it inset
     * 16.67% left/right and 14.44% top/bottom inside a square box; see StoicLogo.
     */
    val StoicSymbol: ImageVector by lazy {
        ImageVector.Builder("StoicSymbol", 60.dp, 64.dp, 60f, 64f).apply {
            addPath(addPathNodes("M0 0H60V15H21L39 25L19 35L0 25V0Z"), fill = SolidColor(Color.Black))
            addPath(addPathNodes("M60 64H0V49H39L21 39L41 29L60 39V64Z"), fill = SolidColor(Color.Black))
        }.build()
    }

    /**
     * Google's "G" (18 × 18), path for path from Google's sign-in button assets, in its own colours.
     * Draw it with `Image`, never `Icon`: a tint would repaint it in one colour.
     */
    val GoogleG: ImageVector by lazy {
        ImageVector.Builder("GoogleG", 18.dp, 18.dp, 18f, 18f).apply {
            addPath(
                addPathNodes("M17.64 9.2045c0-.6381-.0573-1.2518-.1636-1.8409H9v3.4814h4.8436c-.2086 1.125-.8427 2.0782-1.7959 2.7164v2.2581h2.9087c1.7018-1.5668 2.6836-3.874 2.6836-6.615z"),
                fill = SolidColor(GoogleBrandColors.Blue),
            )
            addPath(
                addPathNodes("M9 18c2.43 0 4.4673-.806 5.9564-2.1805l-2.9087-2.2581c-.8059.54-1.8368.8591-3.0477.8591-2.3441 0-4.3282-1.5832-5.036-3.7104H.9574v2.3318C2.4382 15.9832 5.4818 18 9 18z"),
                fill = SolidColor(GoogleBrandColors.Green),
            )
            addPath(
                addPathNodes("M3.964 10.71c-.18-.54-.2822-1.1168-.2822-1.71s.1023-1.17.2823-1.71V4.9582H.9573A8.9965 8.9965 0 0 0 0 9c0 1.4523.3477 2.8268.9573 4.0418L3.964 10.71z"),
                fill = SolidColor(GoogleBrandColors.Yellow),
            )
            addPath(
                addPathNodes("M9 3.5795c1.3214 0 2.5077.4541 3.4405 1.346l2.5813-2.5814C13.4632.8918 11.426 0 9 0 5.4818 0 2.4382 2.0168.9573 4.9582L3.964 7.29C4.6718 5.1627 6.6559 3.5795 9 3.5795z"),
                fill = SolidColor(GoogleBrandColors.Red),
            )
        }.build()
    }

    // ---- builder -------------------------------------------------------------------------------

    /** A bottom bar icon: Figma's 18-unit path drawn 22 dp with a 1.6 dp stroke (Momentum, README 6). */
    private fun navIcon(name: String, vararg paths: String) = strokeIcon(name, 22f, 1.6f * 18f / 22f, *paths, viewport = 18f)

    /** The streak flame (24 grid, drawn 21 dp, stroke 1.7). */
    val Flame: ImageVector by lazy {
        strokeIcon(
            "Flame", 21f, 1.7f * 24f / 21f,
            "M12 21c3.9 0 6.5-2.6 6.5-6.2 0-3.3-1.9-5.2-3.4-7.1-1.2-1.5-1.8-2.9-1.7-4.7-2.6 1-4.3 3.3-4.2 6.2-1-.5-1.6-1.4-1.8-2.5-1.3 1.7-1.9 3.9-1.9 6.2C5.5 18.3 8.1 21 12 21Z",
            "M12 21c1.7 0 2.9-1.2 2.9-2.9 0-1.7-1.2-2.6-2.1-4.1-1.7.9-3.7 2.2-3.7 4.2C9.1 19.8 10.3 21 12 21Z",
            viewport = 24f,
        )
    }

    /** A rising line ("18% more than last week"; 24 grid, drawn 17 dp, stroke 1.8). */
    val Rise: ImageVector by lazy {
        strokeIcon("Rise", 17f, 1.8f * 24f / 17f, "M4 16.5L9.5 11L13 14.5L20 7.5M15 7.5H20V12.5", viewport = 24f)
    }

    /** Inside the bar's raised Record button: the kit's camera (24 grid), drawn 26 dp with a 2 dp line. */
    val RecordCamera: ImageVector by lazy {
        strokeIcon(
            "RecordCamera", 26f, 2f * 24f / 26f,
            "M4 8H7.5L9 5.5H15L16.5 8H20V18.5H4ZM12 9.7A3.3 3.3 0 1 0 12 16.3A3.3 3.3 0 1 0 12 9.7Z",
            viewport = 24f,
        )
    }

    /** "Night Owls ▾": the chevron that opens the group list (24 grid, drawn 17 dp, stroke 1.8). */
    val Down: ImageVector by lazy { strokeIcon("Down", 17f, 1.8f * 24f / 17f, "M6 9.5L12 15.5L18 9.5", viewport = 24f) }

    /** The chevron at the end of a ranking row (24 grid, drawn 18 dp, stroke 1.6). */
    val RowNext: ImageVector by lazy { strokeIcon("RowNext", 18f, 1.6f * 24f / 18f, "M9 5.5L15.5 12L9 18.5", viewport = 24f) }

    /** Two people in the group card's icon tile (the kit's "ranks", drawn 23 dp, stroke 1.7). */
    val GroupTile: ImageVector by lazy {
        strokeIcon(
            "GroupTile", 23f, 1.7f * 18f / 23f,
            "M12 3.75A2.25 2.25 0 0 1 12 8.25M1.5 15V13.5A3.75 3.75 0 0 1 5.25 9.75H6.75A3.75 3.75 0 0 1 10.5 13.5V15" +
                "M12.75 9.75A3.75 3.75 0 0 1 16.5 13.5V15M6 3A2.25 2.25 0 1 0 6 7.5A2.25 2.25 0 1 0 6 3Z",
            viewport = 18f,
        )
    }

    /**
     * An icon of the Momentum kit (`ui design/momentum/source/kit.mjs`) drawn [size] dp wide with a
     * [stroke] dp line and round ends, like the kit's `ic(name, size, colour, stroke)`. Made once
     * for each size and line.
     */
    fun kit(icon: KitIcon, size: Float, stroke: Float): ImageVector = kitCache.getOrPut(Triple(icon, size, stroke)) {
        strokeIcon(icon.name, size, stroke * icon.grid / size, *icon.paths, viewport = icon.grid)
    }

    private val kitCache = mutableMapOf<Triple<KitIcon, Float, Float>, ImageVector>()

    /**
     * A filled mark of the kit (`fillIc`: play, star) [size] dp wide: the shape filled and outlined
     * with a 1.6 line on its 24 grid, so its corners are slightly round.
     */
    fun kitFilled(icon: KitFill, size: Float): ImageVector = kitFilledCache.getOrPut(icon to size) {
        ImageVector.Builder(icon.name, size.dp, size.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes(icon.path),
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    private val kitFilledCache = mutableMapOf<Pair<KitFill, Float>, ImageVector>()

    private fun strokeIcon(
        name: String,
        size: Float,
        strokeWidth: Float,
        vararg paths: String,
        viewport: Float = size,
    ) = ImageVector.Builder(name, size.dp, size.dp, viewport, viewport).apply {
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
}

/** The kit's icons the app draws through [StoicIcons.kit]: their grid and paths, copied from `kit.mjs`. */
enum class KitIcon(val grid: Float, vararg val paths: String) {
    Close(24f, "M6 6L18 18M18 6L6 18"),
    Flip(24f, "M4 10A8 8 0 0 1 18.5 7M20 14A8 8 0 0 1 5.5 17M18.8 3.5V7.3H15M5.2 20.5V16.7H9"),
    Sliders(24f, "M4 8H10M16 8H20M13 5A3 3 0 1 0 13 11A3 3 0 1 0 13 5ZM4 16H8M14 16H20M11 13A3 3 0 1 0 11 19A3 3 0 1 0 11 13Z"),
    Rain(24f, "M7 15a4 4 0 0 1 .5-8 5 5 0 0 1 9.5 1.5A3.5 3.5 0 0 1 17 15M8 18l-1 2M12 18l-1 2M16 18l-1 2"),
    Silence(24f, "M5 9v6h4l5 4V5L9 9zM17 9l4 6M21 9l-4 6"),
    LoFi(24f, "M3 14v-2a9 9 0 0 1 18 0v2M3 14h3v5H3zM18 14h3v5h-3z"),
    Cafe(24f, "M4 8h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10h2a2 2 0 0 1 0 4h-2M8 3v2M12 3v2"),
    Pause(28f, "M10.5 5.833V22.167M17.5 5.833V22.167"),
    Up(24f, "M6 14.5L12 8.5L18 14.5"),
    Down(24f, "M6 9.5L12 15.5L18 9.5"),
    Arrow(24f, "M7 17L17 7M8.5 7H17V15.5"),
    /** First launch's "Next →" (06b). */
    Forward(24f, "M4.5 12H19.5M13.5 6L19.5 12L13.5 18"),
    Moon(24f, "M19.5 14.2A7.8 7.8 0 1 1 9.8 4.5A6.2 6.2 0 0 0 19.5 14.2Z"),
    Padlock(24f, "M6.5 11H17.5V19.5H6.5ZM8.5 11V8A3.5 3.5 0 0 1 15.5 8V11"),
    Dim(24f, "M12 8A4 4 0 1 0 12 16A4 4 0 1 0 12 8ZM12 3.5V4.5M12 19.5V20.5M3.5 12H4.5M19.5 12H20.5M6 6L6.7 6.7M17.3 17.3L18 18M6 18L6.7 17.3M17.3 6.7L18 6"),
    UpDown(24f, "M8 9.5L12 5.5L16 9.5M8 14.5L12 18.5L16 14.5"),
    Back(24f, "M15 5.5L8.5 12L15 18.5"),
    Next(24f, "M9 5.5L15.5 12L9 18.5"),
    Share(24f, "M12 15.5V4M16.5 8L12 4L7.5 8M5 12.5V19.5H19V12.5"),
    More(24f, "M5.5 12H5.51M12 12H12.01M18.5 12H18.51"),
    Download(24f, "M12 4V15.5M16.5 11.5L12 15.5L7.5 11.5M5 15V20H19V15"),
    Camera(24f, "M4 8H7.5L9 5.5H15L16.5 8H20V18.5H4ZM12 9.7A3.3 3.3 0 1 0 12 16.3A3.3 3.3 0 1 0 12 9.7Z"),
    Clip(24f, "M7.5 3.5H16.5V20.5H7.5ZM10.5 9.3V14.7L14.7 12Z"),
    Chat(24f, "M4.5 19.5L5.8 15.7A8 8 0 1 1 8.6 18.5ZM9 10.5H15M9 13.5H13"),
    Photo(18f, "M3 12.75L6.75 9L9.75 12L12 9.75L15 12.75M12 6H12.0075M2.25 3H15.75V15H2.25V3Z"),
    Plus(24f, "M12 5.5V18.5M5.5 12H18.5"),
    Minus(24f, "M5.5 12H18.5"),
    Gear(
        24f,
        "M12 9.1A2.9 2.9 0 1 0 12 14.9A2.9 2.9 0 1 0 12 9.1Z",
        "M9.98 5.09L10.41 2.74L13.59 2.74L14.02 5.09L15.45 5.68L17.43 4.32L19.68 6.57L18.32 8.55L18.91 9.98L21.26 10.41" +
            "L21.26 13.59L18.91 14.02L18.32 15.45L19.68 17.43L17.43 19.68L15.45 18.32L14.02 18.91L13.59 21.26L10.41 21.26L9.98 18.91" +
            "L8.55 18.32L6.57 19.68L4.32 17.43L5.68 15.45L5.09 14.02L2.74 13.59L2.74 10.41L5.09 9.98L5.68 8.55L4.32 6.57L6.57 4.32L8.55 5.68Z",
    ),
    Pencil(24f, "M5 19L5.9 15.2L15.7 5.4L18.6 8.3L8.8 18.1Z"),
    Freeze(24f, "M12 3.5V20.5M4.6 7.75L19.4 16.25M19.4 7.75L4.6 16.25M9.5 4.8L12 7L14.5 4.8M9.5 19.2L12 17L14.5 19.2"),
    Flag(18f, "M4.5 15.75V2.25M4.5 3H13.5L11.25 6.375L13.5 9.75H4.5"),
    /** Two people (the kit's "ranks"; sign-in's "What friends see"). */
    People(
        18f,
        "M12 3.75A2.25 2.25 0 0 1 12 8.25M1.5 15V13.5A3.75 3.75 0 0 1 5.25 9.75H6.75A3.75 3.75 0 0 1 10.5 13.5V15" +
            "M12.75 9.75A3.75 3.75 0 0 1 16.5 13.5V15M6 3A2.25 2.25 0 1 0 6 7.5A2.25 2.25 0 1 0 6 3Z",
    ),
    /** Kudos (S3; not in the kit, drawn for Stoic in its style): a raised thumb. */
    Kudos(
        24f,
        "M3.5 10.5H7V20H3.5Z",
        "M7 10.5L10.6 3.6C11.9 3.6 13 4.6 12.8 6L12.3 9.5H18.2C19.5 9.5 20.4 10.7 20.1 12L18.7 18.4C18.5 19.4 17.6 20 16.6 20H7",
    ),
}

/** The kit's filled marks (`fillIc` in `kit.mjs`), drawn through [StoicIcons.kitFilled]. */
enum class KitFill(val path: String) {
    Play("M8 5.5L18.5 12L8 18.5Z"),
    Star("M12 3.2L14.7 9L21 9.7L16.3 14L17.6 20.3L12 17.1L6.4 20.3L7.7 14L3 9.7L9.3 9Z"),
    /** [KitIcon.Kudos] filled: the kudos the user gave (S3). Thumb and cuff stay apart. */
    Kudos(
        "M7.6 10.5L10.9 3.6C12.1 3.6 13.1 4.6 12.9 6L12.4 9.5H18.2C19.5 9.5 20.4 10.7 20.1 12L18.7 18.4" +
            "C18.5 19.4 17.6 20 16.6 20H7.6ZM3 10.5H5.4V20H3Z",
    ),
}
