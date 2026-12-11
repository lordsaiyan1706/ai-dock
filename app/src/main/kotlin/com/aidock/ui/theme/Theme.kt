package com.aidock.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aidock.data.ThemeMode
import com.aidock.design.DockPalette

private fun c(argb: Int) = Color(argb)

private val DarkScheme = DockPalette.Dark.let { p ->
    darkColorScheme(
        primary = c(p.text), onPrimary = c(p.background),
        secondary = c(p.secondaryText), onSecondary = c(p.background),
        secondaryContainer = Color(0xFF2E2E32), onSecondaryContainer = c(p.text),
        background = c(p.background), onBackground = c(p.text),
        surface = c(p.background), onSurface = c(p.text),
        surfaceVariant = c(p.surface), onSurfaceVariant = c(p.secondaryText),
        surfaceContainerLowest = c(p.background),
        surfaceContainerLow = Color(0xFF141416),
        surfaceContainer = c(p.surface),
        surfaceContainerHigh = Color(0xFF232326),
        surfaceContainerHighest = Color(0xFF2B2B2F),
        outline = Color(0xFF3A3A3E), outlineVariant = c(p.divider),
        error = Color(0xFFFF6B5E),
    )
}

private val LightScheme = DockPalette.Light.let { p ->
    lightColorScheme(
        primary = c(p.text), onPrimary = Color.White,
        secondary = c(p.secondaryText), onSecondary = Color.White,
        secondaryContainer = Color(0xFFE2E1DC), onSecondaryContainer = c(p.text),
        background = Color(0xFFF6F5F2), onBackground = c(p.text),
        surface = Color(0xFFF6F5F2), onSurface = c(p.text),
        surfaceVariant = c(p.background), onSurfaceVariant = c(p.secondaryText),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFBFAF8),
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color(0xFFEFEEEA),
        surfaceContainerHighest = Color(0xFFE7E6E1),
        outline = Color(0xFFC9C8C2), outlineVariant = c(p.divider),
        error = Color(0xFFC4352A),
    )
}

private val Base = Typography()
private val Sans = FontFamily.Default

private val DockTypography = Base.copy(
    displaySmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp),
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.4.sp),
)

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun AiDockTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = DockTypography,
        content = content,
    )
}
