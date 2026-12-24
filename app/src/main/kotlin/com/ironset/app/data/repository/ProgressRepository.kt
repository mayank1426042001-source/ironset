package com.ironset.app.data.repository

import androidx.room.withTransaction
import com.ironset.app.data.backup.BackupExercise
import com.ironset.app.data.local.IronSetDatabase
import com.ironset.app.data.local.dao.ProgressDao
import com.ironset.app.data.local.dao.WorkoutDao
import com.ironset.app.data.local.entity.DailyHabitEntity
import com.ironset.app.data.local.entity.ExerciseProgressLogEntity
import com.ironset.app.data.local.entity.WorkoutLogEntity
import com.ironset.app.domain.util.WorkoutLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

class ProgressRepository(
  private val database: IronSetDatabase,
  private val progressDao: ProgressDao,
  private val workoutDao: WorkoutDao,
) {
  fun observeWorkoutLogs(userId: Long): Flow<List<WorkoutLogEntity>> =
    progressDao.observeWorkoutLogs(userId)

  fun observeExerciseProgress(userId: Long): Flow<List<ExerciseProgressLogEntity>> =
    progressDao.observeExerciseProgress(userId)

  fun observeWorkoutLogByDate(userId: Long, dateIso: String): Flow<WorkoutLogEntity?> =
    progressDao.observeWorkoutLogByDate(userId, dateIso)

  fun observeExerciseProgressByDate(userId: Long, dateIso: String): Flow<List<ExerciseProgressLogEntity>> =
    progressDao.observeExerciseProgressByDate(userId, dateIso)

  fun observeTodayHabit(userId: Long, dateIso: String = LocalDate.now().toString()): Flow<DailyHabitEntity?> =
    progressDao.observeDailyHabit(userId, dateIso)

  fun observeAllHabits(userId: Long): Flow<List<DailyHabitEntity>> =
    progressDao.observeAllDailyHabits(userId)

  suspend fun toggleHabit(
    userId: Long,
    field: String,
    dateIso: String = LocalDate.now().toString(),
  ) = withContext(Dispatchers.IO) {
    val existing = progressDao.getDailyHabit(userId, dateIso) ?: DailyHabitEntity(
      userId = userId,
      dateIso = dateIso,
    )
    val updated = when (field) {
      "protein" -> existing.copy(proteinDone = !existing.proteinDone)
      "creatine" -> existing.copy(creatineDone = !existing.creatineDone)
      "steps" -> existing.copy(stepsDone = !existing.stepsDone)
      "sleep" -> existing.copy(sleepDone = !existing.sleepDone)
      else -> existing
    }
    progressDao.upsertDailyHabit(updated)
  }

  suspend fun updateBodyweight(
    userId: Long,
    weightKg: Double?,
    dateIso: String = LocalDate.now().toString(),
  ) = withContext(Dispatchers.IO) {
    val existing = progressDao.getDailyHabit(userId, dateIso) ?: DailyHabitEntity(
      userId = userId,
      dateIso = dateIso,
    )
    progressDao.upsertDailyHabit(existing.copy(bodyweightKg = weightKg))
  }

  /**
   * Keeps persistent Workout History + per-exercise strength progression logs 100% in sync with
   * the user's actual completed exercises/sets for [date]:
   * - Partial workouts (>= 1 completed working set or exercise) are logged immediately so nothing
   *   is lost if a session stops early or the week rolls over.
   * - If the user unchecks every set/exercise back to 0 on [date], any log for [date] is removed
   *   so calendar dots, streaks, and 1RM history stay completely truthful.
   * - Always records the calendar [date]'s actual weekday name (even when shifted by Rolling Schedule)
   *   and deduplicates by (userId, dateIso).
   */
  suspend fun syncDaySessionLog(
    userId: Long,
    dayId: Long,
    date: LocalDate = LocalDate.now(),
    preserveExistingIfEmpty: Boolean = false,
  ) = withContext(Dispatchers.IO) {
    val day = workoutDao.getDayById(dayId) ?: return@withContext
    val exercises = workoutDao.getExercisesWithSetsForDay(dayId)
    val dateIso = date.toString()
    val calendarDayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

    val completedExercises = exercises.count { it.exercise.isCompleted }
    val workingSetsDone = exercises.sumOf { it.completedSetsCount }

    database.withTransaction {
      if (completedExercises == 0 && workingSetsDone == 0) {
        if (!preserveExistingIfEmpty) {
          progressDao.deleteWorkoutLogsByDate(userId, dateIso)
          progressDao.deleteExerciseProgressByDate(userId, dateIso)
        }
        return@withTransaction
      }

      val totalVolume = exercises.sumOf { it.totalVolumeKg }
      val now = System.currentTimeMillis()
      val existingLog = progressDao.findWorkoutLogByDate(userId, dateIso)

      // Deduplicate any stale rows for this date before upserting the canonical log
      progressDao.deleteWorkoutLogsByDate(userId, dateIso)
      progressDao.upsertWorkoutLog(
        WorkoutLogEntity(
          id = existingLog?.id ?: 0L,
          userId = userId,
          dateIso = dateIso,
          dayName = calendarDayName,
          splitLabel = day.customLabel.ifBlank { calendarDayName },
          exercisesCompleted = completedExercises,
          workingSetsCompleted = workingSetsDone,
          totalVolumeKg = totalVolume,
          loggedAt = now,
          durationSeconds = existingLog?.durationSeconds ?: 0,
          prsCount = existingLog?.prsCount ?: 0,
        ),
      )

      // Rebuild per-exercise progress rows for this date cleanly (removes unchecked exercises too)
      val existingExByName = progressDao.getExerciseProgressByDate(userId, dateIso).associateBy { it.exerciseName }
      progressDao.deleteExerciseProgressByDate(userId, dateIso)

      for (exItem in exercises) {
        val completedWorking = exItem.workingSets.filter { it.isCompleted }
        if (completedWorking.isEmpty()) continue
        val bestSet = completedWorking.maxByOrNull { (it.weightKg ?: 0.0) * 1000.0 + (it.reps ?: 0) } ?: continue
        val topWeight = bestSet.weightKg ?: 0.0
        val topReps = bestSet.reps ?: exItem.exercise.targetReps
        val est1Rm = WorkoutLogic.estimate1RmKg(topWeight, topReps)
        val hitTop = completedWorking.all { (it.reps ?: 0) >= exItem.exercise.repRangeMax }

        val prev = existingExByName[exItem.exercise.name]
        progressDao.upsertExerciseProgress(
          ExerciseProgressLogEntity(
            id = prev?.id ?: 0L,
            userId = userId,
            exerciseName = exItem.exercise.name,
            muscleGroup = exItem.exercise.muscleGroup,
            dateIso = dateIso,
            topWeightKg = topWeight,
            topReps = topReps,
            estimated1RmKg = est1Rm,
            workingSetsCount = completedWorking.size,
            hitTopRepRange = hitTop,
            loggedAt = now,
          ),
        )
      }
    }
  }

  /**
   * Archives a session without erasing existing logs if called on an empty day (used during
   * weekly rollover & manual "Reset week" safety archival).
   */
  suspend fun archiveDaySession(userId: Long, dayId: Long, date: LocalDate = LocalDate.now()) {
    syncDaySessionLog(userId = userId, dayId = dayId, date = date, preserveExistingIfEmpty = true)
  }

  suspend fun hasWorkoutLogForDate(userId: Long, dateIso: String): Boolean = withContext(Dispatchers.IO) {
    progressDao.findWorkoutLogByDate(userId, dateIso) != null
  }

  suspend fun getExerciseProgressOnce(userId: Long): List<ExerciseProgressLogEntity> = withContext(Dispatchers.IO) {
    progressDao.getExerciseProgress(userId)
  }

  suspend fun recordSessionCompletionMeta(
    userId: Long,
    date: LocalDate,
    splitLabel: String,
    exercisesCompleted: Int,
    workingSetsCompleted: Int,
    totalVolumeKg: Double,
    durationSeconds: Int,
    prsCount: Int,
  ) = withContext(Dispatchers.IO) {
    val dateIso = date.toString()
    val calendarDayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    database.withTransaction {
      val existing = progressDao.findWorkoutLogByDate(userId, dateIso)
      progressDao.deleteWorkoutLogsByDate(userId, dateIso)
      progressDao.upsertWorkoutLog(
        WorkoutLogEntity(
          id = existing?.id ?: 0L,
          userId = userId,
          dateIso = dateIso,
          dayName = calendarDayName,
          splitLabel = existing?.splitLabel?.ifBlank { splitLabel } ?: splitLabel.ifBlank { calendarDayName },
          exercisesCompleted = maxOf(existing?.exercisesCompleted ?: 0, exercisesCompleted),
          workingSetsCompleted = maxOf(existing?.workingSetsCompleted ?: 0, workingSetsCompleted),
          totalVolumeKg = maxOf(existing?.totalVolumeKg ?: 0.0, totalVolumeKg),
          loggedAt = System.currentTimeMillis(),
          durationSeconds = durationSeconds.coerceAtLeast(existing?.durationSeconds ?: 0),
          prsCount = maxOf(existing?.prsCount ?: 0, prsCount),
        ),
      )
    }
  }

  /**
   * Keeps persistent `workout_logs` & `exercise_progress_logs` 100% in sync when editing
   * a per-date session snapshot (past or future week).
   */
  suspend fun syncDateSessionLog(
    userId: Long,
    date: LocalDate,
    customLabel: String,
    isRestDay: Boolean,
    exercises: List<BackupExercise>,
  ) = withContext(Dispatchers.IO) {
    val dateIso = date.toString()
    val calendarDayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

    val completedExercises = if (isRestDay) 0 else exercises.count { it.isCompleted }
    val workingSetsDone = if (isRestDay) 0 else exercises.sumOf { ex ->
      ex.sets.count { !it.isWarmup && it.isCompleted }
    }

    database.withTransaction {
      if (isRestDay || (completedExercises == 0 && workingSetsDone == 0)) {
        progressDao.deleteWorkoutLogsByDate(userId, dateIso)
        progressDao.deleteExerciseProgressByDate(userId, dateIso)
        return@withTransaction
      }

      val totalVolume = exercises.sumOf { ex ->
        ex.sets.filter { !it.isWarmup && it.isCompleted }
          .sumOf { (it.weightKg ?: 0.0) * (it.reps ?: ex.targetReps) }
      }
      val now = System.currentTimeMillis()
      val existingLog = progressDao.findWorkoutLogByDate(userId, dateIso)

      progressDao.deleteWorkoutLogsByDate(userId, dateIso)
      progressDao.upsertWorkoutLog(
        WorkoutLogEntity(
          id = existingLog?.id ?: 0L,
          userId = userId,
          dateIso = dateIso,
          dayName = calendarDayName,
          splitLabel = customLabel.ifBlank { calendarDayName },
          exercisesCompleted = completedExercises,
          workingSetsCompleted = workingSetsDone,
          totalVolumeKg = totalVolume,
          loggedAt = now,
          durationSeconds = existingLog?.durationSeconds ?: 0,
          prsCount = existingLog?.prsCount ?: 0,
        ),
      )

      val existingExByName = progressDao.getExerciseProgressByDate(userId, dateIso).associateBy { it.exerciseName }
      progressDao.deleteExerciseProgressByDate(userId, dateIso)

      for (ex in exercises) {
        val completedWorking = ex.sets.filter { !it.isWarmup && it.isCompleted }
        if (completedWorking.isEmpty()) continue
        val bestSet = completedWorking.maxByOrNull { (it.weightKg ?: 0.0) * 1000.0 + (it.reps ?: 0) } ?: continue
        val topWeight = bestSet.weightKg ?: 0.0
        val topReps = bestSet.reps ?: ex.targetReps
        val est1Rm = WorkoutLogic.estimate1RmKg(topWeight, topReps)
        val hitTop = completedWorking.all { (it.reps ?: 0) >= ex.repRangeMax }

        val prev = existingExByName[ex.name]
        progressDao.upsertExerciseProgress(
          ExerciseProgressLogEntity(
            id = prev?.id ?: 0L,
            userId = userId,
            exerciseName = ex.name,
            muscleGroup = ex.muscleGroup,
            dateIso = dateIso,
            topWeightKg = topWeight,
            topReps = topReps,
            estimated1RmKg = est1Rm,
            workingSetsCount = completedWorking.size,
            hitTopRepRange = hitTop,
            loggedAt = now,
          ),
        )
      }
    }
  }
}
