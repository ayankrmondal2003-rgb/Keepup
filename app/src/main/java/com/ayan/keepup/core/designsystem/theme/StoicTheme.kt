package com.ayan.keepup.core.designsystem.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.ayan.keepup.core.designsystem.component.SoftPressIndication

/*
 * Our components read StoicColors / StoicType directly. The Material scheme below only
 * exists so a stock Material 3 piece (dialogs, snackbars) picks up the Stoic greens
 * instead of default purple.
 */
private val StoicColorScheme = lightColorScheme(
    primary = StoicColors.PrimaryDark,
    onPrimary = StoicColors.OnPrimary,
    primaryContainer = StoicColors.Tint,
    onPrimaryContainer = StoicColors.Primary,
    secondary = StoicColors.Primary,
    onSecondary = StoicColors.OnPrimary,
    secondaryContainer = StoicColors.Tint,
    onSecondaryContainer = StoicColors.Primary,
    background = StoicColors.Background,
    onBackground = StoicColors.Ink,
    surface = StoicColors.Background,
    onSurface = StoicColors.Ink,
    surfaceVariant = StoicColors.Tint,
    onSurfaceVariant = StoicColors.Muted,
    surfaceContainer = StoicColors.Surface,
    surfaceContainerHigh = StoicColors.Background,
    surfaceContainerHighest = StoicColors.Background,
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

/**
 * The Stoic theme. Screens move to it one by one in R2–R8 (until then the old screens
 * keep [FocusTheme]). Press feedback is our soft shade, not Material's ripple.
 */
@Composable
fun StoicTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = StoicColorScheme, typography = StoicMaterialTypography) {
        CompositionLocalProvider(
            LocalIndication provides SoftPressIndication.OnLight,
            LocalTextStyle provides StoicType.Body.copy(color = StoicColors.Ink),
            LocalTextSelectionColors provides TextSelectionColors(
                handleColor = StoicColors.Primary,
                backgroundColor = StoicColors.Primary.copy(alpha = 0.25f),
            ),
            content = content,
        )
    }
}
