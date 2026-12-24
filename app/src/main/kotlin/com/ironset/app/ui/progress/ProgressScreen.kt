package com.ironset.app.ui.progress

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironset.app.data.local.entity.DailyHabitEntity
import com.ironset.app.data.local.entity.ExerciseProgressLogEntity
import com.ironset.app.data.local.entity.WorkoutLogEntity
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.system.WorkoutSessionController
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.NotionCheckbox
import com.ironset.app.ui.components.NotionStrikeText
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetTheme
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.time.LocalDate

enum class ProgressSectionFilter(val title: String, val subtitle: String) {
  ALL("Progress", "Consistency, strength & daily fuel"),
  STATISTICS("Statistics & PRs", "Consistency, PR records & strength curves"),
  MUSCLE_HEATMAP("Muscle Heatmap", "Front & back weekly working-set intensity"),
  MEASURES("Measures", "Bodyweight & circumference tracking"),
  PROGRESS_PHOTOS("Progress Photos", "Private check-ins & before/after compare"),
  DAILY_FUEL("Daily Fuel", "Protein, creatine, sleep, steps & weight"),
}

@Composable
fun ProgressScreen(
  viewModel: ProgressViewModel,
  sectionFilter: ProgressSectionFilter = ProgressSectionFilter.ALL,
  onNavigateBack: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var pendingPoseTag by remember { mutableStateOf("Front") }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.addProgressPhoto(uri, pendingPoseTag)
    }
  }

  ProgressScreenContent(
    uiState = uiState,
    sectionFilter = sectionFilter,
    onNavigateBack = onNavigateBack,
    onToggleHabit = viewModel::toggleHabit,
    onUpdateBodyweight = viewModel::updateBodyweight,
    onSelectExercise = viewModel::selectExercise,
    onSaveBodyMeasurement = viewModel::saveBodyMeasurement,
    onPickProgressPhoto = { pose ->
      pendingPoseTag = pose
      photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    },
    onDeleteProgressPhoto = viewModel::deleteProgressPhoto,
  )
}

