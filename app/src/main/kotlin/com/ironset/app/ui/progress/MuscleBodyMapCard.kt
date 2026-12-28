package com.ironset.app.ui.progress

import android.graphics.BlurMaskFilter
import android.graphics.Region
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironset.app.ui.components.cardElevation
import com.ironset.app.ui.theme.IronMotion
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import com.ironset.app.ui.theme.pressScale
import com.ironset.app.ui.theme.tick
import kotlin.math.roundToInt

/**
 * Anatomical muscle heatmap. One large front/back figure (segmented toggle);
 * crimson intensity encodes weekly completed working sets:
 * 0 = Resting (neutral) | 1–5 = Light | 6–9 = Building | 10–20 = Optimal (full
 * accent + glow) | 21+ = High volume (warm). Tap a muscle on the figure or in
 * the volume rows to inspect it against the 10–20 optimal zone.
 *
 * Figure regions are authored once in a 200×380 space (left side only) and
 * mirrored, then scaled to the canvas at draw time.
 */
@Composable
fun MuscleBodyMapCard(
  stats: List<MuscleVolumeStat>,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val byGroup = remember(stats) {
    stats.associateBy { normalizeMuscleKey(it.muscleGroup) }
  }
  val allGroups = remember { listOf("Chest", "Back", "Shoulders", "Arms", "Core", "Legs") }
  var selectedGroup by remember(stats) {
    mutableStateOf(stats.firstOrNull()?.muscleGroup?.let(::normalizeMuscleKey) ?: "Chest")
  }
  var isFront by remember { mutableStateOf(true) }

  val selectedStat = byGroup[selectedGroup] ?: MuscleVolumeStat(selectedGroup, 0, 0)
  val recoveryStatus = remember(selectedStat.completedSets) {
    when {
      selectedStat.completedSets == 0 -> "Fresh · Ready to train"
      selectedStat.completedSets < 6 -> "Primed · Light volume"
      selectedStat.completedSets < 10 -> "Building · Near target"
      selectedStat.completedSets <= 20 -> "Optimal · Hypertrophy zone"
      else -> "High fatigue · Consider recovery"
    }
  }

  fun heatColor(sets: Int): Color = when {
    sets <= 0 -> colors.surfaceElevated
    sets < 6 -> colors.accent.copy(alpha = 0.38f)
    sets < 10 -> colors.accent.copy(alpha = 0.68f)
    sets <= 20 -> colors.accent
    else -> colors.accentWarm
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .cardElevation(shape = RoundedCornerShape(20.dp))
      .clip(RoundedCornerShape(20.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(20.dp))
      .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Header
    Column {
      Text(
        text = "THIS WEEK",
        style = IronSetTextStyles.Eyebrow,
        color = colors.accent,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Muscle Heatmap",
        style = MaterialTheme.typography.headlineSmall.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.5).sp,
        ),
        color = colors.inkPrimary,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "Weekly sets per muscle group",
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkSecondary,
      )
    }

    // Front / Back segmented toggle
    FrontBackToggle(
      isFront = isFront,
      onSelect = { front ->
        if (front != isFront) {
          haptic.tick()
          isFront = front
        }
      },
      modifier = Modifier.align(Alignment.CenterHorizontally),
    )

    // Anatomical figure
    BodyFigure(
      isFront = isFront,
      selectedGroup = selectedGroup,
      setsForGroup = { group -> byGroup[group]?.completedSets ?: 0 },
      heatColor = ::heatColor,
      onSelectGroup = { group ->
        if (group != selectedGroup) {
          haptic.tick()
          selectedGroup = group
        }
      },
      modifier = Modifier
        .fillMaxWidth()
        .height(348.dp),
    )

    // Intensity legend — gradient matches the figure's heat scale
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .clip(CircleShape)
          .background(
            Brush.horizontalGradient(
              colors = listOf(
                colors.surfaceElevated,
                colors.accent.copy(alpha = 0.38f),
                colors.accent.copy(alpha = 0.68f),
                colors.accent,
                colors.accentWarm,
              ),
            ),
          ),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        LegendTick("0 Resting", colors.inkMuted)
        LegendTick("6", colors.inkMuted)
        LegendTick("10–20 Optimal", colors.accent)
        LegendTick("21+ High", colors.inkMuted)
      }
    }

    // Selected muscle detail with optimal-zone bar (0–25 scale, band = 10–20)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(colors.surfaceElevated)
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = selectedGroup,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
          )
          Text(
            text = recoveryStatus,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.accent,
          )
        }
        Text(
          text = "${selectedStat.completedSets} / ${selectedStat.plannedSets} sets",
          style = IronSetTextStyles.TabularTimer.copy(fontSize = 15.sp),
          color = colors.inkPrimary,
        )
      }

      val zoneFraction by animateFloatAsState(
        targetValue = (selectedStat.completedSets / 25f).coerceIn(0f, 1f),
        animationSpec = IronMotion.smoothSpring(),
        label = "zoneFill",
      )
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(8.dp)
          .clip(CircleShape)
          .background(colors.surfaceRecessed),
      ) {
        // Optimal zone band: 10–20 of the 0–25 scale
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
          Spacer(modifier = Modifier.weight(0.4f))
          Box(
            modifier = Modifier
              .weight(0.4f)
              .fillMaxHeight()
              .background(colors.success.copy(alpha = 0.22f)),
          )
          Spacer(modifier = Modifier.weight(0.2f))
        }
        Box(
          modifier = Modifier
            .fillMaxWidth(zoneFraction)
            .fillMaxHeight()
            .clip(CircleShape)
            .background(
              Brush.horizontalGradient(listOf(colors.accent, colors.accentBright)),
            ),
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        LegendTick("0", colors.inkMuted)
        LegendTick("optimal zone 10–20", colors.inkMuted)
        LegendTick("25+", colors.inkMuted)
      }
    }

    // Muscle volume rows — tap to inspect, synced with the figure
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      allGroups.forEach { group ->
        val stat = byGroup[group] ?: MuscleVolumeStat(group, 0, 0)
        MuscleVolumeRow(
          group = group,
          completedSets = stat.completedSets,
          plannedSets = stat.plannedSets,
          isSelected = selectedGroup == group,
          fillColor = heatColor(stat.completedSets),
          onClick = {
            if (group != selectedGroup) {
              haptic.tick()
              selectedGroup = group
            }
          },
        )
      }
    }
  }
}

