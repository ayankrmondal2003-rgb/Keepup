package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.runtime.remember
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.SoftPressIndication

/*
 * Our components read StoicColors / StoicType directly. The Material scheme below only
 * exists so a stock Material 3 piece (dialogs, snackbars) picks up the Stoic sage on the
 * Momentum colours instead of default purple: dark or light, from the set in use.
 */
private fun materialScheme(c: StoicColorSet) = if (c.isLight) {
    lightColorScheme(
        primary = c.Accent,
        onPrimary = c.OnPrimary,
        primaryContainer = c.Tint,
        onPrimaryContainer = c.Accent,
        secondary = c.Accent,
        onSecondary = c.OnPrimary,
        secondaryContainer = c.Tint,
        onSecondaryContainer = c.Accent,
        background = c.Background,
        onBackground = c.Ink,
        surface = c.Sheet,
        onSurface = c.Ink,
        surfaceVariant = c.Surface,
        onSurfaceVariant = c.Muted,
        surfaceContainer = c.Surface,
        surfaceContainerHigh = c.Sheet,
        surfaceContainerHighest = c.Raised,
        outline = c.Border,
        outlineVariant = c.Border,
    )
} else {
    darkColorScheme(
        primary = c.Accent,
        onPrimary = c.OnPrimary,
        primaryContainer = c.Tint,
        onPrimaryContainer = c.Accent,
        secondary = c.Accent,
        onSecondary = c.OnPrimary,
        secondaryContainer = c.Tint,
        onSecondaryContainer = c.Accent,
        background = c.Background,
        onBackground = c.Ink,
        surface = c.Sheet,
        onSurface = c.Ink,
        surfaceVariant = c.Surface,
        onSurfaceVariant = c.Muted,
        surfaceContainer = c.Surface,
        surfaceContainerHigh = c.Sheet,
        surfaceContainerHighest = c.Raised,
        outline = c.Border,
        outlineVariant = c.Border,
    )
}

private val DarkMaterialScheme = materialScheme(DarkColorSet)
private val LightMaterialScheme = materialScheme(LightColorSet)

private val StoicMaterialTypography = Typography(
    headlineMedium = StoicType.SheetTitle,
    titleLarge = StoicType.MenuTitle,
    titleMedium = StoicType.SectionTitle,
    bodyLarge = StoicType.Input,
    bodyMedium = StoicType.Body,
    bodySmall = StoicType.BodySmall,
    labelLarge = StoicType.ButtonSmall,
    labelMedium = StoicType.Chip,
    labelSmall = StoicType.Label,
)

/**
 * How big the whole interface is drawn: the text and the boxes around it together. 1 = the
 * Momentum drawings' sizes (1 CSS px = 1 dp, font px = sp); the owner found those big on the phone
 * (25 Dec 2026), so everything is drawn a tenth smaller, like one step down in Android's own
 * "Screen zoom". It is applied once, in [StoicTheme], by scaling the screen density: every dp and
 * sp in the app follows, so the layouts keep the drawings' proportions, and the phone's font size
 * setting still works on top. Not scaled: the splash ([UnscaledUi]), the Stoic logo, the pictures
 * people save or share (drawn in pixels) and the home-screen widget (its own window).
 */
const val UI_SCALE = 0.9f

/** The scale in use here (1 in previews of parts drawn outside [StoicTheme]). */
val LocalUiScale = staticCompositionLocalOf { 1f }

/** The app's scaled density, so a dialog's own window (which starts again from the phone's) can use it too. */
private val LocalAppDensity = staticCompositionLocalOf<Density?> { null }

/** The app's touch settings ([withTouchTarget]), for a dialog's own window too. */
private val LocalAppViewConfiguration = staticCompositionLocalOf<ViewConfiguration?> { null }

/**
 * The phone's touch settings with Compose's smallest touch area set to [size]: a tappable part
 * drawn smaller than that still takes touches from that area round it (when nothing else is
 * there), without growing on screen.
 */
private class TouchTargetConfiguration(val base: ViewConfiguration, size: Dp) : ViewConfiguration by base {
    override val minimumTouchTargetSize: DpSize = DpSize(size, size)
}

private fun ViewConfiguration.withTouchTarget(size: Dp): ViewConfiguration =
    TouchTargetConfiguration((this as? TouchTargetConfiguration)?.base ?: this, size)

