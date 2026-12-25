package com.ayan.keepup.core.designsystem.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.ayan.keepup.core.designsystem.component.SoftPressIndication

/*
 * Our components read StoicColors / StoicType directly. The Material scheme below only
 * exists so a stock Material 3 piece (dialogs, snackbars) picks up the Stoic sage on the
 * dark Momentum colours instead of default purple. The app is dark only.
 */
private val StoicColorScheme = darkColorScheme(
    primary = StoicColors.Accent,
    onPrimary = StoicColors.OnPrimary,
    primaryContainer = StoicColors.Tint,
    onPrimaryContainer = StoicColors.Accent,
    secondary = StoicColors.Accent,
    onSecondary = StoicColors.OnPrimary,
    secondaryContainer = StoicColors.Tint,
    onSecondaryContainer = StoicColors.Accent,
    background = StoicColors.Background,
    onBackground = StoicColors.Ink,
    surface = StoicColors.Sheet,
    onSurface = StoicColors.Ink,
    surfaceVariant = StoicColors.Surface,
    onSurfaceVariant = StoicColors.Muted,
    surfaceContainer = StoicColors.Surface,
    surfaceContainerHigh = StoicColors.Sheet,
    surfaceContainerHighest = StoicColors.Raised,
    outline = StoicColors.Border,
    outlineVariant = StoicColors.Border,
)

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

/** The app's theme (Momentum, dark). Press feedback is our soft light shade, not Material's ripple. */
@Composable
fun StoicTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = StoicColorScheme, typography = StoicMaterialTypography) {
        CompositionLocalProvider(
            LocalIndication provides SoftPressIndication.OnDark,
            LocalTextStyle provides StoicType.Body.copy(color = StoicColors.Ink),
            LocalTextSelectionColors provides TextSelectionColors(
                handleColor = StoicColors.Accent,
                backgroundColor = StoicColors.Accent.copy(alpha = 0.32f),
            ),
            content = content,
        )
    }
}