@Composable
fun ProgressScreenContent(
  uiState: ProgressUiState,
  sectionFilter: ProgressSectionFilter = ProgressSectionFilter.ALL,
  onNavigateBack: () -> Unit,
  onToggleHabit: (String) -> Unit,
  onUpdateBodyweight: (Double?) -> Unit,
  onSelectExercise: (String) -> Unit,
  onSaveBodyMeasurement: (
    weightKg: Double?,
    chestCm: Double?,
    waistCm: Double?,
    armsCm: Double?,
    thighsCm: Double?,
    shouldersCm: Double?,
    hipsCm: Double?,
    notes: String?,
  ) -> Unit = { _, _, _, _, _, _, _, _ -> },
  onPickProgressPhoto: (poseTag: String) -> Unit = {},
  onDeleteProgressPhoto: (Long) -> Unit = {},
) {
  val colors = IronSetThemeTokens.colors

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { _ ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Liquid-Glass Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(start = 18.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .spatialGlassPill(shape = CircleShape)
            .clickable { onNavigateBack() },
          contentAlignment = Alignment.Center,
        ) {
          Icon(IronIcons.ChevronLeft, contentDescription = "Back", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text = sectionFilter.title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
          )
          Text(
            text = sectionFilter.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
          )
        }
      }

      val showFuel = sectionFilter == ProgressSectionFilter.ALL || sectionFilter == ProgressSectionFilter.DAILY_FUEL
      val showStats = sectionFilter == ProgressSectionFilter.ALL || sectionFilter == ProgressSectionFilter.STATISTICS
      val showHeatmap = sectionFilter == ProgressSectionFilter.ALL || sectionFilter == ProgressSectionFilter.MUSCLE_HEATMAP
      val showMeasures = sectionFilter == ProgressSectionFilter.ALL || sectionFilter == ProgressSectionFilter.MEASURES
      val showPhotos = sectionFilter == ProgressSectionFilter.ALL || sectionFilter == ProgressSectionFilter.PROGRESS_PHOTOS

      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        // 1. Daily Recovery & Fuel Strip (Notion-style checkboxes + Bodyweight)
        if (showFuel) {
          item(key = "daily_fuel", contentType = "daily_fuel") {
            DailyFuelCard(
              habit = uiState.todayHabit,
              weightUnit = uiState.weightUnit,
              onToggleHabit = onToggleHabit,
              onUpdateBodyweight = onUpdateBodyweight,
            )
          }
        }

        // 2. Consistency Calendar Heatmap & Streak
        if (showStats) {
          item(key = "consistency", contentType = "consistency") {
            ConsistencyCard(
              streakDays = uiState.currentStreakDays,
              totalWorkouts = uiState.workoutLogs.size,
              loggedDatesIso = uiState.loggedDatesIso,
            )
          }
        }

        // 3. Interactive Muscle Body Map Heatmap (Front & Back)
        if (showHeatmap) {
          if (uiState.muscleVolume.isNotEmpty()) {
            item(key = "muscle_body_map", contentType = "muscle_body_map") {
              MuscleBodyMapCard(stats = uiState.muscleVolume)
            }
            item(key = "muscle_volume", contentType = "muscle_volume") {
              MuscleVolumeCard(stats = uiState.muscleVolume)
            }
          } else {
            item(key = "muscle_empty") {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(20.dp))
                  .background(colors.surfaceCard)
                  .border(1.dp, colors.borderSubtle, RoundedCornerShape(20.dp))
                  .padding(24.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Complete sets in your workout split to light up your weekly muscle heatmap.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = colors.inkSecondary,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        }

        // 4. Personal Records Trophy Wall & Strength Progression Chart
        if (showStats) {
          item(key = "pr_wall", contentType = "pr_wall") {
            PersonalRecordsWallCard(
              records = uiState.personalRecords,
              weightUnit = uiState.weightUnit,
              onSelectExercise = onSelectExercise,
            )
          }

          item(key = "strength_chart", contentType = "strength_chart") {
            StrengthChartCard(
              exerciseNames = uiState.exerciseNames,
              selectedExercise = uiState.selectedExerciseName,
              history = uiState.selectedExerciseHistory,
              weightUnit = uiState.weightUnit,
              onSelectExercise = onSelectExercise,
            )
          }
        }

        // 5. Body Measurements
        if (showMeasures) {
          item(key = "body_measurements", contentType = "body_measurements") {
            BodyMeasurementsCard(
              measurements = uiState.bodyMeasurements,
              weightUnit = uiState.weightUnit,
              onSaveMeasurement = onSaveBodyMeasurement,
            )
          }
        }

        // 6. Progress Photos Timeline
        if (showPhotos) {
          item(key = "progress_photos", contentType = "progress_photos") {
            ProgressPhotosTimelineCard(
              photos = uiState.progressPhotos,
              weightUnit = uiState.weightUnit,
              onPickNewPhoto = onPickProgressPhoto,
              onDeletePhoto = onDeleteProgressPhoto,
            )
          }
        }

        // 7. Recent Workout History Log
        if (showStats && uiState.workoutLogs.isNotEmpty()) {
          item(key = "history_header", contentType = "history_header") {
            Text(
              text = "Recent sessions",
              style = MaterialTheme.typography.titleMedium,
              color = colors.inkPrimary,
              modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
          }
          items(uiState.workoutLogs.take(12), key = { it.id }, contentType = { "workout_log" }) { log ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceCard)
                .padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(log.splitLabel, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                val durPart = if (log.durationSeconds > 0) " · ${WorkoutSessionController.formatElapsed(log.durationSeconds)}" else ""
                val prPart = if (log.prsCount > 0) " · ${log.prsCount} PR" else ""
                Text("${log.dateIso} · ${log.dayName}$durPart$prPart", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "${log.workingSetsCompleted} sets",
                  style = IronSetTextStyles.TabularSmall,
                  color = colors.inkPrimary,
                )
                if (log.totalVolumeKg > 0.0) {
                  Text(
                    text = WorkoutLogic.formatWeightWithUnit(log.totalVolumeKg, uiState.weightUnit),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent,
                  )
                }
              }
            }
          }
        }
      }
    }
    }
  }
}

