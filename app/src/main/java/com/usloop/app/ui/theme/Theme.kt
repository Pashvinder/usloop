package com.usloop.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val UsloopLightColorScheme = lightColorScheme(
    primary = UsloopColors.Peach,
    onPrimary = UsloopColors.Ink,
    secondary = UsloopColors.Mint,
    onSecondary = UsloopColors.Ink,
    tertiary = UsloopColors.Sky,
    onTertiary = UsloopColors.Ink,
    background = UsloopColors.Paper,
    onBackground = UsloopColors.Ink,
    surface = UsloopColors.Paper,
    onSurface = UsloopColors.Ink,
    surfaceVariant = UsloopColors.PaperBorderTint,
    onSurfaceVariant = UsloopColors.InkSoft,
    outline = UsloopColors.Ink,
    error = UsloopColors.Rose,
    onError = UsloopColors.Ink
)

@Composable
fun UsloopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UsloopLightColorScheme,
        typography = UsloopTypography,
        content = content
    )
}
