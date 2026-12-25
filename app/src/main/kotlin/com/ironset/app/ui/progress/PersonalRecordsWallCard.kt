package com.ironset.app.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.PersonalRecordSummary
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.components.EmptyState
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.cardElevation
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens

/**
 * All-time Personal Records Trophy Wall inside ProgressScreen.
 */
@Composable
fun PersonalRecordsWallCard(
  records: List<PersonalRecordSummary>,
  weightUnit: WeightUnit,
  onSelectExercise: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  var showAll by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .cardElevation(shape = RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(IronIcons.Spark, contentDescription = null, tint = colors.success, modifier = Modifier.size(16.dp))
        Column {
          Text("Personal records", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
          Text("All-time best lifts & estimated 1RM", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
        }
      }
      if (records.isNotEmpty()) {
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(colors.successSoft)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
          Text(
            text = "${records.size} PRs",
            style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = colors.success,
          )
        }
      }
    }

    if (records.isEmpty()) {
      EmptyState(
        icon = IronIcons.Crown,
        headline = "No PRs yet",
        caption = "Check off weighted working sets to automatically track your all-time PRs and estimated 1RM records.",
        compact = true,
      )
      return@Column
    }

    val visibleRecords = if (showAll) records else records.take(5)
    visibleRecords.forEachIndexed { idx, pr ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(colors.surfaceElevated)
          .clickable { onSelectExercise(pr.exerciseName) }
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (idx == 0) colors.successSoft else colors.surfaceCard),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "${idx + 1}",
            style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = if (idx == 0) colors.success else colors.inkSecondary,
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = pr.exerciseName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${pr.muscleGroup} · ${pr.best1RmDateIso}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "${WorkoutLogic.formatWeightWithUnit(pr.bestWeightKg, weightUnit)} × ${pr.bestWeightReps}",
            style = IronSetTextStyles.TabularSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
          )
          Text(
            text = "1RM ${WorkoutLogic.formatWeightWithUnit(pr.best1RmKg, weightUnit)}",
            style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp),
            color = colors.success,
          )
        }
      }
    }

    if (records.size > 5) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(colors.surfaceElevated)
          .clickable { showAll = !showAll }
          .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (showAll) "Show top 5" else "View all ${records.size} records",
          style = MaterialTheme.typography.labelMedium,
          color = colors.inkPrimary,
        )
      }
    }
  }
}