@Composable
private fun LegendTick(label: String, color: Color) {
  Text(
    text = label,
    style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp),
    color = color,
  )
}

@Composable
private fun FrontBackToggle(
  isFront: Boolean,
  onSelect: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val density = LocalDensity.current
  val segmentWidth = 86.dp
  val indicatorOffset by animateFloatAsState(
    targetValue = if (isFront) 0f else with(density) { segmentWidth.toPx() },
    animationSpec = IronMotion.snappySpring(),
    label = "frontBackIndicator",
  )
  Box(
    modifier = modifier
      .width(segmentWidth * 2 + 8.dp)
      .clip(CircleShape)
      .background(colors.surfaceElevated)
      .border(1.dp, colors.borderSubtle, CircleShape)
      .padding(4.dp),
  ) {
    Box(
      modifier = Modifier
        .offset { IntOffset(indicatorOffset.roundToInt(), 0) }
        .width(segmentWidth)
        .height(34.dp)
        .clip(CircleShape)
        .background(colors.primary),
    )
    Row {
      listOf(true to "Front", false to "Back").forEach { (front, label) ->
        val selected = isFront == front
        Box(
          modifier = Modifier
            .width(segmentWidth)
            .height(34.dp)
            .clip(CircleShape)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) { onSelect(front) },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) colors.onPrimary else colors.inkSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

@Composable
private fun MuscleVolumeRow(
  group: String,
  completedSets: Int,
  plannedSets: Int,
  isSelected: Boolean,
  fillColor: Color,
  onClick: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val interactionSource = remember { MutableInteractionSource() }
  val fillFraction by animateFloatAsState(
    targetValue = (completedSets / 20f).coerceIn(0f, 1f),
    animationSpec = IronMotion.smoothSpring(),
    label = "rowFill-$group",
  )
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .pressScale(interactionSource, pressedScale = 0.99f)
      .clip(RoundedCornerShape(12.dp))
      .background(if (isSelected) colors.surfaceElevated else Color.Transparent)
      .border(
        width = 1.dp,
        color = if (isSelected) colors.borderSubtle else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
      )
      .clickable(interactionSource = interactionSource, indication = null) { onClick() }
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = group,
      style = MaterialTheme.typography.labelLarge.copy(
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
      ),
      color = colors.inkPrimary,
      modifier = Modifier.width(82.dp),
    )
    Box(
      modifier = Modifier
        .weight(1f)
        .height(6.dp)
        .clip(CircleShape)
        .background(colors.surfaceRecessed),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(fillFraction)
          .fillMaxHeight()
          .clip(CircleShape)
          .background(fillColor),
      )
    }
    Text(
      text = "$completedSets/$plannedSets",
      style = IronSetTextStyles.TabularSmall,
      color = colors.inkSecondary,
      textAlign = TextAlign.End,
      modifier = Modifier.width(48.dp),
    )
  }
}

