package com.ayan.keepup.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Stoic icons, copied path-for-path from the Figma SVGs saved in `ui design/stoic/assets/`.
 * Each keeps its Figma box size and stroke width (Figma scales strokes with the icon, so
 * the same chevron is 0.84 wide at 13 dp and 1.16 at 18 dp). Draw them with
 * `Icon(StoicIcons.Close, tint = …)`: the tint replaces the black used here.
 */
object StoicIcons {
    // ---- Bottom bar (18 dp, stroke 1.1625) ---------------------------------------------
    val NavProgress: ImageVector by lazy {
        strokeIcon("NavProgress", 18f, 1.1625f, "M3 14.25H15M4.5 11.25V8.25M9 11.25V3.75M13.5 11.25V6")
    }
    val NavRanks: ImageVector by lazy {
        strokeIcon(
            "NavRanks", 18f, 1.1625f,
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
        strokeIcon(
            "NavRecord", 18f, 1.1625f,
            "M9 2.25A6.75 6.75 0 1 0 9 15.75A6.75 6.75 0 1 0 9 2.25Z",
            "M9 6.75A2.25 2.25 0 1 0 9 11.25A2.25 2.25 0 1 0 9 6.75Z",
        )
    }
    val NavStudio: ImageVector by lazy {
        strokeIcon("NavStudio", 18f, 1.1625f, "M3 7.5H15M6 3.75L8.25 7.5M10.5 3.75L12.75 7.5M3 3.75H15V14.25H3V3.75Z")
    }
    val NavProfile: ImageVector by lazy {
        strokeIcon(
            "NavProfile", 18f, 1.1625f,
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

    // ---- builder -------------------------------------------------------------------------------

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
