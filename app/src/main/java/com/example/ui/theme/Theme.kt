package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AutoTaskDarkScheme = darkColorScheme(
  primary = EmeraldPrimary,
  onPrimary = ObsidianBg,
  primaryContainer = EmeraldContainer,
  onPrimaryContainer = EmeraldBright,
  secondary = TelegramBlue,
  onSecondary = TextPrimary,
  secondaryContainer = TelegramBlueDark,
  onSecondaryContainer = TextPrimary,
  background = ObsidianBg,
  onBackground = TextPrimary,
  surface = SurfaceDark,
  onSurface = TextPrimary,
  surfaceVariant = SurfaceElevated,
  onSurfaceVariant = TextSecondary,
  outline = SurfaceBorder,
  error = DangerRed,
  onError = TextPrimary,
)

@Composable
fun AutoTaskTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = AutoTaskDarkScheme,
    typography = Typography,
    content = content,
  )
}
