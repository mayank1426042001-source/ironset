package com.ironset.app.ui.editor

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ironset.app.data.cloud.CloudSyncManager
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.data.repository.DateSessionRepository
import com.ironset.app.data.repository.LibraryExercise
import com.ironset.app.data.repository.WorkoutRepository
import com.ironset.app.data.util.ImageStorageHelper
import com.ironset.app.domain.model.MuscleGroup
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.domain.util.YouTubeUrlParser
import com.ironset.app.widget.IronSetTodayWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ExerciseEditorUiState(
  val isEditMode: Boolean = false,
  val isLoading: Boolean = false,
  val isSaving: Boolean = false,
  val dayId: Long = 0L,
  val dayLabel: String = "",
  val exerciseId: Long = 0L,
  val sortOrder: Int = 0,
  val isCompleted: Boolean = false,
  val name: String = "",
  val muscleGroup: MuscleGroup = MuscleGroup.SHOULDERS,
  val targetSets: Int = 4,
  val targetReps: Int = 12,
  val repRangeMin: Int = 8,
  val repRangeMax: Int = 12,
  val targetRir: Int = 1,
  val restSeconds: Int = 60,
  val defaultWeightInput: String = "",
  val imagePath: String? = null,
  val videoUrl: String = "",
  val altName: String = "",
  val altVideoUrl: String = "",
  val notes: String = "",
  val supersetGroupId: String? = null,
  val errorMessage: String? = null,
) {
  val youtubeThumbnailUrl: String? get() = YouTubeUrlParser.thumbnailUrl(videoUrl)
}

