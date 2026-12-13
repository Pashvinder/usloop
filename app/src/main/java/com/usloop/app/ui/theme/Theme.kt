package com.usloop.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val UsloopLightColorScheme = lightColorScheme(
    primary = UsloopColors.Peach,
    onPrimary = LightUsloopPalette.onPastel,
    secondary = UsloopColors.Mint,
    onSecondary = LightUsloopPalette.onPastel,
    tertiary = UsloopColors.Sky,
    onTertiary = LightUsloopPalette.onPastel,
    background = LightUsloopPalette.paper,
    onBackground = LightUsloopPalette.ink,
    surface = LightUsloopPalette.paper,
    onSurface = LightUsloopPalette.ink,
    surfaceVariant = LightUsloopPalette.paperBorderTint,
    onSurfaceVariant = LightUsloopPalette.inkSoft,
    outline = LightUsloopPalette.ink,
    error = UsloopColors.Rose,
    onError = LightUsloopPalette.onPastel
)

private val UsloopDarkColorScheme = darkColorScheme(
    primary = UsloopColors.Peach,
    onPrimary = DarkUsloopPalette.onPastel,
    secondary = UsloopColors.Mint,
    onSecondary = DarkUsloopPalette.onPastel,
    tertiary = UsloopColors.Sky,
    onTertiary = DarkUsloopPalette.onPastel,
    background = DarkUsloopPalette.paper,
    onBackground = DarkUsloopPalette.ink,
    surface = DarkUsloopPalette.paper,
    onSurface = DarkUsloopPalette.ink,
    surfaceVariant = DarkUsloopPalette.paperBorderTint,
    onSurfaceVariant = DarkUsloopPalette.inkSoft,
    outline = DarkUsloopPalette.ink,
    error = UsloopColors.Rose,
    onError = DarkUsloopPalette.onPastel
)

@Composable
fun UsloopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkUsloopPalette else LightUsloopPalette
    val colorScheme = if (darkTheme) UsloopDarkColorScheme else UsloopLightColorScheme

    CompositionLocalProvider(LocalUsloopPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = usloopTypography(palette.ink),
            content = content
        )
    }
}
