package com.ironset.app.ui.profile

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.system.ReminderScheduler
import com.ironset.app.system.RestTimerNotificationHelper
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.spatialGlassCard
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.home.WorkoutHomeViewModel
import com.ironset.app.ui.theme.IronSetThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(
  viewModel: WorkoutHomeViewModel,
  onNavigateBack: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val colors = IronSetThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var showResetConfirm by remember { mutableStateOf(false) }
  var showSubscriptionDialog by remember { mutableStateOf(false) }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { }

  fun ensureNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !RestTimerNotificationHelper.hasNotificationPermission(context)
    ) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val exportBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        try {
          val json = viewModel.buildBackupJson()
          withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(json.toByteArray(Charsets.UTF_8))
            }
          }
          viewModel.notifyMessage("Backup exported to JSON")
        } catch (_: Exception) {
          viewModel.notifyMessage("Could not save backup file")
        }
      }
    }
  }

  val importBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        try {
          val raw = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
          }
          if (!raw.isNullOrBlank()) {
            viewModel.importBackupJson(raw)
          } else {
            viewModel.notifyMessage("Selected backup file is empty")
          }
        } catch (_: Exception) {
          viewModel.notifyMessage("Could not read backup file")
        }
      }
    }
  }

  LaunchedEffect(uiState.statusMessage) {
    val msg = uiState.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearMessage()
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState, modifier = Modifier.navigationBarsPadding()) },
  ) { innerPadding ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding(),
      ) {
        // Top Header
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .spatialGlassPill(shape = CircleShape)
              .clickable { onNavigateBack() },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = IronIcons.ChevronLeft,
              contentDescription = "Back",
              tint = colors.inkPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
          Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
          )
        }

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .navigationBarsPadding(),
          contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 36.dp),
          verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
          // 1. Subscription Card
          item(key = "subscription") {
            SettingsGroup(title = "SUBSCRIPTION") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { showSubscriptionDialog = true }
                  .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.accentSoft),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = IronIcons.Crown,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(19.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Manage Subscription",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary,
                  )
                  Text(
                    text = "IronSet Pro · All features unlocked",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accent,
                  )
                }
                Icon(
                  imageVector = IronIcons.ChevronRight,
                  contentDescription = null,
                  tint = colors.inkMuted,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }

          // 2. Account & Cloud Sync
          item(key = "cloud_sync") {
            SettingsGroup(title = "ACCOUNT & CLOUD SYNC") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (uiState.isCloudSynced) colors.accent else colors.inkMuted),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Cloud Sync",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary,
                  )
                  Text(
                    text = uiState.cloudSyncSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                  )
                }
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accentSoft)
                    .clickable(enabled = !uiState.isCloudSyncing) { viewModel.syncCloudNow() }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                  Text(
                    text = if (uiState.isCloudSyncing) "Syncing..." else "Sync",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.accent,
                  )
                }
              }

              HorizontalDivider(color = colors.divider, thickness = 1.dp)

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    exportBackupLauncher.launch("ironset-backup-${LocalDate.now()}.json")
                  }
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(IronIcons.ExportIcon, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
                  Text("Export JSON Backup", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                }
                Icon(IronIcons.ChevronRight, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(16.dp))
              }

              HorizontalDivider(color = colors.divider, thickness = 1.dp)

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                  }
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(IronIcons.ImportIcon, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
                  Text("Import JSON Backup", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                }
                Icon(IronIcons.ChevronRight, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(16.dp))
              }
            }
          }

          // 3. Preferences (Theme, Weight Unit, Deload Mode)
          item(key = "preferences") {
            SettingsGroup(title = "PREFERENCES") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Appearance", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                CompactPillToggle(
                  leftLabel = "Dark",
                  rightLabel = "Light",
                  isLeftSelected = uiState.themeMode != AppThemeMode.LIGHT,
                  onSelectLeft = { viewModel.setThemeMode(AppThemeMode.DARK) },
                  onSelectRight = { viewModel.setThemeMode(AppThemeMode.LIGHT) },
                )
              }

              HorizontalDivider(color = colors.divider, thickness = 1.dp)

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Weight Units", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                CompactPillToggle(
                  leftLabel = "kg",
                  rightLabel = "lbs",
                  isLeftSelected = uiState.weightUnit == WeightUnit.KG,
                  onSelectLeft = { viewModel.setWeightUnit(WeightUnit.KG) },
                  onSelectRight = { viewModel.setWeightUnit(WeightUnit.LBS) },
                )
              }

              HorizontalDivider(color = colors.divider, thickness = 1.dp)

              SettingsSwitchRow(
                title = "Deload Week Mode",
                subtitle = "Half working sets · −15% load",
                checked = uiState.isDeloadWeek,
                onCheckedChange = viewModel::setDeloadWeek,
              )
            }
          }

          // 4. Notifications
          item(key = "notifications") {
            SettingsGroup(title = "NOTIFICATIONS") {
              SettingsSwitchRow(
                title = "Workout Reminder",
                subtitle = "Daily at ${ReminderScheduler.formatHour(uiState.workoutReminderHour)}",
                checked = uiState.workoutReminderEnabled,
                onCheckedChange = { enabled ->
                  if (enabled) ensureNotificationPermissionIfNeeded()
                  viewModel.setWorkoutReminder(enabled, uiState.workoutReminderHour)
                },
              )

              HorizontalDivider(color = colors.divider, thickness = 1.dp)

              SettingsSwitchRow(
                title = "Daily Fuel Reminder",
                subtitle = "Evening check-in at ${ReminderScheduler.formatHour(uiState.fuelReminderHour)}",
                checked = uiState.fuelReminderEnabled,
                onCheckedChange = { enabled ->
                  if (enabled) ensureNotificationPermissionIfNeeded()
                  viewModel.setFuelReminder(enabled, uiState.fuelReminderHour)
                },
              )

              HorizontalDivider(color = colors.divider, thickness = 1.dp)

              SettingsSwitchRow(
                title = "Rest Timer Chime",
                subtitle = "Audible cue when rest ends",
                checked = uiState.restChimeEnabled,
                onCheckedChange = viewModel::setRestChimeEnabled,
              )
            }
          }

          // 5. Danger Zone (Reset Split with confirmation + Log Out)
          item(key = "danger_zone") {
            SettingsGroup(title = "DANGER ZONE") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { showResetConfirm = true }
                  .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Reset to Default Split",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary,
                  )
                  Text(
                    text = "Restore 6-Day Science-Based Hypertrophy split",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                  )
                }
                Icon(IronIcons.ChevronRight, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(16.dp))
              }

              HorizontalDivider(color = colors.divider, thickness = 1.dp)

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { viewModel.signOut() }
                  .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = IronIcons.Logout,
                  contentDescription = null,
                  tint = colors.accent,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Log Out",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = colors.accent,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showResetConfirm) {
    AlertDialog(
      onDismissRequest = { showResetConfirm = false },
      containerColor = colors.sheetSurface,
      titleContentColor = colors.inkPrimary,
      textContentColor = colors.inkSecondary,
      title = { Text("Reset to Default Split?", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "This will replace your current weekly exercises with the default 6-Day Science-Based Hypertrophy split. This action cannot be undone.",
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showResetConfirm = false
            viewModel.loadSampleSplit()
          },
        ) {
          Text("Reset Split", color = colors.danger, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirm = false }) {
          Text("Cancel", color = colors.inkSecondary)
        }
      },
    )
  }

  if (showSubscriptionDialog) {
    AlertDialog(
      onDismissRequest = { showSubscriptionDialog = false },
      containerColor = colors.sheetSurface,
      titleContentColor = colors.inkPrimary,
      textContentColor = colors.inkSecondary,
      title = { Text("IronSet Pro", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "All Pro features — cloud sync, unlimited custom splits, muscle heatmap, PR tracking, and private progress photos — are active on your account.",
        )
      },
      confirmButton = {
        TextButton(onClick = { showSubscriptionDialog = false }) {
          Text("Done", color = colors.accent, fontWeight = FontWeight.Bold)
        }
      },
    )
  }
}

