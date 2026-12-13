package com.usloop.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class UsloopPalette(
    val paper: Color,
    val ink: Color,
    val inkSoft: Color,
    val paperBorderTint: Color,
    val onPastel: Color = Color(0xFF2F2B28),
    val isDark: Boolean = false
)

val LightUsloopPalette = UsloopPalette(
    paper = Color(0xFFFFFDF8),
    ink = Color(0xFF2F2B28),
    inkSoft = Color(0xFF6B625B),
    paperBorderTint = Color(0xFFF3EFE6),
    isDark = false
)

val DarkUsloopPalette = UsloopPalette(
    paper = Color(0xFF1F1D1B),
    ink = Color(0xFFF5F0E8),
    inkSoft = Color(0xFFBEB7AD),
    paperBorderTint = Color(0xFF2B2825),
    isDark = true
)

val LocalUsloopPalette = staticCompositionLocalOf { LightUsloopPalette }

object UsloopColors {
    val Paper: Color
        @Composable @ReadOnlyComposable get() = LocalUsloopPalette.current.paper
    val Ink: Color
        @Composable @ReadOnlyComposable get() = LocalUsloopPalette.current.ink
    val InkSoft: Color
        @Composable @ReadOnlyComposable get() = LocalUsloopPalette.current.inkSoft
    val PaperBorderTint: Color
        @Composable @ReadOnlyComposable get() = LocalUsloopPalette.current.paperBorderTint
    val OnPastel: Color
        @Composable @ReadOnlyComposable get() = LocalUsloopPalette.current.onPastel
    val IsDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalUsloopPalette.current.isDark

    val Peach = Color(0xFFFFC9B5)
    val Mint = Color(0xFFBFE6D0)
    val Sky = Color(0xFFBFDDF5)
    val Butter = Color(0xFFFFE8A3)
    val Rose = Color(0xFFF4A6A6)
}
