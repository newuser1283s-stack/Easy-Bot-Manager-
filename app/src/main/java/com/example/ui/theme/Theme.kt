package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun EasyBotManagerTheme(
  themeMode: String = "dark",
  accentPreset: String = "cyan",
  content: @Composable () -> Unit,
) {
  val isDark = when (themeMode) {
    "light" -> false
    "system" -> isSystemInDarkTheme()
    else -> true
  }
  val palette = accentPaletteFor(accentPreset)
  val colorScheme = if (isDark) {
    darkColorScheme(
      primary = palette.primaryDark,
      onPrimary = Color(0xFF04131C),
      primaryContainer = palette.containerDark,
      onPrimaryContainer = palette.primaryDark,
      secondary = palette.secondaryDark,
      onSecondary = Color(0xFF0C1222),
      secondaryContainer = ObsidianSurfaceHigh,
      onSecondaryContainer = ObsidianText,
      tertiary = StatusRunning,
      onTertiary = Color(0xFF032319),
      background = ObsidianBg,
      onBackground = ObsidianText,
      surface = ObsidianSurface,
      onSurface = ObsidianText,
      surfaceVariant = ObsidianSurfaceVariant,
      onSurfaceVariant = ObsidianMuted,
      surfaceContainerLowest = Color(0xFF060A13),
      surfaceContainerLow = ObsidianSurface,
      surfaceContainer = ObsidianSurfaceVariant,
      surfaceContainerHigh = ObsidianSurfaceHigh,
      surfaceContainerHighest = Color(0xFF263556),
      outline = ObsidianOutline,
      outlineVariant = Color(0xFF1F2B42),
      error = StatusError,
      onError = Color.White,
      errorContainer = StatusErrorBgDark,
      onErrorContainer = Color(0xFFFCA5A5),
    )
  } else {
    lightColorScheme(
      primary = palette.primaryLight,
      onPrimary = Color.White,
      primaryContainer = palette.containerLight,
      onPrimaryContainer = palette.primaryLight,
      secondary = palette.secondaryLight,
      onSecondary = Color.White,
      secondaryContainer = PorcelainSurfaceVariant,
      onSecondaryContainer = PorcelainText,
      tertiary = Color(0xFF059669),
      onTertiary = Color.White,
      background = PorcelainBg,
      onBackground = PorcelainText,
      surface = PorcelainSurface,
      onSurface = PorcelainText,
      surfaceVariant = PorcelainSurfaceVariant,
      onSurfaceVariant = PorcelainMuted,
      surfaceContainerLowest = Color.White,
      surfaceContainerLow = Color(0xFFF8FAFC),
      surfaceContainer = PorcelainSurfaceVariant,
      surfaceContainerHigh = PorcelainSurfaceHigh,
      surfaceContainerHighest = Color(0xFFD0DCEB),
      outline = PorcelainOutline,
      outlineVariant = Color(0xFFE2E8F0),
      error = Color(0xFFDC2626),
      onError = Color.White,
      errorContainer = StatusErrorBgLight,
      onErrorContainer = Color(0xFF991B1B),
    )
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = AppShapes,
    content = content,
  )
}
