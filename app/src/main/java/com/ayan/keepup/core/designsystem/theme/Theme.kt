package com.ayan.keepup.core.designsystem.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import com.ayan.keepup.core.designsystem.component.SoftPressIndication
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/*
 * Our own components read FocusColors / FocusType directly. This Material theme
 * exists so that any stock Material 3 component we use (text fields, dialogs,
 * snackbars) also picks up the study palette instead of default purple.
 */
private val FocusColorScheme = lightColorScheme(
    primary = FocusColors.Sage,
    onPrimary = FocusColors.White,
    primaryContainer = FocusColors.SageLight,
    onPrimaryContainer = FocusColors.SageInk,
    secondary = FocusColors.LilacInk,
    secondaryContainer = FocusColors.Lilac,
    onSecondaryContainer = FocusColors.LilacInk,
    tertiary = FocusColors.ButterInk,
    tertiaryContainer = FocusColors.Butter,
    background = FocusColors.Background,
    onBackground = FocusColors.Ink,
    surface = FocusColors.Card,
    onSurface = FocusColors.Ink,
    surfaceVariant = FocusColors.Background,
    onSurfaceVariant = FocusColors.Muted,
    surfaceContainer = FocusColors.Card,
    surfaceContainerHigh = FocusColors.Card,
    surfaceContainerHighest = FocusColors.Card,
    outline = FocusColors.Border,
    outlineVariant = FocusColors.Border,
    error = FocusColors.BlushIcon,
    errorContainer = FocusColors.Blush,
    onErrorContainer = FocusColors.BlushInk,
)

private val FocusMaterialTypography = Typography(
    headlineMedium = FocusType.TitleHome,
    titleLarge = FocusType.TitleRecap,
    titleMedium = FocusType.SectionTitle,
    bodyLarge = FocusType.ButtonLarge.copy(fontWeight = FocusType.Body.fontWeight),
    bodyMedium = FocusType.Body,
    bodySmall = FocusType.Label,
    labelLarge = FocusType.Button,
    labelMedium = FocusType.Label,
    labelSmall = FocusType.Caption,
)

/**
 * The app has one light theme; the recording screen paints its own dark palette
 * (RecordingColors). We replace Material's ripple with [SoftPressIndication] so no
 * default Material styling leaks into the study aesthetic.
 */
@Composable
fun FocusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FocusColorScheme,
        typography = FocusMaterialTypography,
    ) {
        CompositionLocalProvider(
            LocalIndication provides SoftPressIndication.OnLight,
            LocalTextStyle provides FocusType.Body.copy(color = FocusColors.Ink),
            content = content,
        )
    }
}
