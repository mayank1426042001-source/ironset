package com.ironset.app.ui.profile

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.spatialGlassCard
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.home.ActivityRingCanvas
import com.ironset.app.ui.home.WorkoutHomeViewModel
import com.ironset.app.ui.progress.ProgressSectionFilter
import com.ironset.app.ui.progress.ProgressViewModel
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.io.File

@Composable
fun ProfileHubScreen(
  homeViewModel: WorkoutHomeViewModel,
  progressViewModel: ProgressViewModel,
  onOpenEditProfile: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenPrograms: () -> Unit,
  onOpenProgressSection: (ProgressSectionFilter) -> Unit,
) {
  val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
  val profileDetails by homeViewModel.profileDetails.collectAsStateWithLifecycle()
  val progressState by progressViewModel.uiState.collectAsStateWithLifecycle()
  val colors = IronSetThemeTokens.colors

  val displayName = homeState.user?.displayName?.ifBlank { "Athlete" } ?: "Athlete"
  val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "M"
  val totalWorkouts = progressState.workoutLogs.size
  val streakDays = homeState.currentStreakDays
  val latestWeightKg = progressState.bodyMeasurements.firstOrNull()?.weightKg
    ?: progressState.todayHabit?.bodyweightKg
  val weightDisplay = when {
    latestWeightKg != null -> WorkoutLogic.formatWeightWithUnit(latestWeightKg, homeState.weightUnit)
    profileDetails.weightDisplay.isNotBlank() -> "${profileDetails.weightDisplay} ${homeState.weightUnit.label}"
    else -> "—"
  }
  val weeklyCompletion = if (homeState.activeTrainingDaysCount > 0) {
    (homeState.completedDaysCount.toFloat() / homeState.activeTrainingDaysCount.toFloat()).coerceIn(0.15f, 1f)
  } else {
    0.25f
  }

  val fuelDoneCount = listOfNotNull(
    progressState.todayHabit?.proteinDone,
    progressState.todayHabit?.creatineDone,
    progressState.todayHabit?.sleepDone,
    progressState.todayHabit?.stepsDone,
  ).count { it }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { _ ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize()) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
      ) {
        // 1. Top Header: Profile title left + Edit Profile (pencil) & Settings (gear) right
        item(key = "profile_top_bar") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Profile",
              style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
              ),
              color = colors.inkPrimary,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .spatialGlassPill(shape = CircleShape)
                  .clickable { onOpenEditProfile() },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = IronIcons.Edit,
                  contentDescription = "Edit profile",
                  tint = colors.inkPrimary,
                  modifier = Modifier.size(18.dp),
                )
              }
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .spatialGlassPill(shape = CircleShape)
                  .clickable { onOpenSettings() },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = IronIcons.Settings,
                  contentDescription = "Settings",
                  tint = colors.inkPrimary,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }
        }

        // 2. Centered Identity Hero with Luminous Ring around Avatar
        item(key = "profile_hero") {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier
                .size(92.dp)
                .clickable { onOpenEditProfile() },
              contentAlignment = Alignment.Center,
            ) {
              ActivityRingCanvas(
                progress = weeklyCompletion,
                strokeWidth = 5.5.dp,
                showGlow = true,
                modifier = Modifier.fillMaxSize(),
              )
              Box(
                modifier = Modifier
                  .size(72.dp)
                  .clip(CircleShape)
                  .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center,
              ) {
                val avatarFile = profileDetails.avatarPath.takeIf { it.isNotBlank() }?.let { File(it) }
                if (avatarFile != null && avatarFile.exists()) {
                  AsyncImage(
                    model = avatarFile,
                    contentDescription = "Profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                } else {
                  Text(
                    text = initial,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.inkPrimary,
                  )
                }
              }
            }

            Text(
              text = displayName,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = colors.inkPrimary,
            )

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(if (homeState.isCloudSynced) colors.success else colors.inkMuted),
              )
              Text(
                text = "${homeState.activeProgramName} · ${if (homeState.isCloudSynced) "Synced" else "Offline"}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        // 3. 3-Column Borderless Tabular Stats Row separated by crisp hairlines
        item(key = "profile_stats") {
          Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ProfileStatCell(
                value = "$totalWorkouts",
                label = "Workouts",
                accent = false,
                modifier = Modifier.weight(1f),
              )
              Box(modifier = Modifier.width(1.dp).height(34.dp).background(colors.divider))
              ProfileStatCell(
                value = "${streakDays}d",
                label = "Streak",
                accent = streakDays > 0,
                modifier = Modifier.weight(1f),
              )
              Box(modifier = Modifier.width(1.dp).height(34.dp).background(colors.divider))
              ProfileStatCell(
                value = weightDisplay,
                label = "Weight",
                accent = false,
                modifier = Modifier.weight(1f),
              )
            }
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
          }
        }

        // 4. 2-Column Dark-Glass Navigation Hub (6 Destinations)
        item(key = "profile_hub_grid") {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
              text = "TRAINING & BODY HUB",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp,
              ),
              color = colors.inkSecondary,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              ProfileHubTile(
                icon = IronIcons.Layers,
                title = "Programs & Splits",
                subtitle = homeState.activeProgramName,
                onClick = onOpenPrograms,
                modifier = Modifier.weight(1f),
              )
              ProfileHubTile(
                icon = IronIcons.Chart,
                title = "Statistics & PRs",
                subtitle = "${progressState.personalRecords.size} PRs · ${progressState.workoutLogs.size} logs",
                onClick = { onOpenProgressSection(ProgressSectionFilter.STATISTICS) },
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              val topMuscle = progressState.muscleVolume.maxByOrNull { it.completedSets }
              ProfileHubTile(
                icon = IronIcons.BodyMap,
                title = "Muscle Heatmap",
                subtitle = topMuscle?.let { "${it.muscleGroup} · ${it.completedSets}/${it.plannedSets} sets" } ?: "Front & back map",
                onClick = { onOpenProgressSection(ProgressSectionFilter.MUSCLE_HEATMAP) },
                modifier = Modifier.weight(1f),
              )
              ProfileHubTile(
                icon = IronIcons.Ruler,
                title = "Measures",
                subtitle = if (progressState.bodyMeasurements.isNotEmpty()) {
                  "${progressState.bodyMeasurements.size} check-ins"
                } else {
                  "Track body stats"
                },
                onClick = { onOpenProgressSection(ProgressSectionFilter.MEASURES) },
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              ProfileHubTile(
                icon = IronIcons.Camera,
                title = "Progress Photos",
                subtitle = "${progressState.progressPhotos.size} private photos",
                onClick = { onOpenProgressSection(ProgressSectionFilter.PROGRESS_PHOTOS) },
                modifier = Modifier.weight(1f),
              )
              ProfileHubTile(
                icon = IronIcons.Flame,
                title = "Daily Fuel",
                subtitle = "$fuelDoneCount / 4 habits today",
                onClick = { onOpenProgressSection(ProgressSectionFilter.DAILY_FUEL) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileStatCell(
  value: String,
  label: String,
  accent: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Text(
      text = value,
      style = IronSetTextStyles.TabularTimer.copy(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
      ),
      color = if (accent) colors.success else colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = colors.inkSecondary,
    )
  }
}

@Composable
private fun ProfileHubTile(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  Column(
    modifier = modifier
      .height(126.dp)
      .spatialGlassCard(shape = RoundedCornerShape(22.dp))
      .clickable { onClick() }
      .padding(16.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(colors.successSoft),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = colors.success,
          modifier = Modifier.size(18.dp),
        )
      }
      Icon(
        imageVector = IronIcons.ChevronRight,
        contentDescription = null,
        tint = colors.inkMuted,
        modifier = Modifier.size(16.dp),
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
