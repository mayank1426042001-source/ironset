package com.ironset.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ironset.app.ui.theme.IronSetThemeTokens

/**
 * Pure OLED black (or crisp light) canvas backdrop — zero dot matrix, zero clutter.
 */
@Composable
fun SpatialAmbientBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(colors.canvas),
    content = content,
  )
}

/**
 * Refined dark-glass container with subtle top specular rim (used for tiles, sheets, and cards).
 */
fun Modifier.spatialGlassCard(
  shape: Shape = RoundedCornerShape(22.dp),
  lightShadowElevation: Dp = 6.dp,
): Modifier = composed {
  val colors = IronSetThemeTokens.colors
  val rimBrush = remember(colors.isDark, colors.glassRimBright, colors.glassRimSubtle) {
    Brush.verticalGradient(
      colors = listOf(colors.glassRimBright, colors.glassRimSubtle),
    )
  }

  val base = if (!colors.isDark && lightShadowElevation > 0.dp) {
    this.shadow(
      elevation = lightShadowElevation,
      shape = shape,
      ambientColor = colors.cardShadowAmbient,
      spotColor = colors.cardShadowSpot,
    )
  } else {
    this
  }

  base
    .clip(shape)
    .background(color = colors.surfaceCard, shape = shape)
    .border(width = 1.dp, brush = rimBrush, shape = shape)
}

/**
 * Apple Fitness iOS Liquid-Glass floating capsule / circular button surface.
 */
fun Modifier.spatialGlassPill(
  shape: Shape = CircleShape,
  active: Boolean = false,
): Modifier = composed {
  val colors = IronSetThemeTokens.colors
  val fillBrush = remember(colors.isDark, active, colors.glassPillStart, colors.glassPillEnd, colors.glassActivePillStart, colors.glassActivePillEnd) {
    if (active) {
      Brush.verticalGradient(listOf(colors.glassActivePillStart, colors.glassActivePillEnd))
    } else {
      Brush.verticalGradient(listOf(colors.glassPillStart, colors.glassPillEnd))
    }
  }
  val rimBrush = remember(colors.isDark, active, colors.glassRimBright, colors.glassRimSubtle, colors.accent) {
    if (active) {
      Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.9f), colors.accent.copy(alpha = 0.6f)))
    } else {
      Brush.verticalGradient(listOf(colors.glassRimBright, colors.glassRimSubtle))
    }
  }

  val base = if (!colors.isDark && !active) {
    this.shadow(
      elevation = 4.dp,
      shape = shape,
      ambientColor = colors.pillShadowAmbient,
      spotColor = colors.pillShadowSpot,
    )
  } else {
    this
  }

  base
    .clip(shape)
    .background(brush = fillBrush, shape = shape)
    .border(width = 1.dp, brush = rimBrush, shape = shape)
}

/**
 * Floating 3-tab Liquid-Glass navigation capsule modifier.
 */
fun Modifier.liquidGlassNavBar(
  shape: Shape = CircleShape,
): Modifier = composed {
  val colors = IronSetThemeTokens.colors
  val rimBrush = remember(colors.isDark, colors.navBarBorder) {
    Brush.linearGradient(
      colors = listOf(colors.navBarBorder, colors.navBarBorder.copy(alpha = 0.45f)),
      start = Offset(0f, 0f),
      end = Offset(0f, 180f),
    )
  }

  val base = if (!colors.isDark) {
    this.shadow(
      elevation = 14.dp,
      shape = shape,
      ambientColor = colors.navShadowAmbient,
      spotColor = colors.navShadowSpot,
    )
  } else {
    this.shadow(
      elevation = 16.dp,
      shape = shape,
      ambientColor = colors.shadowInk.copy(alpha = 0.6f),
      spotColor = colors.shadowInk.copy(alpha = 0.8f),
    )
  }

  base
    .clip(shape)
    .background(colors.navBarBg, shape)
    .border(width = 1.dp, brush = rimBrush, shape = shape)
}

/**
 * Light-theme elevation for hand-rolled card surfaces (surfaceCard fill +
 * borderSubtle hairline) that don't go through [spatialGlassCard]. Place
 * before clip/background in the modifier chain so the shadow casts from the
 * card's outline. No-op in dark, where surface steps carry the depth.
 */
fun Modifier.cardElevation(
  shape: Shape,
  elevation: Dp = 6.dp,
): Modifier = composed {
  val colors = IronSetThemeTokens.colors
  if (!colors.isDark && elevation > 0.dp) {
    this.shadow(
      elevation = elevation,
      shape = shape,
      ambientColor = colors.cardShadowAmbient,
      spotColor = colors.cardShadowSpot,
    )
  } else {
    this
  }
}

/**
 * Light-theme elevation for bottom sheets — the top layer, so the deepest
 * shadow in the system. Default shape matches the ModalBottomSheet default
 * (extraLarge top corners, square bottom). Pass as the sheet's modifier, or
 * before clip/background on a hand-rolled sheet panel. No-op in dark.
 */
fun Modifier.sheetElevation(
  shape: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
): Modifier = composed {
  val colors = IronSetThemeTokens.colors
  if (!colors.isDark) {
    this.shadow(
      elevation = 24.dp,
      shape = shape,
      ambientColor = colors.sheetShadowAmbient,
      spotColor = colors.sheetShadowSpot,
    )
  } else {
    this
  }
}