@Composable
private fun SettingsGroup(
  title: String,
  content: @Composable () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp,
      ),
      color = colors.inkSecondary,
      modifier = Modifier.padding(start = 6.dp),
    )
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .spatialGlassCard(shape = RoundedCornerShape(20.dp)),
    ) {
      content()
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
      Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = colors.onAccent,
        checkedTrackColor = colors.accent,
        uncheckedThumbColor = colors.inkSecondary,
        uncheckedTrackColor = colors.surfaceElevated,
        uncheckedBorderColor = colors.borderSubtle,
      ),
    )
  }
}

@Composable
private fun CompactPillToggle(
  leftLabel: String,
  rightLabel: String,
  isLeftSelected: Boolean,
  onSelectLeft: () -> Unit,
  onSelectRight: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Row(
    modifier = Modifier
      .clip(CircleShape)
      .background(colors.surfaceElevated)
      .border(1.dp, colors.borderSubtle, CircleShape)
      .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Box(
      modifier = Modifier
        .clip(CircleShape)
        .background(if (isLeftSelected) colors.accent else Color.Transparent)
        .clickable { onSelectLeft() }
        .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
      Text(
        text = leftLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = if (isLeftSelected) colors.onAccent else colors.inkSecondary,
      )
    }
    Box(
      modifier = Modifier
        .clip(CircleShape)
        .background(if (!isLeftSelected) colors.accent else Color.Transparent)
        .clickable { onSelectRight() }
        .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
      Text(
        text = rightLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = if (!isLeftSelected) colors.onAccent else colors.inkSecondary,
      )
    }
  }
}
