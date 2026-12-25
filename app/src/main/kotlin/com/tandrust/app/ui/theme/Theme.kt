package com.tandrust.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.tandrust.app.core.AppThemeId

@Composable
fun TandrustTheme(
  themeId: AppThemeId = AppThemeId.OBSIDIAN,
  content: @Composable () -> Unit,
) {
  val palette = paletteFor(themeId)
  val scheme = if (palette.isLight) {
    lightColorScheme(
      primary = palette.accent,
      onPrimary = Color.White,
      primaryContainer = palette.accent.copy(alpha = 0.16f),
      onPrimaryContainer = palette.accentDeep,
      secondary = palette.secondary,
      onSecondary = Color.White,
      tertiary = palette.warm,
      error = palette.danger,
      background = palette.background,
      onBackground = palette.textPrimary,
      surface = palette.dialogBg,
      onSurface = palette.textPrimary,
      surfaceVariant = Color(0xFFE2E8F0),
      onSurfaceVariant = palette.textSecondary,
    )
  } else {
    darkColorScheme(
      primary = palette.accent,
      onPrimary = Color(0xFF042419),
      primaryContainer = palette.accentDeep.copy(alpha = 0.25f),
      onPrimaryContainer = Color.White,
      secondary = palette.secondary,
      onSecondary = Color(0xFF062538),
      tertiary = palette.warm,
      error = palette.danger,
      background = palette.background,
      onBackground = palette.textPrimary,
      surface = palette.dialogBg,
      onSurface = palette.textPrimary,
      surfaceVariant = Color(0xFF162033),
      onSurfaceVariant = palette.textSecondary,
    )
  }

  CompositionLocalProvider(LocalTandrustPalette provides palette) {
    MaterialTheme(
      colorScheme = scheme,
      typography = Typography,
      content = content,
    )
  }
}
