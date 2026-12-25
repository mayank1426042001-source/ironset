package com.ironset.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.ui.auth.CleanInputField
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.sheetElevation
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DayOptionsSheet(
  targetDate: LocalDate,
  selectedDay: DayWithExercises,
  isEffectiveRest: Boolean,
  isSkippedRest: Boolean,
  allDays: List<DayWithExercises>,
  onDismiss: () -> Unit,
  onSaveDayMeta: (customLabel: String, isRestDay: Boolean) -> Unit,
  onCopyToDay: (targetDayId: Long, targetDayName: String) -> Unit,
  onSkipWorkoutDate: () -> Unit,
  onMakeRestDayWorkout: () -> Unit,
  onResetDay: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var label by remember(targetDate, selectedDay.day.id) { mutableStateOf(selectedDay.day.customLabel) }
  var isRest by remember(targetDate, selectedDay.day.id) { mutableStateOf(selectedDay.day.isRestDay) }
  var showCopyTargets by remember { mutableStateOf(false) }
  val dateLabel = remember(targetDate) {
    targetDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
  }
  val dayTitle = remember(targetDate) {
    targetDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    modifier = Modifier.sheetElevation(),
    sheetState = sheetState,
    containerColor = colors.surfaceCard,
    contentColor = colors.inkPrimary,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(vertical = 12.dp)
          .width(36.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(colors.borderStrong),
      )
    },
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 4.dp),
    ) {
      Text(
        text = "$dayTitle · $dateLabel",
        style = MaterialTheme.typography.headlineSmall,
        color = colors.inkPrimary,
      )

      Spacer(modifier = Modifier.height(18.dp))

      CleanInputField(
        label = "Workout split label",
        value = label,
        placeholder = "e.g. Push, Pull, Legs, Upper",
        onValueChange = { label = it.take(28) },
      )

      Spacer(modifier = Modifier.height(10.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf("Push", "Pull", "Legs", "Upper", "Lower", "Full Body", "Cardio").forEach { preset ->
          val active = label.equals(preset, ignoreCase = true)
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(9.dp))
              .background(if (active) colors.primary else colors.surfaceElevated)
              .clickable {
                label = preset
                isRest = false
              }
              .padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Text(
              text = preset,
              style = MaterialTheme.typography.labelMedium,
              color = if (active) colors.onPrimary else colors.inkSecondary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.surfaceElevated)
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = IronIcons.MoonRest,
          contentDescription = null,
          tint = if (isRest) colors.inkPrimary else colors.inkSecondary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Rest day", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
          Text("Pause workouts and mark for recovery", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
        Switch(
          checked = isRest,
          onCheckedChange = { isRest = it },
          colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onPrimary,
            checkedTrackColor = colors.primary,
          ),
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(colors.primary)
          .clickable {
            onSaveDayMeta(label, isRest)
            onDismiss()
          },
        contentAlignment = Alignment.Center,
      ) {
        Text("Save changes", style = MaterialTheme.typography.labelLarge, color = colors.onPrimary)
      }

      Spacer(modifier = Modifier.height(18.dp))
      HorizontalDivider(color = colors.divider)
      Spacer(modifier = Modifier.height(8.dp))

      // Rolling Schedule Action (Date-specific: never overwrites other weeks' occurrences!)
      if (!isEffectiveRest) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
              onSkipWorkoutDate()
              onDismiss()
            }
            .padding(vertical = 12.dp, horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(IronIcons.Swap, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(19.dp))
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Skip $dateLabel · Move workouts +1 day", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
            Text("Marks only $dateLabel as rest and shifts every future workout forward by 1 day", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
          }
        }
      } else {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.accentSoft.copy(alpha = 0.65f))
            .clickable {
              onMakeRestDayWorkout()
              onDismiss()
            }
            .padding(vertical = 12.dp, horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(IronIcons.Dumbbell, contentDescription = null, tint = colors.accent, modifier = Modifier.size(19.dp))
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (isSkippedRest) "Undo skip · Train on $dateLabel" else "Make $dateLabel a workout day",
              style = MaterialTheme.typography.titleSmall,
              color = colors.inkPrimary,
            )
            Text(
              text = "Turns this rest day into a workout day and adjusts every following day automatically",
              style = MaterialTheme.typography.bodySmall,
              color = colors.inkSecondary,
            )
          }
        }
      }

      if (selectedDay.exercises.isNotEmpty() && !isEffectiveRest) {
        Spacer(modifier = Modifier.height(4.dp))

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { showCopyTargets = !showCopyTargets }
            .padding(vertical = 12.dp, horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(IronIcons.Copy, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(19.dp))
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Copy routine to another day", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
            Text("Duplicate all ${selectedDay.exercises.size} exercises", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
          }
          Icon(
            imageVector = if (showCopyTargets) IronIcons.ChevronUp else IronIcons.ChevronDown,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
          )
        }

        if (showCopyTargets) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp),
          ) {
            allDays.filter { it.day.id != selectedDay.day.id }.forEach { target ->
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(9.dp))
                  .background(colors.surfaceElevated)
                  .clickable {
                    onCopyToDay(target.day.id, target.day.fullName)
                    onDismiss()
                  }
                  .padding(horizontal = 12.dp, vertical = 8.dp),
              ) {
                Text(
                  text = target.day.fullName.take(3) + target.day.customLabel.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                  style = MaterialTheme.typography.labelMedium,
                  color = colors.inkPrimary,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
              onResetDay()
              onDismiss()
            }
            .padding(vertical = 12.dp, horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(IronIcons.Refresh, contentDescription = null, tint = colors.accent, modifier = Modifier.size(19.dp))
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Reset day for next week", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
            Text("Saves logged weights as previous history & clears checkmarks", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}
