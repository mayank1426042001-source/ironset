package com.ironset.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.ironset.app.domain.model.AppThemeMode

private val IronSetDarkScheme = darkColorScheme(
  primary = NoirBlackPalette.primary,
  onPrimary = NoirBlackPalette.onPrimary,
  primaryContainer = NoirBlackPalette.primarySoft,
  onPrimaryContainer = NoirBlackPalette.primary,
  secondary = NoirBlackPalette.accent,
  onSecondary = NoirBlackPalette.onAccent,
  secondaryContainer = NoirBlackPalette.accentSoft,
  onSecondaryContainer = NoirBlackPalette.accent,
  tertiary = NoirBlackPalette.dataSecondary,
  onTertiary = NoirBlackPalette.onPrimary,
  tertiaryContainer = NoirBlackPalette.dataSecondarySoft,
  onTertiaryContainer = NoirBlackPalette.dataSecondary,
  background = NoirBlackPalette.canvas,
  onBackground = NoirBlackPalette.inkPrimary,
  surface = NoirBlackPalette.surfaceCard,
  onSurface = NoirBlackPalette.inkPrimary,
  surfaceVariant = NoirBlackPalette.surfaceElevated,
  onSurfaceVariant = NoirBlackPalette.inkSecondary,
  outline = NoirBlackPalette.borderStrong,
  outlineVariant = NoirBlackPalette.borderSubtle,
  error = NoirBlackPalette.danger,
  onError = NoirBlackPalette.onPrimary,
  errorContainer = NoirBlackPalette.dangerSoft,
)

private val IronSetLightScheme = lightColorScheme(
  primary = MinimalLightPalette.primary,
  onPrimary = MinimalLightPalette.onPrimary,
  primaryContainer = MinimalLightPalette.primarySoft,
  onPrimaryContainer = MinimalLightPalette.primary,
  secondary = MinimalLightPalette.accent,
  onSecondary = MinimalLightPalette.onAccent,
  secondaryContainer = MinimalLightPalette.accentSoft,
  onSecondaryContainer = MinimalLightPalette.accent,
  tertiary = MinimalLightPalette.dataSecondary,
  onTertiary = MinimalLightPalette.onPrimary,
  tertiaryContainer = MinimalLightPalette.dataSecondarySoft,
  onTertiaryContainer = MinimalLightPalette.dataSecondary,
  background = MinimalLightPalette.canvas,
  onBackground = MinimalLightPalette.inkPrimary,
  surface = MinimalLightPalette.surfaceCard,
  onSurface = MinimalLightPalette.inkPrimary,
  surfaceVariant = MinimalLightPalette.surfaceElevated,
  onSurfaceVariant = MinimalLightPalette.inkSecondary,
  outline = MinimalLightPalette.borderStrong,
  outlineVariant = MinimalLightPalette.borderSubtle,
  error = MinimalLightPalette.danger,
  onError = MinimalLightPalette.onPrimary,
  errorContainer = MinimalLightPalette.dangerSoft,
)

val IronSetShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

object IronSetThemeTokens {
  val colors: IronSetColors
    @Composable get() = LocalIronSetColors.current
}

@Composable
fun IronSetTheme(
  themeMode: AppThemeMode = AppThemeMode.DARK,
  content: @Composable () -> Unit,
) {
  val useDark = when (themeMode) {
    AppThemeMode.DARK -> true
    AppThemeMode.LIGHT -> false
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
  }

  val palette = if (useDark) NoirBlackPalette else MinimalLightPalette
  val colorScheme = if (useDark) IronSetDarkScheme else IronSetLightScheme

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !useDark
      controller.isAppearanceLightNavigationBars = !useDark
    }
  }

  CompositionLocalProvider(LocalIronSetColors provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = IronSetTypography,
      shapes = IronSetShapes,
      content = content,
    )
  }
}
