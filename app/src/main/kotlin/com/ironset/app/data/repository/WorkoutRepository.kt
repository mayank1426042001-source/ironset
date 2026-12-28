package com.ironset.app.data.repository

import com.ironset.app.data.local.dao.DateSessionDao
import com.ironset.app.data.local.dao.WorkoutDao
import com.ironset.app.data.local.entity.DateSessionEntity
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.local.entity.ExerciseWithSets
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.domain.util.WeeklyCycleLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

class WorkoutRepository(
  private val workoutDao: WorkoutDao,
  private val dateSessionDao: DateSessionDao? = null,
) {
  private val rolloverMutex = Mutex()

  fun observeDays(userId: Long): Flow<List<DayWithExercises>> =
    workoutDao.observeDaysWithExercises(userId)

  suspend fun getExerciseWithSets(exerciseId: Long): ExerciseWithSets? = withContext(Dispatchers.IO) {
    workoutDao.getExerciseWithSets(exerciseId)
  }

  suspend fun getExercisesWithSetsForDay(dayId: Long): List<ExerciseWithSets> = withContext(Dispatchers.IO) {
    workoutDao.getExercisesWithSetsForDay(dayId)
  }

  suspend fun saveExercise(
    exercise: ExerciseEntity,
    defaultWeightKg: Double? = null,
    initialWarmupSets: Int = 0,
  ): Long = withContext(Dispatchers.IO) {
    workoutDao.saveExerciseWithTargetSets(exercise, defaultWeightKg, initialWarmupSets)
  }

  suspend fun deleteExercise(exerciseId: Long) = withContext(Dispatchers.IO) {
    workoutDao.deleteExerciseAndRecalculate(exerciseId)
  }

  suspend fun updateExerciseImage(exerciseId: Long, imagePath: String?) = withContext(Dispatchers.IO) {
    val existing = workoutDao.getExerciseById(exerciseId) ?: return@withContext
    workoutDao.updateExercise(existing.copy(imagePath = imagePath))
  }

  suspend fun swapExerciseAlternative(exerciseId: Long): Boolean = withContext(Dispatchers.IO) {
    workoutDao.swapExerciseWithAlternative(exerciseId)
  }

  suspend fun updateExerciseRir(exerciseId: Long, rir: Int) = withContext(Dispatchers.IO) {
    workoutDao.updateExerciseRir(exerciseId, rir)
  }

  suspend fun updateExerciseSupersetGroup(exerciseId: Long, groupId: String?) = withContext(Dispatchers.IO) {
    workoutDao.updateExerciseSupersetGroup(exerciseId, groupId)
  }

  suspend fun toggleSetCompleted(
    setId: Long,
    completed: Boolean,
    sessionDateIso: String? = null,
  ): Long? = withContext(Dispatchers.IO) {
    workoutDao.toggleSetCompletion(setId, completed, sessionDateIso)
  }

  suspend fun toggleSetWarmup(setId: Long): String? = withContext(Dispatchers.IO) {
    workoutDao.cycleSetType(setId)
  }

  suspend fun addWarmupSet(exerciseId: Long) = withContext(Dispatchers.IO) {
    workoutDao.addWarmupSet(exerciseId)
  }

  suspend fun toggleExerciseCompleted(
    exerciseId: Long,
    completed: Boolean,
    sessionDateIso: String? = null,
  ): Long? = withContext(Dispatchers.IO) {
    workoutDao.toggleExerciseCompletion(exerciseId, completed, sessionDateIso)
  }

  /** Updates weight/reps and returns the owning dayId (if found) so callers can re-sync session volume/1RM. */
  suspend fun updateSetMetrics(setId: Long, weightKg: Double?, reps: Int?): Long? = withContext(Dispatchers.IO) {
    val existing = workoutDao.getSetById(setId) ?: return@withContext null
    workoutDao.updateSet(existing.copy(weightKg = weightKg, reps = reps))
    workoutDao.getExerciseById(existing.exerciseId)?.dayId
  }

  suspend fun addSet(exerciseId: Long) = withContext(Dispatchers.IO) {
    workoutDao.addSetToExercise(exerciseId)
  }

  suspend fun removeSet(exerciseId: Long, setId: Long) = withContext(Dispatchers.IO) {
    workoutDao.removeSetFromExercise(exerciseId, setId)
  }

  suspend fun reorderExercises(dayId: Long, orderedExerciseIds: List<Long>) = withContext(Dispatchers.IO) {
    workoutDao.reorderExercises(dayId, orderedExerciseIds)
  }

  suspend fun updateDayMeta(dayId: Long, customLabel: String, isRestDay: Boolean) = withContext(Dispatchers.IO) {
    workoutDao.updateDayMeta(dayId, customLabel, isRestDay)
  }

  suspend fun copyDayExercises(sourceDayId: Long, targetDayId: Long) = withContext(Dispatchers.IO) {
    workoutDao.copyDayExercises(sourceDayId, targetDayId)
  }

  suspend fun shiftSplitForMissedDay(userId: Long, missedDayIndex: Int) = withContext(Dispatchers.IO) {
    workoutDao.shiftSplitForMissedDay(userId, missedDayIndex)
  }

  suspend fun resetDayForNextWeek(dayId: Long) = withContext(Dispatchers.IO) {
    workoutDao.resetDayForNextWeek(dayId)
  }

  suspend fun isDayCompleted(dayId: Long): Boolean = withContext(Dispatchers.IO) {
    workoutDao.getDayById(dayId)?.isCompleted == true
  }

  suspend fun getDayIdForExercise(exerciseId: Long): Long? = withContext(Dispatchers.IO) {
    workoutDao.getExerciseById(exerciseId)?.dayId
  }

  suspend fun getDayIdForSet(setId: Long): Long? = withContext(Dispatchers.IO) {
    val set = workoutDao.getSetById(setId) ?: return@withContext null
    workoutDao.getExerciseById(set.exerciseId)?.dayId
  }

  /**
   * If a rolling-schedule shift (e.g., turning Sunday Rest into a Workout Day) caused a slot
   * that was already trained earlier this week (e.g., Monday) to be reused on [targetDate],
   * safely archives the earlier date's session first and promotes weights -> lastWeightKg/lastReps
   * with fresh checkmarks before mutating [targetDate].
   */
  suspend fun prepareSlotForDateIfReused(
    userId: Long,
    dayId: Long,
    targetDate: LocalDate,
    progressRepository: ProgressRepository,
  ) = withContext(Dispatchers.IO) {
    val day = workoutDao.getDayById(dayId) ?: return@withContext
    val stampedIso = day.sessionDateIso ?: return@withContext
    val targetIso = targetDate.toString()
    if (stampedIso == targetIso) return@withContext

    val priorDate = runCatching { LocalDate.parse(stampedIso) }.getOrNull()
    if (priorDate != null) {
      progressRepository.archiveDaySession(userId, dayId, priorDate)
      saveDateSnapshotFromDay(userId, dayId, priorDate)
    }
    workoutDao.resetDayForNextWeek(dayId)
  }

  /**
   * Automatic Monday–Sunday ISO weekly rollover engine.
   *
   * Detects when the calendar has crossed into a new ISO week (or when upgrading from an older
   * build with stale checkmarks from last week):
   * 1. Archives every unarchived completed or partial workout from the previous week into
   *    `workout_logs` + `exercise_progress_logs` using its inferred historical date.
   * 2. Atomically promotes completed working sets' (weightKg, reps) into (lastWeightKg, lastReps)
   *    and resets all completion flags across all 7 days (including warm-ups) for the new week.
   * 3. Updates `activeWeekStartIso` in [sessionManager].
   *
   * Returns `true` if a rollover was actually performed (caller should refresh widget & sync cloud).
   */
  suspend fun ensureCurrentWeekFresh(
    userId: Long,
    sessionManager: SessionManager,
    progressRepository: ProgressRepository,
    today: LocalDate = LocalDate.now(),
  ): Boolean = withContext(Dispatchers.IO) {
    rolloverMutex.withLock {
      val days = workoutDao.getDaysWithExercisesForUser(userId)
      if (days.isEmpty()) return@withLock false

      val storedWeekStart = sessionManager.activeWeekStartIso.first()
      val currentWeekIso = WeeklyCycleLogic.weekStartIso(today)

      val needsRollover = WeeklyCycleLogic.needsWeeklyRollover(
        storedWeekStartIso = storedWeekStart,
        today = today,
        days = days,
      )

      if (!needsRollover) {
        if (storedWeekStart != currentWeekIso) {
          sessionManager.setActiveWeekStartIso(currentWeekIso)
        }
        return@withLock false
      }

      // 1. Archive any completed/partial workouts from the previous week before clearing checkmarks
      val rollingSchedule = sessionManager.rollingSchedule.first()
      val restSlotIndices = days.filter { it.day.isRestDay }.map { it.day.dayIndex }.toSet()
      for (dayItem in days) {
        val hasProgress = dayItem.day.isCompleted ||
          dayItem.exercises.any { ex -> ex.exercise.isCompleted || ex.completedSetsCount > 0 }
        if (!hasProgress) continue

        val historicalDate = WeeklyCycleLogic.inferPreviousWeekDateForDay(
          day = dayItem.day,
          storedWeekStartIso = storedWeekStart,
          today = today,
          restSlotIndices = restSlotIndices,
          rollingSchedule = rollingSchedule,
        )
        if (!progressRepository.hasWorkoutLogForDate(userId, historicalDate.toString())) {
          progressRepository.archiveDaySession(userId, dayItem.day.id, historicalDate)
        }
        saveDateSnapshotFromDayItem(userId, dayItem, historicalDate)
      }

      // 2. Atomically promote weights -> previous-session history & reset all checkmarks
      workoutDao.rolloverAllDaysForNewWeek(userId)

      // 3. Record the new active ISO week start
      sessionManager.setActiveWeekStartIso(currentWeekIso)
      true
    }
  }

  private suspend fun saveDateSnapshotFromDay(userId: Long, dayId: Long, date: LocalDate) {
    val dao = dateSessionDao ?: return
    val dayItem = workoutDao.getDaysWithExercisesForUser(userId).firstOrNull { it.day.id == dayId } ?: return
    saveDateSnapshotFromDayItem(userId, dayItem, date, dao)
  }

  private suspend fun saveDateSnapshotFromDayItem(
    userId: Long,
    dayItem: DayWithExercises,
    date: LocalDate,
    dao: DateSessionDao? = dateSessionDao,
  ) {
    val targetDao = dao ?: return
    val dateIso = date.toString()
    val existing = targetDao.getForDate(userId, dateIso)
    val exercises = DateSessionCodec.fromDayWithExercises(dayItem, preserveCompletion = true)
    targetDao.upsert(
      DateSessionEntity(
        id = existing?.id ?: 0L,
        userId = userId,
        dateIso = dateIso,
        customLabel = dayItem.day.customLabel,
        isRestDay = dayItem.day.isRestDay,
        isCompleted = dayItem.day.isCompleted,
        exercisesJson = DateSessionCodec.encodeExercises(exercises),
        updatedAt = System.currentTimeMillis(),
      ),
    )
  }

  suspend fun seedDefaultHypertrophySplit(
    userId: Long,
    replaceExisting: Boolean = false,
  ) = withContext(Dispatchers.IO) {
    val days = workoutDao.getDaysForUser(userId).sortedBy { it.dayIndex }
    if (days.size < 7) return@withContext

    for (spec in DefaultHypertrophyProgram.weeklyPlan) {
      val day = days.getOrNull(spec.dayIndex) ?: continue
      val existing = workoutDao.getExercisesForDay(day.id)
      if (replaceExisting && existing.isNotEmpty()) {
        existing.forEach { workoutDao.deleteExerciseById(it.id) }
      }

      if (replaceExisting || existing.isEmpty()) {
        workoutDao.updateDayMeta(day.id, spec.customLabel, spec.isRestDay)
        if (!spec.isRestDay) {
          for (ex in spec.exercises) {
            workoutDao.saveExerciseWithTargetSets(
              exercise = ExerciseEntity(
                dayId = day.id,
                name = ex.name,
                muscleGroup = ex.muscleGroup,
                targetSets = ex.targetSets,
                targetReps = ex.targetReps,
                restSeconds = ex.restSeconds,
                imagePath = ex.assetImageUri,
                videoUrl = ex.videoUrl,
                notes = ex.notes,
                repRangeMin = ex.repRangeMin,
                repRangeMax = ex.repRangeMax,
                altName = ex.altName,
                altVideoUrl = ex.altVideoUrl,
                targetRir = ex.targetRir,
              ),
              defaultWeightKg = null,
              initialWarmupSets = ex.warmupSets,
            )
          }
        }
      }
    }
  }
}
