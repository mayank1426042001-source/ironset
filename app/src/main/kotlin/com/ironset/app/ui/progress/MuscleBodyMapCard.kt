package com.ironset.app.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironset.app.ui.components.cardElevation
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens

/**
 * Interactive Nothing-OS Front & Back Anatomical Muscle Heatmap.
 * Hue identifies the muscle group (categorical palette); saturation encodes
 * weekly completed working sets:
 * 0 = Resting (neutral) | 1–5 = Light | 6–9 = Building | 10–20 = Optimal (full hue) | 21+ = High Volume.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleBodyMapCard(
  stats: List<MuscleVolumeStat>,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val byGroup = remember(stats) {
    stats.associateBy { normalizeMuscleKey(it.muscleGroup) }
  }
  val allGroups = remember { listOf("Chest", "Back", "Shoulders", "Arms", "Core", "Legs") }
  var selectedGroup by remember(stats) {
    mutableStateOf(stats.firstOrNull()?.muscleGroup?.let(::normalizeMuscleKey) ?: "Chest")
  }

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

  fun muscleColor(group: String): Color {
    val sets = byGroup[group]?.completedSets ?: 0
    val hue = colors.musclePalette[muscleGroupPaletteIndex(group)]
    return when {
      sets <= 0 -> colors.surfaceElevated
      sets < 6 -> hue.copy(alpha = 0.35f)
      sets < 10 -> hue.copy(alpha = 0.65f)
      sets <= 20 -> hue
      else -> hue.copy(alpha = 0.85f)
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .cardElevation(shape = RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text("Muscle heatmap", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
        Text("Tap any muscle to inspect weekly sets", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
      }
      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(colors.surfaceElevated)
          .padding(horizontal = 9.dp, vertical = 4.dp),
      ) {
        Text("FRONT · BACK", style = IronSetTextStyles.TabularSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp), color = colors.inkSecondary)
      }
    }

    // Front + Back Interactive Vector Silhouettes
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(216.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      BodySilhouettePanel(
        title = "FRONT",
        isFront = true,
        selectedGroup = selectedGroup,
        colorForGroup = ::muscleColor,
        outlineColor = colors.borderStrong,
        headColor = colors.surfaceElevated,
        highlightBorder = colors.inkPrimary,
        onSelectGroup = { selectedGroup = it },
        modifier = Modifier.weight(1f),
      )
      BodySilhouettePanel(
        title = "BACK",
        isFront = false,
        selectedGroup = selectedGroup,
        colorForGroup = ::muscleColor,
        outlineColor = colors.borderStrong,
        headColor = colors.surfaceElevated,
        highlightBorder = colors.inkPrimary,
        onSelectGroup = { selectedGroup = it },
        modifier = Modifier.weight(1f),
      )
    }

    // Quick Muscle Selector Chips
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      allGroups.forEach { group ->
        val isSel = selectedGroup == group
        val count = byGroup[group]?.completedSets ?: 0
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (isSel) colors.primary else colors.surfaceElevated)
            .clickable { selectedGroup = group }
            .padding(horizontal = 10.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Box(
            modifier = Modifier
              .size(6.dp)
              .clip(CircleShape)
              .background(
                when {
                  count > 0 -> colors.musclePalette[muscleGroupPaletteIndex(group)]
                  isSel -> colors.onPrimary
                  else -> colors.borderStrong
                },
              ),
          )
          Text(
            text = "$group · $count",
            style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium),
            color = if (isSel) colors.onPrimary else colors.inkSecondary,
          )
        }
      }
    }

    // Selected Muscle Detail Strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(colors.surfaceElevated)
        .padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = selectedGroup,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = colors.inkPrimary,
        )
        Text(
          text = recoveryStatus,
          style = MaterialTheme.typography.labelSmall,
          color = if (selectedStat.completedSets in 10..20) colors.accent else colors.inkSecondary,
        )
      }
      Text(
        text = "${selectedStat.completedSets} / ${selectedStat.plannedSets} sets",
        style = IronSetTextStyles.TabularTimer.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
        color = if (selectedStat.completedSets in 10..20) colors.accent else colors.inkPrimary,
      )
    }

    // Compact Intensity Legend
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LegendDot("0", colors.surfaceElevated, colors.inkMuted)
      LegendDot("1–5", colors.accent.copy(alpha = 0.35f), colors.inkMuted)
      LegendDot("6–9", colors.accent.copy(alpha = 0.65f), colors.inkMuted)
      LegendDot("10–20 Optimal", colors.accent, colors.accent)
    }
  }
}

@Composable
private fun LegendDot(label: String, dotColor: Color, textColor: Color) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(dotColor),
    )
    Text(label, style = MaterialTheme.typography.labelSmall, color = textColor)
  }
}

private data class MuscleHitBox(val group: String, val rect: Rect)

@Composable
private fun BodySilhouettePanel(
  title: String,
  isFront: Boolean,
  selectedGroup: String,
  colorForGroup: (String) -> Color,
  outlineColor: Color,
  headColor: Color,
  highlightBorder: Color,
  onSelectGroup: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  var hitBoxes by remember { mutableStateOf<List<MuscleHitBox>>(emptyList()) }

  Column(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(colors.canvas.copy(alpha = 0.5f))
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
      .padding(vertical = 8.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = title,
      style = IronSetTextStyles.TabularSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
      color = colors.inkMuted,
    )
    Spacer(modifier = Modifier.height(4.dp))

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .pointerInput(isFront) {
          detectTapGestures { tap ->
            val hit = hitBoxes.lastOrNull { it.rect.contains(tap) }
            if (hit != null) {
              onSelectGroup(hit.group)
            }
          }
        },
    ) {
      val cx = size.width / 2f
      val h = size.height
      val unit = minOf(size.width / 100f, h / 160f)
      val boxes = mutableListOf<MuscleHitBox>()

      fun drawPart(group: String, left: Float, top: Float, width: Float, height: Float, radius: Float = 8f) {
        val r = Rect(cx + left * unit, top * unit, cx + (left + width) * unit, (top + height) * unit)
        boxes.add(MuscleHitBox(group, r))
        val fill = colorForGroup(group)
        val isSel = selectedGroup == group
        drawRoundRect(
          color = fill,
          topLeft = r.topLeft,
          size = r.size,
          cornerRadius = CornerRadius(radius * unit, radius * unit),
        )
        drawRoundRect(
          color = if (isSel) highlightBorder else outlineColor.copy(alpha = 0.55f),
          topLeft = r.topLeft,
          size = r.size,
          cornerRadius = CornerRadius(radius * unit, radius * unit),
          style = Stroke(width = if (isSel) 1.8.dp.toPx() else 0.8.dp.toPx()),
        )
      }

      // Head & Neck
      drawCircle(color = headColor, radius = 11f * unit, center = Offset(cx, 14f * unit))
      drawCircle(color = outlineColor.copy(alpha = 0.5f), radius = 11f * unit, center = Offset(cx, 14f * unit), style = Stroke(width = 0.8.dp.toPx()))
      drawRoundRect(
        color = headColor,
        topLeft = Offset(cx - 4.5f * unit, 24f * unit),
        size = Size(9f * unit, 7f * unit),
        cornerRadius = CornerRadius(3f * unit, 3f * unit),
      )

      // Shoulders (Delts)
      drawPart("Shoulders", -31f, 31f, 13f, 15f, 6.5f)
      drawPart("Shoulders", 18f, 31f, 13f, 15f, 6.5f)

      // Torso (Front: Chest + Core | Back: Upper/Mid Back + Lower Back)
      if (isFront) {
        drawPart("Chest", -17f, 32f, 16f, 20f, 6f)
        drawPart("Chest", 1f, 32f, 16f, 20f, 6f)
        drawPart("Core", -13f, 54f, 26f, 30f, 7f)
      } else {
        drawPart("Back", -17f, 32f, 34f, 30f, 8f)
        drawPart("Back", -13f, 64f, 26f, 19f, 6f)
      }

      // Arms (Biceps/Triceps + Forearms)
      drawPart("Arms", -32f, 47f, 11f, 33f, 5.5f)
      drawPart("Arms", 21f, 47f, 11f, 33f, 5.5f)

      // Legs (Quads/Hamstrings + Calves)
      drawPart("Legs", -16f, 87f, 14.5f, 38f, 6.5f)
      drawPart("Legs", 1.5f, 87f, 14.5f, 38f, 6.5f)
      drawPart("Legs", -15f, 127f, 12.5f, 29f, 5.5f)
      drawPart("Legs", 2.5f, 127f, 12.5f, 29f, 5.5f)

      hitBoxes = boxes
    }
  }
}

/**
 * Stable categorical-palette slot for a muscle group, shared by the body map
 * and the weekly-volume bars so a group keeps its hue across Progress.
 * Unknown groups (e.g. Full Body) fall back to slot 0, the brand accent.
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