/**
 * The app's theme (Momentum): dark, or light when [light] (Settings → Appearance, light Momentum L1).
 * Press feedback is our soft shade, not Material's ripple.
 */
@Composable
fun StoicTheme(uiScale: Float = UI_SCALE, light: Boolean = false, content: @Composable () -> Unit) {
    // Nested themes (previews, debug stills) scale from the phone's density only once.
    val current = LocalDensity.current
    val phoneDensity = current.density / LocalUiScale.current
    val scaled = Density(phoneDensity * uiScale, current.fontScale)
    val phoneTouch = LocalViewConfiguration.current
    val touch = remember(phoneTouch, uiScale) { phoneTouch.withTouchTarget(48.dp / uiScale) }
    val darkScreens = remember { DarkScreens() }
    CompositionLocalProvider(
        LocalDarkScreens provides darkScreens,
        LocalDensity provides scaled,
        LocalAppDensity provides scaled,
        LocalUiScale provides uiScale,
        // Touch areas stay at least 48 dp on the screen itself (README 8.12), not 48 scaled dp.
        LocalMinimumInteractiveComponentSize provides 48.dp / uiScale,
        LocalViewConfiguration provides touch,
        LocalAppViewConfiguration provides touch,
    ) {
        StoicLook(light, content)
    }
}

/**
 * Draws [content] in the light or the dark colour set: every StoicColors / StoicSurfaces name read
 * inside follows it, and so do Material's scheme and the press feedback. Changing [light] redraws
 * at once (no restart): the sets are static composition locals, so the whole content is redrawn.
 */
@Composable
fun StoicLook(light: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalStoicColors provides if (light) LightColorSet else DarkColorSet,
        LocalStoicSurfaces provides if (light) LightSurfaceSet else DarkSurfaceSet,
    ) {
        StoicMaterialTheme(content)
    }
}

/**
 * Always dark, also in the light look (light README 1): everything over the camera (Record, its
 * sheets and dialogs, breaks, the resting screen) and what sits on a photo.
 */
@Composable
fun DarkLook(content: @Composable () -> Unit) {
    // Always the same call, whatever the app's look: an `if` here would make Compose throw the
    // content away and build it again when the look changes (found on the phone: the camera
    // stopped when the phone's dark mode changed during a recording with "Same as phone").
    StoicLook(light = false, content)
}

/**
 * For the content of a Compose `Dialog`: its window starts again from the phone's density, so
 * this puts the app's scale back (without it a dialog would be drawn a tenth bigger than the app).
 */
@Composable
fun KeepUiScale(content: @Composable () -> Unit) {
    val app = LocalAppDensity.current
    val touch = LocalAppViewConfiguration.current
    if (app == null || touch == null) {
        content()
    } else {
        CompositionLocalProvider(LocalDensity provides app, LocalViewConfiguration provides touch, content = content)
    }
}

/** Draws [content] at the drawings' own size, whatever [UI_SCALE] is: the splash's logo reveal. */
@Composable
fun UnscaledUi(content: @Composable () -> Unit) {
    val current = LocalDensity.current
    val scale = LocalUiScale.current
    val touch = LocalViewConfiguration.current
    CompositionLocalProvider(
        LocalDensity provides Density(current.density / scale, current.fontScale),
        LocalUiScale provides 1f,
        LocalMinimumInteractiveComponentSize provides 48.dp,
        LocalViewConfiguration provides remember(touch) { touch.withTouchTarget(48.dp) },
        content = content,
    )
}

@Composable
private fun StoicMaterialTheme(content: @Composable () -> Unit) {
    val light = StoicColors.current.isLight
    MaterialTheme(colorScheme = if (light) LightMaterialScheme else DarkMaterialScheme, typography = StoicMaterialTypography) {
        CompositionLocalProvider(
            // A soft dark shade on light pages, a soft light one on dark pages (light README 3.2).
            LocalIndication provides if (light) SoftPressIndication.OnLight else SoftPressIndication.OnDark,
            LocalTextStyle provides StoicType.Body.copy(color = StoicColors.Ink),
            LocalTextSelectionColors provides TextSelectionColors(
                handleColor = StoicColors.Accent,
                backgroundColor = StoicColors.Accent.copy(alpha = 0.32f),
            ),
            content = content,
        )
    }
}
