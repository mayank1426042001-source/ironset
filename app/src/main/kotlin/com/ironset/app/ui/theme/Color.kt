package com.ironset.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class IronSetColors(
  val canvas: Color,
  val surfaceCard: Color,
  val surfaceElevated: Color,
  val surfaceRecessed: Color,
  val surfaceDoneRow: Color,
  val borderSubtle: Color,
  val borderStrong: Color,
  val divider: Color,
  val primary: Color,
  val primarySoft: Color,
  val onPrimary: Color,
  // Brand accent: Luminous Fitness Crimson-Pink (#FA114F in dark, high-contrast #DF0E46 in light)
  val accent: Color,
  val accentSoft: Color,
  val onAccent: Color,
  // Ring gradient stops: bright pink tip highlight + warm orange sweep end
  val accentBright: Color,
  val accentWarm: Color,
  // True semantic success (PRs, positive progress) — green, distinct from brand accent
  val success: Color,
  val successSoft: Color,
  val onSuccess: Color,
  // Caution states (deload week, back-off cues)
  val warning: Color,
  val warningSoft: Color,
  // Cool secondary for previous-performance / comparison data (PREV column, deltas vs last time)
  val dataSecondary: Color,
  val dataSecondarySoft: Color,
  // Ring track (deep dark burgundy #350814 in dark, soft rose #FAD2DC in light)
  val ringTrack: Color,
  val inkPrimary: Color,
  val inkSecondary: Color,
  val inkMuted: Color,
  val danger: Color,
  val dangerSoft: Color,
  // Exercise line-art ground (light in both themes; dimmed in dark so thumbnails stop glowing)
  val thumbnailSurface: Color,
  // Photo-overlay scrim + content on top of it (black/white in both themes; alpha applied at call site)
  val scrim: Color,
  val onScrim: Color,
  // Shadow tint base for dark glass chrome (alpha applied at call site)
  val shadowInk: Color,
  // Light-theme elevation shadows: ambient (soft halo) + spot (directional)
  // color pairs per layer, tinted cool slate-blue so they read as depth on the
  // off-white canvas instead of dirty gray. Strength grows with layer height:
  // pill < card < nav < sheet. Transparent in dark, where the glass rim and
  // surface steps already carry depth — dark rendering is unchanged.
  val pillShadowAmbient: Color,
  val pillShadowSpot: Color,
  val cardShadowAmbient: Color,
  val cardShadowSpot: Color,
  val navShadowAmbient: Color,
  val navShadowSpot: Color,
  val sheetShadowAmbient: Color,
  val sheetShadowSpot: Color,
  // Liquid Glass & Floating Capsule Tokens
  val glassCardStart: Color,
  val glassCardEnd: Color,
  val glassRimBright: Color,
  val glassRimAccent: Color,
  val glassRimSubtle: Color,
  val glassPillStart: Color,
  val glassPillEnd: Color,
  val glassActivePillStart: Color,
  val glassActivePillEnd: Color,
  val glassLiftDoneBg: Color,
  val glassLiftActiveBg: Color,
  val navBarBg: Color,
  val navBarBorder: Color,
  val navActivePill: Color,
  val sheetSurface: Color,
  val ambientGlowRed: Color,
  val ambientGlowNeutral: Color,
  val dotMatrixGrid: Color,
  // Categorical palette for muscle groups / multi-series data.
  // Slot order is colorblind-aware (no red/green adjacency); slot 0 anchors to the brand accent.
  // Chest=0, Back=1, Shoulders=2, Arms=3, Core=4, Legs=5 (see muscleGroupPaletteIndex).
  val musclePalette: List<Color>,
  val isDark: Boolean,
)