// ---------------------------------------------------------------------------
// Anatomical figure
// ---------------------------------------------------------------------------

private data class MuscleRegion(val group: String, val pathData: String, val mirror: Boolean)

private val FRONT_REGIONS = listOf(
  MuscleRegion("Shoulders", "M74,52 C60,52 50,60 48,72 C47,82 52,90 60,91 C68,92 74,86 75,76 L76,60 C76,55 76,52 74,52 Z", mirror = true),
  MuscleRegion("Chest", "M98,56 C86,54 74,58 72,68 C70,80 76,92 86,96 C92,98 98,96 98,90 Z", mirror = true),
  MuscleRegion("Arms", "M52,94 C46,96 43,104 44,116 L47,140 C48,147 54,149 57,144 C60,138 60,124 59,110 C58,100 56,93 52,94 Z", mirror = true),
  MuscleRegion("Arms", "M47,144 C43,146 41,154 42,166 L45,186 C46,192 52,193 54,187 C56,178 57,162 56,150 C55,144 51,142 47,144 Z", mirror = true),
  MuscleRegion("Core", "M82,100 L118,100 C120,118 119,140 115,156 L85,156 C81,140 80,118 82,100 Z", mirror = false),
  MuscleRegion("Legs", "M97,190 C86,188 76,194 74,208 C72,228 76,254 82,272 C85,280 94,281 96,272 C98,250 98,216 97,190 Z", mirror = true),
  MuscleRegion("Legs", "M84,284 C78,286 75,294 76,306 C77,324 80,342 83,354 C85,360 92,360 93,353 C95,334 94,306 91,290 C90,284 87,282 84,284 Z", mirror = true),
)

private val BACK_REGIONS = listOf(
  MuscleRegion("Back", "M100,48 C88,50 78,56 74,64 L100,92 L126,64 C122,56 112,50 100,48 Z", mirror = false),
  MuscleRegion("Shoulders", "M74,56 C60,56 50,64 48,76 C47,86 52,94 60,95 C68,96 74,90 75,80 L76,64 C76,59 76,56 74,56 Z", mirror = true),
  MuscleRegion("Back", "M96,94 C84,88 74,92 72,104 C70,122 78,142 88,152 C93,156 97,154 97,146 Z", mirror = true),
  MuscleRegion("Arms", "M52,98 C46,100 43,108 44,120 L47,144 C48,151 54,153 57,148 C60,142 60,128 59,114 C58,104 56,97 52,98 Z", mirror = true),
  MuscleRegion("Arms", "M47,148 C43,150 41,158 42,170 L45,190 C46,196 52,197 54,191 C56,182 57,166 56,154 C55,148 51,146 47,148 Z", mirror = true),
  MuscleRegion("Core", "M88,152 L112,152 C114,160 113,168 110,174 L90,174 C87,168 86,160 88,152 Z", mirror = false),
  MuscleRegion("Legs", "M98,178 C88,176 78,182 77,194 C76,206 82,216 90,217 C96,218 99,212 98,202 Z", mirror = true),
  MuscleRegion("Legs", "M96,220 C86,218 77,226 76,240 C75,256 79,270 84,278 C88,284 95,282 96,274 C98,256 98,236 96,220 Z", mirror = true),
  MuscleRegion("Legs", "M85,288 C77,290 73,300 75,312 C77,328 80,344 83,354 C85,360 92,360 93,353 C95,334 94,308 90,293 C89,288 88,287 85,288 Z", mirror = true),
)

