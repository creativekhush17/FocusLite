package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.example.data.local.ThemeMode

private val LightColors = lightColorScheme(
    primary = Obsidian,
    onPrimary = PureWhite,
    primaryContainer = SurfacePill,
    onPrimaryContainer = Obsidian,
    secondary = FocusEmerald,
    onSecondary = PureWhite,
    secondaryContainer = ColorTokens.EmeraldSoftLight,
    onSecondaryContainer = FocusEmerald,
    tertiary = WakeCrimson,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = Obsidian,
    surface = PureWhite,
    onSurface = Obsidian,
    surfaceVariant = MistGray,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Alabaster,
    surfaceContainer = MistGray,
    surfaceContainerHigh = SurfacePill,
    outline = HairlineLight,
    outlineVariant = HairlineLight
)

private val DarkColors = darkColorScheme(
    primary = PureWhite,
    onPrimary = Obsidian,
    primaryContainer = DarkSurfaceElevated,
    onPrimaryContainer = DarkTextPrimary,
    secondary = FocusEmeraldBright,
    onSecondary = Obsidian,
    secondaryContainer = ColorTokens.EmeraldSoftDark,
    onSecondaryContainer = FocusEmeraldBright,
    tertiary = WakeCrimson,
    onTertiary = PureWhite,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkCanvas,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkTextMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkHairline,
    outline = DarkHairline,
    outlineVariant = DarkHairline
)

private object ColorTokens {
    val EmeraldSoftLight = androidx.compose.ui.graphics.Color(0xFFDCFCE7)
    val EmeraldSoftDark = androidx.compose.ui.graphics.Color(0xFF143521)
}

@Composable
fun FocusLiteTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colors,
        typography = FocusLiteTypography,
        content = content
    )
}