@Composable
private fun DailyFuelCard(
  habit: DailyHabitEntity?,
  weightUnit: WeightUnit,
  onToggleHabit: (String) -> Unit,
  onUpdateBodyweight: (Double?) -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val bwFormatted = remember(habit?.bodyweightKg, weightUnit) {
    habit?.bodyweightKg?.let { WorkoutLogic.formatNumber(WorkoutLogic.kgToDisplay(it, weightUnit)) }.orEmpty()
  }
  var bwInput by remember(habit?.dateIso, weightUnit) { mutableStateOf(bwFormatted) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .padding(16.dp),
  ) {
    val doneCount = listOf(
      habit?.proteinDone == true,
      habit?.creatineDone == true,
      habit?.stepsDone == true,
      habit?.sleepDone == true,
    ).count { it }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Daily fuel & recovery", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
      Text("$doneCount / 4", style = IronSetTextStyles.TabularSmall, color = if (doneCount == 4) colors.accent else colors.inkSecondary)
    }

    Spacer(modifier = Modifier.height(10.dp))

    val items = listOf(
      Triple("protein", "Protein · 130–160 g daily", habit?.proteinDone == true),
      Triple("creatine", "Creatine · 5 g monohydrate", habit?.creatineDone == true),
      Triple("steps", "Steps · 7,000–10,000 light walk", habit?.stepsDone == true),
      Triple("sleep", "Sleep · 7.5–9 hours", habit?.sleepDone == true),
    )

    items.forEach { (key, label, checked) ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onToggleHabit(key) }
          .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        NotionCheckbox(
          checked = checked,
          onCheckedChange = { onToggleHabit(key) },
          contentDescription = label,
        )
        Spacer(modifier = Modifier.width(6.dp))
        NotionStrikeText(
          text = label,
          struck = checked,
          style = MaterialTheme.typography.bodyMedium,
          activeColor = colors.inkPrimary,
          struckColor = colors.inkMuted,
          maxLines = 1,
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    HorizontalDivider(color = colors.divider)
    Spacer(modifier = Modifier.height(12.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Today's bodyweight", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
        Text("Track weekly trend (${weightUnit.label})", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
      }
      Box(
        modifier = Modifier
          .width(86.dp)
          .height(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(colors.surfaceElevated)
          .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (bwInput.isEmpty()) {
          Text("79.0", style = IronSetTextStyles.TabularInput, color = colors.inkMuted)
        }
        BasicTextField(
          value = bwInput,
          onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() || it == '.' }.take(5)
            bwInput = filtered
            val kg = filtered.toDoubleOrNull()?.let { WorkoutLogic.displayToKg(it, weightUnit) }
            onUpdateBodyweight(kg)
          },
          singleLine = true,
          textStyle = IronSetTextStyles.TabularInput.copy(color = colors.inkPrimary, textAlign = TextAlign.Center),
          cursorBrush = SolidColor(colors.primary),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun ConsistencyCard(
  streakDays: Int,
  totalWorkouts: Int,
  loggedDatesIso: Set<String>,
) {
  val colors = IronSetThemeTokens.colors
  val today = remember { LocalDate.now() }
  // 8-week (56-day) activity grid ending today
  val dates = remember(today) {
    (55 downTo 0).map { today.minusDays(it.toLong()) }
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .padding(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text("Consistency", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
        Text("Last 8 weeks", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(horizontalAlignment = Alignment.End) {
          Text("$streakDays", style = IronSetTextStyles.TabularTimer, color = colors.accent)
          Text("streak", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
        }
        Column(horizontalAlignment = Alignment.End) {
          Text("$totalWorkouts", style = IronSetTextStyles.TabularTimer, color = colors.inkPrimary)
          Text("sessions", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 8 columns x 7 rows GitHub-style monochrome/emerald grid
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      for (week in 0 until 8) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          for (day in 0 until 7) {
            val d = dates[week * 7 + day]
            val isLogged = d.toString() in loggedDatesIso
            val isToday = d == today
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                  when {
                    isLogged -> colors.accent
                    else -> colors.surfaceElevated
                  },
                )
                .then(
                  if (isToday && !isLogged) {
                    Modifier.border(1.dp, colors.primary.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                  } else {
                    Modifier
                  },
                ),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StrengthChartCard(
  exerciseNames: List<String>,
  selectedExercise: String?,
  history: List<ExerciseProgressLogEntity>,
  weightUnit: WeightUnit,
  onSelectExercise: (String) -> Unit,
) {
  val colors = IronSetThemeTokens.colors

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .padding(16.dp),
  ) {
    Text("Strength progression", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
    Spacer(modifier = Modifier.height(4.dp))

    if (exerciseNames.isEmpty()) {
      Text(
        text = "Log weights and complete a workout day to chart your top weight and estimated 1RM progression.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkMuted,
        modifier = Modifier.padding(top = 6.dp),
      )
      return@Column
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      items(exerciseNames, key = { it }, contentType = { "exercise_chip" }) { name ->
        val selected = name == selectedExercise
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) colors.primary else colors.surfaceElevated)
            .clickable { onSelectExercise(name) }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        ) {
          Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.onPrimary else colors.inkSecondary,
            maxLines = 1,
          )
        }
      }
    }

    if (history.isNotEmpty()) {
      val latest = history.last()
      val best1Rm = history.maxOf { it.estimated1RmKg }
      Spacer(modifier = Modifier.height(14.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text("Latest top set", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
          Text(
            text = "${WorkoutLogic.formatWeightWithUnit(latest.topWeightKg, weightUnit)} × ${latest.topReps}",
            style = IronSetTextStyles.TabularTimer,
            color = colors.inkPrimary,
          )
        }
        Column(horizontalAlignment = Alignment.End) {
          Text("Est. 1RM peak", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
          Text(
            text = WorkoutLogic.formatWeightWithUnit(best1Rm, weightUnit),
            style = IronSetTextStyles.TabularTimer,
            color = colors.success,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Crisp Minimal Monochrome Chart (cached geometry in Draw phase)
      val values = remember(history, weightUnit) {
        history.map { WorkoutLogic.kgToDisplay(it.topWeightKg, weightUnit).toFloat() }
      }
      val lineColor = colors.primary
      val gridColor = colors.divider
      val dotInner = colors.canvas

      Spacer(
        modifier = Modifier
          .fillMaxWidth()
          .height(110.dp)
          .drawWithCache {
            val padX = 12.dp.toPx()
            val padY = 12.dp.toPx()
            val w = size.width - padX * 2
            val h = size.height - padY * 2
            val gridStrokePx = 1.dp.toPx()
            val lineStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val outerRadius = 4.dp.toPx()
            val innerRadius = 1.8.dp.toPx()

            val minV = values.minOrNull() ?: 0f
            val maxV = values.maxOrNull() ?: 1f
            val span = (maxV - minV).takeIf { it > 0.1f } ?: 1f

            val pts = values.mapIndexed { idx, v ->
              val x = if (values.size == 1) padX + w / 2f else padX + w * (idx.toFloat() / (values.size - 1))
              val y = if (values.size == 1) padY + h / 2f else padY + h * (1f - (v - minV) / span)
              Offset(x, y)
            }

            val path = if (pts.size >= 2) {
              Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                  lineTo(pts[i].x, pts[i].y)
                }
              }
            } else null

            onDrawBehind {
              for (i in 0..2) {
                val gy = padY + (h * i / 2f)
                drawLine(gridColor, Offset(padX, gy), Offset(size.width - padX, gy), strokeWidth = gridStrokePx)
              }
              if (path != null) {
                drawPath(path, color = lineColor, style = lineStroke)
              }
              for (i in pts.indices) {
                val p = pts[i]
                drawCircle(color = lineColor, radius = outerRadius, center = p)
                drawCircle(color = dotInner, radius = innerRadius, center = p)
              }
            }
          },
      )
    }
  }
}

@Composable
private fun MuscleVolumeCard(stats: List<MuscleVolumeStat>) {
  val colors = IronSetThemeTokens.colors
  Column(
    modifier = Modifier
      .fillMaxWidth()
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
      Text("Weekly sets by muscle", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
      Text("10–20 target", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
    }

    stats.forEach { stat ->
      val ratio = if (stat.plannedSets > 0) (stat.completedSets.toFloat() / stat.plannedSets.toFloat()).coerceIn(0f, 1f) else 0f
      val inSweetSpot = stat.completedSets in 10..20
      // Same categorical hue as the body map; full saturation in the sweet spot.
      val groupColor = colors.musclePalette[muscleGroupPaletteIndex(stat.muscleGroup)]
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stat.muscleGroup, style = MaterialTheme.typography.bodySmall, color = colors.inkPrimary)
          Text(
            text = "${stat.completedSets} / ${stat.plannedSets} sets",
            style = IronSetTextStyles.TabularSmall,
            color = if (inSweetSpot) groupColor else colors.inkSecondary,
          )
        }
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(colors.surfaceElevated),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(ratio)
              .height(4.dp)
              .clip(CircleShape)
              .background(if (inSweetSpot) groupColor else groupColor.copy(alpha = 0.55f)),
          )
        }
      }
    }
  }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProgressScreenPreview() {
  val today = LocalDate.now()
  IronSetTheme(themeMode = AppThemeMode.DARK) {
    ProgressScreenContent(
      uiState = ProgressUiState(
        todayHabit = DailyHabitEntity(1, 1, today.toString(), proteinDone = true, creatineDone = true, stepsDone = false, sleepDone = true, bodyweightKg = 79.0),
        workoutLogs = listOf(
          WorkoutLogEntity(1, 1, today.toString(), "Thursday", "Push B · Shoulders, Chest & Triceps", 6, 17, 4280.0),
          WorkoutLogEntity(2, 1, today.minusDays(1).toString(), "Wednesday", "Legs A · Quads, Posterior & Abs", 6, 19, 6840.0),
        ),
        loggedDatesIso = setOf(
          today.toString(),
          today.minusDays(1).toString(),
          today.minusDays(2).toString(),
          today.minusDays(3).toString(),
          today.minusDays(5).toString(),
          today.minusDays(8).toString(),
          today.minusDays(9).toString(),
        ),
        currentStreakDays = 4,
        exerciseNames = listOf("Incline Dumbbell Press (30°)", "Romanian Deadlift (RDL)", "Cable Lateral Raise"),
        selectedExerciseName = "Incline Dumbbell Press (30°)",
        selectedExerciseHistory = listOf(
          ExerciseProgressLogEntity(1, 1, "Incline Dumbbell Press (30°)", "Chest", "2026-11-26", 22.0, 8, 28.0, 3, false, 1L),
          ExerciseProgressLogEntity(2, 1, "Incline Dumbbell Press (30°)", "Chest", "2026-12-03", 22.0, 10, 29.5, 3, true, 2L),
          ExerciseProgressLogEntity(3, 1, "Incline Dumbbell Press (30°)", "Chest", "2026-12-10", 24.0, 9, 31.0, 3, false, 3L),
          ExerciseProgressLogEntity(4, 1, "Incline Dumbbell Press (30°)", "Chest", "2026-12-17", 25.0, 10, 33.5, 3, true, 4L),
        ),
        muscleVolume = listOf(
          MuscleVolumeStat("Legs", 19, 32),
          MuscleVolumeStat("Back", 14, 17),
          MuscleVolumeStat("Chest", 14, 14),
          MuscleVolumeStat("Shoulders", 11, 17),
          MuscleVolumeStat("Arms", 10, 17),
        ),
      ),
      onNavigateBack = {},
      onToggleHabit = {},
      onUpdateBodyweight = {},
      onSelectExercise = {},
    )
  }
}