/** Neutral (non-muscle) shapes: head, neck, pelvis. */
private val NEUTRAL_PATHS = listOf(
  "M86,24 a14,18 0 1,0 28,0 a14,18 0 1,0 -28,0",
  "M92,38 L108,38 L106,50 L94,50 Z",
  "M84,160 L116,160 C118,172 116,182 110,188 L90,188 C84,182 82,172 84,160 Z",
)

private fun parsePath(pathData: String): Path =
  PathParser().parsePathString(pathData).toPath()

@Composable
private fun BodyFigure(
  isFront: Boolean,
  selectedGroup: String,
  setsForGroup: (String) -> Int,
  heatColor: (Int) -> Color,
  onSelectGroup: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors

  // Parsed once in authored 200×380 space; scaled per-canvas at draw time.
  val frontPaths = remember {
    FRONT_REGIONS.flatMap { region ->
      val base = parsePath(region.pathData)
      if (region.mirror) {
        val mirrored = parsePath(region.pathData).apply {
          transform(Matrix().apply { scale(-1f, 1f); translate(-200f, 0f) })
        }
        listOf(region.group to base, region.group to mirrored)
      } else {
        listOf(region.group to base)
      }
    }
  }
  val backPaths = remember {
    BACK_REGIONS.flatMap { region ->
      val base = parsePath(region.pathData)
      if (region.mirror) {
        val mirrored = parsePath(region.pathData).apply {
          transform(Matrix().apply { scale(-1f, 1f); translate(-200f, 0f) })
        }
        listOf(region.group to base, region.group to mirrored)
      } else {
        listOf(region.group to base)
      }
    }
  }
  val neutralPaths = remember { NEUTRAL_PATHS.map(::parsePath) }

  // Flip feel on side switch: quick squeeze + fade, spring back.
  var flipKey by remember { mutableStateOf(0) }
  val flipProgress = remember { androidx.compose.animation.core.Animatable(1f) }
  androidx.compose.runtime.LaunchedEffect(isFront) {
    flipKey++
    if (flipKey > 1) {
      flipProgress.snapTo(0f)
      flipProgress.animateTo(1f, IronMotion.smoothSpring())
    }
  }

  // Hit regions in canvas pixels, rebuilt on each draw.
  var hitRegions by remember { mutableStateOf<List<Pair<String, Region>>>(emptyList()) }

  Canvas(
    modifier = modifier
      .graphicsLayer {
        val p = flipProgress.value
        scaleX = 0.88f + 0.12f * p
        alpha = 0.25f + 0.75f * p
      }
      .pointerInput(isFront) {
        detectTapGestures { tap ->
          val hit = hitRegions.lastOrNull { (_, region) ->
            region.contains(tap.x.roundToInt(), tap.y.roundToInt())
          }
          if (hit != null) onSelectGroup(hit.first)
        }
      },
  ) {
    val scale = minOf(size.width / 200f, size.height / 380f)
    val offsetX = (size.width - 200f * scale) / 2f
    val offsetY = (size.height - 380f * scale) / 2f
    val matrix = Matrix().apply {
      translate(offsetX, offsetY)
      scale(scale, scale)
    }

    fun scaled(path: Path): Path = Path().apply {
      addPath(path)
      transform(matrix)
    }

    // Ambient accent glow behind the figure
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.10f),
          Color.Transparent,
        ),
        center = Offset(size.width / 2f, size.height * 0.44f),
        radius = size.height * 0.52f,
      ),
      radius = size.height * 0.52f,
      center = Offset(size.width / 2f, size.height * 0.44f),
    )

    // Neutral shapes
    neutralPaths.forEach { path ->
      val p = scaled(path)
      drawPath(p, color = colors.surfaceElevated)
      drawPath(p, color = colors.borderSubtle, style = Stroke(width = 0.8.dp.toPx()))
    }

    val regions = if (isFront) frontPaths else backPaths
    val scaledRegions = regions.map { (group, path) -> group to scaled(path) }

    // Glow pass for optimal-zone muscles
    with(drawContext.canvas.nativeCanvas) {
      val glowPaint = android.graphics.Paint().apply {
        isAntiAlias = true
        style = android.graphics.Paint.Style.FILL
        color = colors.accent.copy(alpha = 0.55f).toArgb()
        maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.NORMAL)
      }
      scaledRegions.forEach { (group, path) ->
        if (setsForGroup(group) in 10..20) {
          drawPath(path.asAndroidPath(), glowPaint)
        }
      }
    }

    // Muscle fills + outlines
    scaledRegions.forEach { (group, path) ->
      val sets = setsForGroup(group)
      drawPath(path, color = heatColor(sets))
      val isSelected = group == selectedGroup
      drawPath(
        path,
        color = if (isSelected) colors.inkPrimary else colors.canvas.copy(alpha = 0.55f),
        style = Stroke(width = if (isSelected) 1.6.dp.toPx() else 0.8.dp.toPx()),
      )
    }

    // Ab segment lines (front only)
    if (isFront) {
      val lineColor = colors.canvas.copy(alpha = 0.5f)
      val stroke = Stroke(width = 1.4f * scale)
      fun pt(x: Float, y: Float) = Offset(offsetX + x * scale, offsetY + y * scale)
      drawLine(lineColor, pt(82f, 118f), pt(118f, 118f), strokeWidth = stroke.width)
      drawLine(lineColor, pt(83f, 136f), pt(117f, 136f), strokeWidth = stroke.width)
      drawLine(lineColor, pt(100f, 102f), pt(100f, 154f), strokeWidth = stroke.width)
    }

    // Rebuild hit regions in canvas space
    hitRegions = scaledRegions.map { (group, path) ->
      val androidPath = path.asAndroidPath()
      val bounds = android.graphics.RectF()
      androidPath.computeBounds(bounds, true)
      val region = Region()
      region.setPath(
        androidPath,
        Region(
          bounds.left.toInt() - 2,
          bounds.top.toInt() - 2,
          bounds.right.toInt() + 2,
          bounds.bottom.toInt() + 2,
        ),
      )
      group to region
    }
  }
}

