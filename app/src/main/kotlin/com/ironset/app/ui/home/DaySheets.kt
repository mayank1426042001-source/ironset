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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.UserEntity
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.system.ReminderScheduler
import com.ironset.app.ui.auth.CleanInputField
import com.ironset.app.ui.components.IronIcons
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
            .background(colors.successSoft.copy(alpha = 0.65f))
            .clickable {
              onMakeRestDayWorkout()
              onDismiss()
            }
            .padding(vertical = 12.dp, horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(IronIcons.Dumbbell, contentDescription = null, tint = colors.success, modifier = Modifier.size(19.dp))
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
          Icon(IronIcons.Refresh, contentDescription = null, tint = colors.success, modifier = Modifier.size(19.dp))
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileSheet(
  user: UserEntity?,
  weightUnit: WeightUnit,
  themeMode: AppThemeMode,
  isDeloadWeek: Boolean,
  restChimeEnabled: Boolean,
  workoutReminderEnabled: Boolean,
  workoutReminderHour: Int,
  fuelReminderEnabled: Boolean,
  fuelReminderHour: Int,
  activeProgramName: String,
  isCloudConfigured: Boolean,
  isCloudSynced: Boolean,
  isCloudSyncing: Boolean,
  cloudSyncSummary: String,
  completedDaysCount: Int,
  activeDaysCount: Int,
  onSelectWeightUnit: (WeightUnit) -> Unit,
  onSelectThemeMode: (AppThemeMode) -> Unit,
  onToggleDeloadWeek: (Boolean) -> Unit,
  onToggleRestChime: (Boolean) -> Unit,
  onToggleWorkoutReminder: (Boolean, Int?) -> Unit,
  onToggleFuelReminder: (Boolean, Int?) -> Unit,
  onOpenPrograms: () -> Unit,
  onSyncCloudNow: () -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  onLoadSampleSplit: () -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showResetConfirmDialog by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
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
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(colors.surfaceElevated),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = (user?.displayName?.firstOrNull() ?: user?.email?.firstOrNull() ?: 'I').uppercaseChar().toString(),
            style = MaterialTheme.typography.titleLarge,
            color = colors.inkPrimary,
          )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = user?.displayName.orEmpty().ifBlank { "Athlete" },
            style = MaterialTheme.typography.titleLarge,
            color = colors.inkPrimary,
          )
          Text(
            text = user?.email.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
          )
        }
        if (activeDaysCount > 0) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(colors.successSoft)
              .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(
              text = "$completedDaysCount/$activeDaysCount done",
              style = MaterialTheme.typography.labelMedium,
              color = colors.success,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      Text("Weight unit", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(colors.surfaceElevated)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        WeightUnit.entries.forEach { unit ->
          val selected = unit == weightUnit
          Box(
            modifier = Modifier
              .weight(1f)
              .height(38.dp)
              .clip(RoundedCornerShape(9.dp))
              .background(if (selected) colors.primary else Color.Transparent)
              .clickable { onSelectWeightUnit(unit) },
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (unit == WeightUnit.KG) "Kilograms (kg)" else "Pounds (lbs)",
              style = MaterialTheme.typography.labelMedium,
              color = if (selected) colors.onPrimary else colors.inkSecondary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text("Appearance", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(colors.surfaceElevated)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        AppThemeMode.entries.forEach { mode ->
          val selected = mode == themeMode
          Box(
            modifier = Modifier
              .weight(1f)
              .height(38.dp)
              .clip(RoundedCornerShape(9.dp))
              .background(if (selected) colors.primary else Color.Transparent)
              .clickable { onSelectThemeMode(mode) },
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = when (mode) {
                AppThemeMode.DARK -> "Black"
                AppThemeMode.LIGHT -> "Light"
                AppThemeMode.SYSTEM -> "System"
              },
              style = MaterialTheme.typography.labelMedium,
              color = if (selected) colors.onPrimary else colors.inkSecondary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Deload Week Switch (Science-Based Hypertrophy Guide)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.surfaceElevated)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = IronIcons.MoonRest,
          contentDescription = null,
          tint = if (isDeloadWeek) colors.success else colors.inkSecondary,
          modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Deload week", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
          Text("Half working sets · −15% load (6–8 wk recovery)", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
        Switch(
          checked = isDeloadWeek,
          onCheckedChange = onToggleDeloadWeek,
          colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onPrimary,
            checkedTrackColor = colors.primary,
          ),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Rest Timer Audio Chime & Lock-Screen Countdown
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.surfaceElevated)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = IronIcons.Timer,
          contentDescription = null,
          tint = if (restChimeEnabled) colors.inkPrimary else colors.inkSecondary,
          modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Rest timer chime", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
          Text("Audio chime + lock-screen countdown controls", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
        Switch(
          checked = restChimeEnabled,
          onCheckedChange = onToggleRestChime,
          colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onPrimary,
            checkedTrackColor = colors.primary,
          ),
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Quiet Daily Reminders
      Text("Quiet daily reminders", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
      Spacer(modifier = Modifier.height(8.dp))
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.surfaceElevated)
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(IronIcons.Bell, contentDescription = null, tint = if (workoutReminderEnabled) colors.inkPrimary else colors.inkMuted, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Workout reminder", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
            Text(
              text = if (workoutReminderEnabled) "Daily at ${ReminderScheduler.formatHour(workoutReminderHour)} (skips rest & done days)" else "Off",
              style = MaterialTheme.typography.bodySmall,
              color = colors.inkSecondary,
            )
          }
          Switch(
            checked = workoutReminderEnabled,
            onCheckedChange = { onToggleWorkoutReminder(it, null) },
            colors = SwitchDefaults.colors(checkedThumbColor = colors.onPrimary, checkedTrackColor = colors.primary),
          )
        }

        if (workoutReminderEnabled) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(7, 17, 18, 19, 20).forEach { hr ->
              val active = workoutReminderHour == hr
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (active) colors.primary else colors.surfaceCard)
                  .clickable { onToggleWorkoutReminder(true, hr) }
                  .padding(horizontal = 10.dp, vertical = 5.dp),
              ) {
                Text(
                  text = ReminderScheduler.formatHour(hr),
                  style = MaterialTheme.typography.labelSmall,
                  color = if (active) colors.onPrimary else colors.inkSecondary,
                )
              }
            }
          }
        }

        HorizontalDivider(color = colors.divider)

        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(IronIcons.Check, contentDescription = null, tint = if (fuelReminderEnabled) colors.success else colors.inkMuted, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Evening fuel check-in", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
            Text(
              text = if (fuelReminderEnabled) "At ${ReminderScheduler.formatHour(fuelReminderHour)} · only if protein, creatine or steps open" else "Off",
              style = MaterialTheme.typography.bodySmall,
              color = colors.inkSecondary,
            )
          }
          Switch(
            checked = fuelReminderEnabled,
            onCheckedChange = { onToggleFuelReminder(it, null) },
            colors = SwitchDefaults.colors(checkedThumbColor = colors.onPrimary, checkedTrackColor = colors.primary),
          )
        }

        if (fuelReminderEnabled) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(20, 21, 22).forEach { hr ->
              val active = fuelReminderHour == hr
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (active) colors.primary else colors.surfaceCard)
                  .clickable { onToggleFuelReminder(true, hr) }
                  .padding(horizontal = 10.dp, vertical = 5.dp),
              ) {
                Text(
                  text = ReminderScheduler.formatHour(hr),
                  style = MaterialTheme.typography.labelSmall,
                  color = if (active) colors.onPrimary else colors.inkSecondary,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Program / Split Switcher Shortcut
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.surfaceElevated)
          .clickable {
            onDismiss()
            onOpenPrograms()
          }
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(IronIcons.Layers, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Programs & split switcher", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
          Text(activeProgramName, style = MaterialTheme.typography.bodySmall, color = colors.success)
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Automatic Account Cloud Sync Status
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.surfaceElevated)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = IronIcons.Cloud,
          contentDescription = null,
          tint = when {
            isCloudSynced -> colors.success
            isCloudSyncing -> colors.inkPrimary
            else -> colors.inkSecondary
          },
          modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Account sync", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
          Text(
            text = cloudSyncSummary,
            style = MaterialTheme.typography.bodySmall,
            color = if (isCloudSynced) colors.success else colors.inkSecondary,
          )
        }
        if (isCloudConfigured) {
          Spacer(modifier = Modifier.width(10.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(colors.surfaceCard)
              .clickable(enabled = !isCloudSyncing) { onSyncCloudNow() }
              .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (isCloudSyncing) "Syncing" else "Sync",
              style = MaterialTheme.typography.labelSmall,
              color = if (isCloudSyncing) colors.inkMuted else colors.inkPrimary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Backup & Cloud Sync (Google Drive / Local JSON via Android SAF)
      Text("Local backup", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surfaceElevated)
            .clickable {
              onDismiss()
              onExportBackup()
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(IronIcons.ExportIcon, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(7.dp))
          Text("Export .json", style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
        }
        Row(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surfaceElevated)
            .clickable {
              onDismiss()
              onImportBackup()
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(IronIcons.ImportIcon, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(7.dp))
          Text("Import .json", style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
        }
      }
      Spacer(modifier = Modifier.height(5.dp))
      Text(
        text = "Save or restore your split, sets, history & habits via Google Drive or device files.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkMuted,
      )

      Spacer(modifier = Modifier.height(16.dp))
      HorizontalDivider(color = colors.divider)
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable {
            showResetConfirmDialog = true
          }
          .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(IronIcons.Spark, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text("Reset to 6-Day Hypertrophy Split", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
          Text("Loads the default Push / Pull / Legs guide with all images & tutorials", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(colors.dangerSoft)
          .clickable {
            onDismiss()
            onSignOut()
          }
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(IronIcons.Logout, contentDescription = null, tint = colors.danger, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Sign out", style = MaterialTheme.typography.titleSmall, color = colors.danger)
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }

  if (showResetConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showResetConfirmDialog = false },
      containerColor = colors.surfaceCard,
      titleContentColor = colors.inkPrimary,
      textContentColor = colors.inkSecondary,
      shape = RoundedCornerShape(20.dp),
      title = {
        Text(
          text = "Reset to default split?",
          style = MaterialTheme.typography.titleLarge,
          color = colors.inkPrimary,
        )
      },
      text = {
        Text(
          text = "This will replace your current 7-day split with the default 6-Day Hypertrophy guide and clear any custom schedule shifts. This action cannot be undone.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.inkSecondary,
        )
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirmDialog = false }) {
          Text("Cancel", style = MaterialTheme.typography.labelLarge, color = colors.inkSecondary)
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            showResetConfirmDialog = false
            onLoadSampleSplit()
            onDismiss()
          },
        ) {
          Text("Reset split", style = MaterialTheme.typography.labelLarge, color = colors.danger)
        }
      },
    )
  }
}
