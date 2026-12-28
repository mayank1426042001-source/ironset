package com.ironset.app.ui.progress

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ironset.app.data.cloud.CloudSyncManager
import com.ironset.app.data.local.entity.BodyMeasurementEntity
import com.ironset.app.data.local.entity.DailyHabitEntity
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.ExerciseProgressLogEntity
import com.ironset.app.data.local.entity.ProgressPhotoEntity
import com.ironset.app.data.local.entity.WorkoutLogEntity
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.data.repository.BodyMetricsRepository
import com.ironset.app.data.repository.ProgressRepository
import com.ironset.app.data.repository.WorkoutRepository
import com.ironset.app.data.util.ImageStorageHelper
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.PersonalRecordLogic
import com.ironset.app.domain.util.PersonalRecordSummary
import com.ironset.app.domain.util.WorkoutLogic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class MuscleVolumeStat(
  val muscleGroup: String,
  val completedSets: Int,
  val plannedSets: Int,
)

data class ProgressUiState(
  val todayDate: LocalDate = LocalDate.now(),
  val todayHabit: DailyHabitEntity? = null,
  val recentBodyweights: List<Pair<String, Double>> = emptyList(),
  val workoutLogs: List<WorkoutLogEntity> = emptyList(),
  val loggedDatesIso: Set<String> = emptySet(),
  val currentStreakDays: Int = 0,
  val exerciseNames: List<String> = emptyList(),
  val selectedExerciseName: String? = null,
  val selectedExerciseHistory: List<ExerciseProgressLogEntity> = emptyList(),
  val personalRecords: List<PersonalRecordSummary> = emptyList(),
  val muscleVolume: List<MuscleVolumeStat> = emptyList(),
  val bodyMeasurements: List<BodyMeasurementEntity> = emptyList(),
  val progressPhotos: List<ProgressPhotoEntity> = emptyList(),
  val weightUnit: WeightUnit = WeightUnit.KG,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModel(
  private val userId: Long,
  private val progressRepository: ProgressRepository,
  private val workoutRepository: WorkoutRepository,
  private val bodyMetricsRepository: BodyMetricsRepository,
  private val imageStorageHelper: ImageStorageHelper,
  private val sessionManager: SessionManager,
  private val cloudSyncManager: CloudSyncManager,
) : ViewModel() {

  private val todayDateFlow = MutableStateFlow(LocalDate.now())
  private val selectedExerciseFlow = MutableStateFlow<String?>(null)

  private val todayHabitFlow = todayDateFlow.flatMapLatest { date ->
    progressRepository.observeTodayHabit(userId, date.toString())
  }

  private val habitsFlow = combine(
    todayDateFlow,
    todayHabitFlow,
    progressRepository.observeAllHabits(userId),
  ) { today, todayHabit, all -> Triple(today, todayHabit, all) }

  private val logsFlow = combine(
    progressRepository.observeWorkoutLogs(userId),
    progressRepository.observeExerciseProgress(userId),
    selectedExerciseFlow,
  ) { wLogs, exLogs, sel -> Triple(wLogs, exLogs, sel) }

  private val bodyFlow = combine(
    bodyMetricsRepository.observeMeasurements(userId),
    bodyMetricsRepository.observePhotos(userId),
  ) { measurements, photos -> measurements to photos }

  val uiState: StateFlow<ProgressUiState> = combine(
    habitsFlow,
    logsFlow,
    workoutRepository.observeDays(userId),
    bodyFlow,
    sessionManager.weightUnit,
  ) { (today, todayHabit, allHabits), (workoutLogs, exLogs, selectedName), days, (measurements, photos), unit ->
    val loggedDates = workoutLogs.map { it.dateIso }.toSet()
    val streak = WorkoutLogic.computeCurrentStreakDays(loggedDates, today)

    val byExercise = exLogs.groupBy { it.exerciseName }
    val exerciseNames = byExercise.keys.sorted()
    val activeExercise = selectedName?.takeIf { it in byExercise } ?: exerciseNames.firstOrNull()
    val series = activeExercise?.let { byExercise[it].orEmpty().sortedBy { log -> log.loggedAt } }.orEmpty()
    val prWall = PersonalRecordLogic.buildTrophyWall(exLogs)

    val muscleStats = computeMuscleVolume(days)
    val bwHistory = allHabits
      .filter { it.bodyweightKg != null && it.bodyweightKg > 0.0 }
      .take(14)
      .reversed()
      .map { it.dateIso to (it.bodyweightKg ?: 0.0) }

    ProgressUiState(
      todayDate = today,
      todayHabit = todayHabit,
      recentBodyweights = bwHistory,
      workoutLogs = workoutLogs,
      loggedDatesIso = loggedDates,
      currentStreakDays = streak,
      exerciseNames = exerciseNames,
      selectedExerciseName = activeExercise,
      selectedExerciseHistory = series,
      personalRecords = prWall,
      muscleVolume = muscleStats,
      bodyMeasurements = measurements,
      progressPhotos = photos,
      weightUnit = unit,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = ProgressUiState(),
  )

  fun refreshToday() {
    val now = LocalDate.now()
    if (todayDateFlow.value != now) {
      todayDateFlow.value = now
    }
  }

  fun selectExercise(name: String) {
    selectedExerciseFlow.value = name
  }

  fun toggleHabit(field: String) {
    val todayIso = LocalDate.now().also { todayDateFlow.value = it }.toString()
    viewModelScope.launch {
      progressRepository.toggleHabit(userId, field, todayIso)
      cloudSyncManager.markDirtyAndSchedulePush(userId)
    }
  }

  fun updateBodyweight(weightKg: Double?) {
    val todayIso = LocalDate.now().also { todayDateFlow.value = it }.toString()
    viewModelScope.launch {
      progressRepository.updateBodyweight(userId, weightKg, todayIso)
      cloudSyncManager.markDirtyAndSchedulePush(userId)
    }
  }

  fun saveBodyMeasurement(
    weightKg: Double?,
    chestCm: Double?,
    waistCm: Double?,
    armsCm: Double?,
    thighsCm: Double?,
    shouldersCm: Double?,
    hipsCm: Double?,
    notes: String?,
  ) {
    val todayIso = LocalDate.now().also { todayDateFlow.value = it }.toString()
    viewModelScope.launch {
      bodyMetricsRepository.saveMeasurement(
        userId = userId,
        dateIso = todayIso,
        weightKg = weightKg,
        chestCm = chestCm,
        waistCm = waistCm,
        armsCm = armsCm,
        thighsCm = thighsCm,
        shouldersCm = shouldersCm,
        hipsCm = hipsCm,
        notes = notes,
      )
      if (weightKg != null && weightKg > 0.0) {
        progressRepository.updateBodyweight(userId, weightKg, todayIso)
      }
      cloudSyncManager.markDirtyAndSchedulePush(userId)
    }
  }

  fun addProgressPhoto(uri: Uri, poseTag: String) {
    val todayIso = LocalDate.now().also { todayDateFlow.value = it }.toString()
    val currentBw = uiState.value.todayHabit?.bodyweightKg
      ?: uiState.value.bodyMeasurements.firstOrNull()?.weightKg
    viewModelScope.launch {
      val path = imageStorageHelper.persistImage(uri) ?: return@launch
      bodyMetricsRepository.addProgressPhoto(
        userId = userId,
        imagePath = path,
        poseTag = poseTag,
        weightKg = currentBw,
        dateIso = todayIso,
      )
      cloudSyncManager.markDirtyAndSchedulePush(userId)
    }
  }

  fun deleteProgressPhoto(id: Long) {
    viewModelScope.launch {
      bodyMetricsRepository.deleteProgressPhoto(id)
      cloudSyncManager.markDirtyAndSchedulePush(userId)
    }
  }

  private fun computeMuscleVolume(days: List<DayWithExercises>): List<MuscleVolumeStat> {
    val planned = mutableMapOf<String, Int>()
    val completed = mutableMapOf<String, Int>()
    for (d in days) {
      if (d.day.isRestDay) continue
      for (ex in d.exercises) {
        val group = ex.exercise.muscleGroup
        planned[group] = (planned[group] ?: 0) + ex.workingSets.size.coerceAtLeast(ex.exercise.targetSets)
        completed[group] = (completed[group] ?: 0) + ex.completedSetsCount
      }
    }
    return planned.keys
      .sortedByDescending { planned[it] ?: 0 }
      .map { g -> MuscleVolumeStat(g, completed[g] ?: 0, planned[g] ?: 0) }
  }

  class Factory(
    private val userId: Long,
    private val progressRepository: ProgressRepository,
    private val workoutRepository: WorkoutRepository,
    private val bodyMetricsRepository: BodyMetricsRepository,
    private val imageStorageHelper: ImageStorageHelper,
    private val sessionManager: SessionManager,
    private val cloudSyncManager: CloudSyncManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      ProgressViewModel(
        userId = userId,
        progressRepository = progressRepository,
        workoutRepository = workoutRepository,
        bodyMetricsRepository = bodyMetricsRepository,
        imageStorageHelper = imageStorageHelper,
        sessionManager = sessionManager,
        cloudSyncManager = cloudSyncManager,
      ) as T
  }
}