// Dark Theme: Pure #000000 OLED Black × Apple Fitness Luminous Crimson-Pink Ring × Liquid Glass
val NoirBlackPalette = IronSetColors(
  canvas = Color(0xFF000000),
  surfaceCard = Color(0xFF111114),
  surfaceElevated = Color(0xFF1C1C1E),
  surfaceRecessed = Color(0xFF0C0C0E),
  surfaceDoneRow = Color(0xFF0A0A0C),
  borderSubtle = Color(0xFF222227),
  borderStrong = Color(0xFF3A3A42),
  divider = Color(0xFF1F1F23),
  primary = Color(0xFFFFFFFF),
  primarySoft = Color(0xFF1C1C20),
  onPrimary = Color(0xFF000000),
  // Signature Luminous Fitness Crimson-Pink (#FA114F)
  accent = Color(0xFFFA114F),
  accentSoft = Color(0x28FA114F),
  onAccent = Color(0xFFFFFFFF),
  accentBright = Color(0xFFFF4D7D),
  accentWarm = Color(0xFFFF5E3A),
  success = Color(0xFF30D158),
  successSoft = Color(0x2930D158),
  onSuccess = Color(0xFFFFFFFF),
  warning = Color(0xFFFFB340),
  warningSoft = Color(0x29FFB340),
  dataSecondary = Color(0xFF64D2FF),
  dataSecondarySoft = Color(0x2964D2FF),
  ringTrack = Color(0xFF350814),
  inkPrimary = Color(0xFFFFFFFF),
  inkSecondary = Color(0xFF9E9EA8),
  inkMuted = Color(0xFF82828E),
  danger = Color(0xFFFF453A),
  dangerSoft = Color(0xFF2C1215),
  thumbnailSurface = Color(0xFFE8E8EC),
  scrim = Color(0xFF000000),
  onScrim = Color(0xFFFFFFFF),
  shadowInk = Color(0xFF000000),
  // Elevation shadows are a light-theme system; dark stays shadow-free here
  // (the nav capsule keeps its own shadowInk shadow over scrolling content).
  pillShadowAmbient = Color.Transparent,
  pillShadowSpot = Color.Transparent,
  cardShadowAmbient = Color.Transparent,
  cardShadowSpot = Color.Transparent,
  navShadowAmbient = Color.Transparent,
  navShadowSpot = Color.Transparent,
  sheetShadowAmbient = Color.Transparent,
  sheetShadowSpot = Color.Transparent,
  // Liquid-glass floating chrome & cards
  glassCardStart = Color(0x14FFFFFF),
  glassCardEnd = Color(0x05FFFFFF),
  glassRimBright = Color(0x2EFFFFFF),
  glassRimAccent = Color(0x1EFFFFFF),
  glassRimSubtle = Color(0x10FFFFFF),
  glassPillStart = Color(0xE01C1C1E),
  glassPillEnd = Color(0xCC161618),
  glassActivePillStart = Color(0xFFFA114F),
  glassActivePillEnd = Color(0xFFE00E46),
  glassLiftDoneBg = Color(0xFF0D0D10),
  glassLiftActiveBg = Color(0xFF16161A),
  navBarBg = Color(0xEB18181B),
  navBarBorder = Color(0x26FFFFFF),
  navActivePill = Color(0xEB2E2E33),
  sheetSurface = Color(0xFF141416),
  ambientGlowRed = Color(0x22FA114F),
  ambientGlowNeutral = Color.Transparent,
  dotMatrixGrid = Color.Transparent,
  musclePalette = listOf(
    Color(0xFFFA114F), // Crimson (brand anchor)
    Color(0xFF4D8DFF), // Blue
    Color(0xFFFF8A3D), // Orange
    Color(0xFF2EC4D6), // Teal
    Color(0xFFA06BFF), // Purple
    Color(0xFFFFC531), // Yellow
    Color(0xFF8BD450), // Lime
    Color(0xFFE14FE0), // Magenta
  ),
  isDark = true,
)