class ExerciseEditorViewModel(
  private val appContext: Context,
  private val userId: Long,
  private val dayId: Long,
  private val dayLabel: String,
  private val exerciseId: Long?,
  private val targetDateIso: String?,
  private val weightUnit: WeightUnit,
  private val workoutRepository: WorkoutRepository,
  private val dateSessionRepository: DateSessionRepository,
  private val sessionManager: SessionManager,
  private val cloudSyncManager: CloudSyncManager,
  private val imageStorageHelper: ImageStorageHelper,
) : ViewModel() {

  private val _uiState = MutableStateFlow(
    ExerciseEditorUiState(
      isEditMode = exerciseId != null,
      isLoading = exerciseId != null,
      dayId = dayId,
      dayLabel = dayLabel,
      exerciseId = exerciseId ?: 0L,
    ),
  )
  val uiState: StateFlow<ExerciseEditorUiState> = _uiState.asStateFlow()

  init {
    if (exerciseId != null) {
      loadExisting(exerciseId)
    }
  }

  private fun loadExisting(id: Long) {
    viewModelScope.launch {
      val existing = if (targetDateIso != null && id < 0L) {
        val date = runCatching { LocalDate.parse(targetDateIso) }.getOrNull()
        val rolling = sessionManager.rollingSchedule.first()
        date?.let { dateSessionRepository.getExerciseForDate(userId, it, id, rolling) }
      } else {
        workoutRepository.getExerciseWithSets(id)
      }
      if (existing != null) {
        val ex = existing.exercise
        val firstWeight = existing.workingSets.firstOrNull { it.weightKg != null }?.weightKg
          ?: existing.sortedSets.firstOrNull { it.weightKg != null }?.weightKg
        val weightText = firstWeight?.let {
          WorkoutLogic.formatNumber(WorkoutLogic.kgToDisplay(it, weightUnit))
        }.orEmpty()
        _uiState.update {
          it.copy(
            isLoading = false,
            exerciseId = ex.id,
            dayId = ex.dayId,
            sortOrder = ex.sortOrder,
            isCompleted = ex.isCompleted,
            name = ex.name,
            muscleGroup = MuscleGroup.fromLabel(ex.muscleGroup),
            targetSets = ex.targetSets,
            targetReps = ex.targetReps,
            repRangeMin = ex.repRangeMin,
            repRangeMax = ex.repRangeMax,
            targetRir = ex.targetRir,
            restSeconds = ex.restSeconds,
            defaultWeightInput = weightText,
            imagePath = ex.imagePath,
            videoUrl = ex.videoUrl.orEmpty(),
            altName = ex.altName.orEmpty(),
            altVideoUrl = ex.altVideoUrl.orEmpty(),
            notes = ex.notes.orEmpty(),
            supersetGroupId = ex.supersetGroupId,
          )
        }
      } else {
        _uiState.update { it.copy(isLoading = false) }
      }
    }
  }

  fun onNameChange(value: String) = _uiState.update { it.copy(name = value, errorMessage = null) }
  fun onMuscleGroupChange(group: MuscleGroup) = _uiState.update { it.copy(muscleGroup = group) }
  fun onSetsChange(value: Int) = _uiState.update { it.copy(targetSets = value.coerceIn(1, 20)) }
  fun onRepsChange(value: Int) {
    val clamped = value.coerceIn(1, 100)
    _uiState.update { state ->
      val newMax = maxOf(clamped, state.repRangeMax)
      val newMin = minOf(clamped, state.repRangeMin)
      state.copy(
        targetReps = clamped,
        repRangeMin = if (!state.isEditMode) (clamped - 2).coerceAtLeast(1) else newMin,
        repRangeMax = if (!state.isEditMode) (clamped + 2).coerceAtLeast(clamped) else newMax,
      )
    }
  }
  fun onTargetRirChange(value: Int) = _uiState.update { it.copy(targetRir = value.coerceIn(0, 3)) }
  fun onRestSecondsChange(value: Int) = _uiState.update { it.copy(restSeconds = value.coerceIn(0, 600)) }
  fun onDefaultWeightChange(value: String) {
    val clean = value.filter { it.isDigit() || it == '.' }.take(6)
    _uiState.update { it.copy(defaultWeightInput = clean) }
  }
  fun onVideoUrlChange(value: String) = _uiState.update { it.copy(videoUrl = value) }
  fun onAltNameChange(value: String) = _uiState.update { it.copy(altName = value) }
  fun onAltVideoUrlChange(value: String) = _uiState.update { it.copy(altVideoUrl = value) }
  fun onNotesChange(value: String) = _uiState.update { it.copy(notes = value) }

  fun applyLibraryExercise(item: LibraryExercise) {
    _uiState.update { state ->
      state.copy(
        name = item.name,
        muscleGroup = item.muscleGroup,
        targetSets = item.defaultSets,
        targetReps = item.repRangeMax,
        repRangeMin = item.repRangeMin,
        repRangeMax = item.repRangeMax,
        targetRir = item.targetRir,
        restSeconds = item.restSeconds,
        imagePath = item.imagePath ?: state.imagePath,
        videoUrl = item.videoUrl ?: state.videoUrl,
        altName = item.altName.orEmpty(),
        altVideoUrl = item.altVideoUrl.orEmpty(),
        notes = item.notes ?: state.notes,
        errorMessage = null,
      )
    }
  }

  fun onImagePicked(uri: Uri) {
    viewModelScope.launch {
      val savedPath = imageStorageHelper.persistImage(uri)
      if (savedPath != null) {
        _uiState.update { it.copy(imagePath = savedPath) }
      }
    }
  }

  fun onRemoveImage() {
    _uiState.update { it.copy(imagePath = null) }
  }

  fun save(onSaved: () -> Unit) {
    val state = _uiState.value
    if (state.isSaving) return
    val cleanName = state.name.trim()
    if (cleanName.isBlank()) {
      _uiState.update { it.copy(errorMessage = "Enter an exercise name (e.g., Lateral Raise).") }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null) }
      val normalizedVideo = YouTubeUrlParser.normalizeUrl(state.videoUrl)
      val normalizedAltVideo = YouTubeUrlParser.normalizeUrl(state.altVideoUrl)
      val weightKg = state.defaultWeightInput.toDoubleOrNull()?.let {
        WorkoutLogic.displayToKg(it, weightUnit)
      }
      val entity = ExerciseEntity(
        id = state.exerciseId,
        dayId = state.dayId,
        name = cleanName,
        muscleGroup = state.muscleGroup.label,
        targetSets = state.targetSets,
        targetReps = state.targetReps,
        restSeconds = state.restSeconds,
        imagePath = state.imagePath,
        videoUrl = normalizedVideo,
        notes = state.notes.trim().ifBlank { null },
        sortOrder = state.sortOrder,
        isCompleted = state.isCompleted,
        repRangeMin = state.repRangeMin.coerceAtLeast(1),
        repRangeMax = maxOf(state.repRangeMin.coerceAtLeast(1), state.repRangeMax),
        altName = state.altName.trim().ifBlank { null },
        altVideoUrl = normalizedAltVideo,
        targetRir = state.targetRir.coerceIn(0, 3),
        supersetGroupId = state.supersetGroupId,
      )
      if (targetDateIso != null && (dayId < 0L || entity.id < 0L)) {
        val date = runCatching { LocalDate.parse(targetDateIso) }.getOrNull()
        if (date != null) {
          val rolling = sessionManager.rollingSchedule.first()
          dateSessionRepository.saveExercise(userId, date, entity, weightKg, rolling)
        }
      } else {
        workoutRepository.saveExercise(entity, defaultWeightKg = weightKg)
        targetDateIso?.let { iso ->
          runCatching { LocalDate.parse(iso) }.getOrNull()?.let { d ->
            dateSessionRepository.snapshotLiveDayForDate(userId, dayId, d)
          }
        }
      }
      IronSetTodayWidgetProvider.requestUpdate(appContext)
      cloudSyncManager.markDirtyAndSchedulePush(userId)
      _uiState.update { it.copy(isSaving = false) }
      onSaved()
    }
  }

  fun delete(onDeleted: () -> Unit) {
    val id = _uiState.value.exerciseId
    if (id == 0L) return
    viewModelScope.launch {
      if (targetDateIso != null && id < 0L) {
        val date = runCatching { LocalDate.parse(targetDateIso) }.getOrNull()
        if (date != null) {
          val rolling = sessionManager.rollingSchedule.first()
          dateSessionRepository.deleteExercise(userId, date, id, rolling)
        }
      } else {
        workoutRepository.deleteExercise(id)
        targetDateIso?.let { iso ->
          runCatching { LocalDate.parse(iso) }.getOrNull()?.let { d ->
            dateSessionRepository.snapshotLiveDayForDate(userId, dayId, d)
          }
        }
      }
      IronSetTodayWidgetProvider.requestUpdate(appContext)
      cloudSyncManager.markDirtyAndSchedulePush(userId)
      onDeleted()
    }
  }

  class Factory(
    private val appContext: Context,
    private val userId: Long,
    private val dayId: Long,
    private val dayLabel: String,
    private val exerciseId: Long?,
    private val targetDateIso: String? = null,
    private val weightUnit: WeightUnit,
    private val workoutRepository: WorkoutRepository,
    private val dateSessionRepository: DateSessionRepository,
    private val sessionManager: SessionManager,
    private val cloudSyncManager: CloudSyncManager,
    private val imageStorageHelper: ImageStorageHelper,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      ExerciseEditorViewModel(
        appContext = appContext,
        userId = userId,
        dayId = dayId,
        dayLabel = dayLabel,
        exerciseId = exerciseId,
        targetDateIso = targetDateIso,
        weightUnit = weightUnit,
        workoutRepository = workoutRepository,
        dateSessionRepository = dateSessionRepository,
        sessionManager = sessionManager,
        cloudSyncManager = cloudSyncManager,
        imageStorageHelper = imageStorageHelper,
      ) as T
  }
}