/**
 * Stable categorical-palette slot for a muscle group, shared by the weekly-volume
 * bars so a group keeps its hue across Progress. Unknown groups (e.g. Full Body)
 * fall back to slot 0, the brand accent.
 */
internal fun muscleGroupPaletteIndex(rawGroup: String): Int =
  when (normalizeMuscleKey(rawGroup)) {
    "Chest" -> 0
    "Back" -> 1
    "Shoulders" -> 2
    "Arms" -> 3
    "Core" -> 4
    "Legs" -> 5
    else -> 0
  }

private fun normalizeMuscleKey(raw: String): String {
  val lower = raw.trim().lowercase()
  return when {
    lower.contains("chest") || lower.contains("pec") -> "Chest"
    lower.contains("back") || lower.contains("lat") || lower.contains("trap") -> "Back"
    lower.contains("shoulder") || lower.contains("delt") -> "Shoulders"
    lower.contains("arm") || lower.contains("bicep") || lower.contains("tricep") || lower.contains("forearm") -> "Arms"
    lower.contains("core") || lower.contains("ab") -> "Core"
    lower.contains("leg") || lower.contains("quad") || lower.contains("ham") || lower.contains("glute") || lower.contains("calf") -> "Legs"
    else -> raw.ifBlank { "Full Body" }
  }
}