// High-Contrast Light Theme: Crisp Off-White, Deep Ink & Fitness Crimson-Pink
val MinimalLightPalette = IronSetColors(
  canvas = Color(0xFFF3F4F7),
  surfaceCard = Color(0xFFFFFFFF),
  surfaceElevated = Color(0xFFE8EAF0),
  surfaceRecessed = Color(0xFFEDEFF4),
  surfaceDoneRow = Color(0xFFF7F8FA),
  borderSubtle = Color(0xFFD9DCE5),
  borderStrong = Color(0xFFA6ACBC),
  divider = Color(0xFFE3E5EC),
  primary = Color(0xFF0A0A0D),
  primarySoft = Color(0xFFE5E7EF),
  onPrimary = Color(0xFFFFFFFF),
  // High-contrast Fitness Crimson-Pink on crisp white
  accent = Color(0xFFDF0E46),
  accentSoft = Color(0x1EFA114F),
  onAccent = Color(0xFFFFFFFF),
  accentBright = Color(0xFFDF0E46),
  accentWarm = Color(0xFFFF5E3A),
  success = Color(0xFF1F7A34),
  successSoft = Color(0x1F1F7A34),
  onSuccess = Color(0xFFFFFFFF),
  warning = Color(0xFFB25E09),
  warningSoft = Color(0x1FB25E09),
  dataSecondary = Color(0xFF0066CC),
  dataSecondarySoft = Color(0x1F0066CC),
  ringTrack = Color(0xFFF6CFD9),
  inkPrimary = Color(0xFF0A0A0D),
  inkSecondary = Color(0xFF4B4E5C),
  inkMuted = Color(0xFF64687A),
  danger = Color(0xFFD1242F),
  dangerSoft = Color(0xFFFEE2E2),
  thumbnailSurface = Color(0xFFFCFCFD),
  scrim = Color(0xFF000000),
  onScrim = Color(0xFFFFFFFF),
  shadowInk = Color(0xFF0A0A0D),
  // Cool slate-blue tint (#33415C) at layer-scaled alphas: ambient ~9-15%,
  // spot ~14-25% from pill up to sheet.
  pillShadowAmbient = Color(0x1733415C),
  pillShadowSpot = Color(0x2433415C),
  cardShadowAmbient = Color(0x1A33415C),
  cardShadowSpot = Color(0x2933415C),
  navShadowAmbient = Color(0x2133415C),
  navShadowSpot = Color(0x3833415C),
  sheetShadowAmbient = Color(0x2633415C),
  sheetShadowSpot = Color(0x4033415C),
  glassCardStart = Color(0xFAFFFFFF),
  glassCardEnd = Color(0xEEFFFFFF),
  glassRimBright = Color(0xFFFFFFFF),
  glassRimAccent = Color(0x1F0A0A0D),
  glassRimSubtle = Color(0x180A0A0D),
  glassPillStart = Color(0xF2FFFFFF),
  glassPillEnd = Color(0xE8F5F6FA),
  glassActivePillStart = Color(0xFFDF0E46),
  glassActivePillEnd = Color(0xFFC80B3D),
  glassLiftDoneBg = Color(0xFFF6F7FA),
  glassLiftActiveBg = Color(0xFFFFFFFF),
  navBarBg = Color(0xF2FFFFFF),
  navBarBorder = Color(0x220A0A0D),
  navActivePill = Color(0xFFEEEFF4),
  sheetSurface = Color(0xFFF8F9FB),
  ambientGlowRed = Color(0x14DF0E46),
  ambientGlowNeutral = Color.Transparent,
  dotMatrixGrid = Color.Transparent,
  musclePalette = listOf(
    Color(0xFFDF0E46), // Crimson (brand anchor)
    Color(0xFF2456D6), // Blue
    Color(0xFFC24E08), // Orange
    Color(0xFF0E7C86), // Teal
    Color(0xFF6D3BD1), // Purple
    Color(0xFF9A6B00), // Amber (yellow darkened for white ground)
    Color(0xFF4C7A00), // Olive-lime
    Color(0xFFB02AB5), // Magenta
  ),
  isDark = false,
)

val LocalIronSetColors = staticCompositionLocalOf { NoirBlackPalette }
