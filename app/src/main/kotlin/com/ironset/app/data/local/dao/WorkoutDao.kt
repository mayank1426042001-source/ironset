package com.ironset.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ExerciseWithSets
import com.ironset.app.data.local.entity.WorkoutDayEntity
import com.ironset.app.domain.util.SetTagType
import com.ironset.app.domain.util.WorkoutLogic
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
  @Transaction
  @Query("SELECT * FROM workout_days WHERE userId = :userId ORDER BY dayIndex ASC")
  fun observeDaysWithExercises(userId: Long): Flow<List<DayWithExercises>>

  @Transaction
  @Query("SELECT * FROM workout_days WHERE userId = :userId ORDER BY dayIndex ASC")
  suspend fun getDaysWithExercisesForUser(userId: Long): List<DayWithExercises>

  @Query("SELECT * FROM workout_days WHERE userId = :userId ORDER BY dayIndex ASC")
  suspend fun getDaysForUser(userId: Long): List<WorkoutDayEntity>

  @Query("SELECT * FROM workout_days WHERE id = :dayId LIMIT 1")
  suspend fun getDayById(dayId: Long): WorkoutDayEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertDays(days: List<WorkoutDayEntity>)

  @Update
  suspend fun updateDay(day: WorkoutDayEntity)

  @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM exercises WHERE dayId = :dayId")
  suspend fun getMaxSortOrder(dayId: Long): Int

  @Transaction
  @Query("SELECT * FROM exercises WHERE id = :exerciseId LIMIT 1")
  suspend fun getExerciseWithSets(exerciseId: Long): ExerciseWithSets?

  @Transaction
  @Query("SELECT * FROM exercises WHERE dayId = :dayId ORDER BY sortOrder ASC")
  suspend fun getExercisesWithSetsForDay(dayId: Long): List<ExerciseWithSets>

  @Query("SELECT * FROM exercises WHERE dayId = :dayId ORDER BY sortOrder ASC")
  suspend fun getExercisesForDay(dayId: Long): List<ExerciseEntity>

  @Query("SELECT * FROM exercises WHERE id = :exerciseId LIMIT 1")
  suspend fun getExerciseById(exerciseId: Long): ExerciseEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertExercise(exercise: ExerciseEntity): Long

  @Update
  suspend fun updateExercise(exercise: ExerciseEntity)

  @Update
  suspend fun updateExercises(exercises: List<ExerciseEntity>)

  @Query("DELETE FROM exercises WHERE id = :exerciseId")
  suspend fun deleteExerciseById(exerciseId: Long)

  @Query("DELETE FROM exercises WHERE dayId = :dayId")
  suspend fun deleteExercisesForDay(dayId: Long)

  @Query("SELECT * FROM exercise_sets WHERE id = :setId LIMIT 1")
  suspend fun getSetById(setId: Long): ExerciseSetEntity?

  @Query("SELECT * FROM exercise_sets WHERE exerciseId = :exerciseId ORDER BY setNumber ASC")
  suspend fun getSetsForExercise(exerciseId: Long): List<ExerciseSetEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSet(set: ExerciseSetEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSets(sets: List<ExerciseSetEntity>)

  @Update
  suspend fun updateSet(set: ExerciseSetEntity)

  @Update
  suspend fun updateSets(sets: List<ExerciseSetEntity>)

  @Query("DELETE FROM exercise_sets WHERE id = :setId")
  suspend fun deleteSetById(setId: Long)

  @Query("DELETE FROM exercise_sets WHERE exerciseId = :exerciseId AND isWarmup = 0 AND setNumber > :maxSetNumber")
  suspend fun trimWorkingSetsAbove(exerciseId: Long, maxSetNumber: Int)

  @Transaction
  suspend fun saveExerciseWithTargetSets(
    exercise: ExerciseEntity,
    defaultWeightKg: Double? = null,
    initialWarmupSets: Int = 0,
  ): Long {
    val isNew = exercise.id == 0L
    val savedId = if (isNew) {
      val nextOrder = getMaxSortOrder(exercise.dayId) + 1
      insertExercise(exercise.copy(sortOrder = nextOrder, isCompleted = false))
    } else {
      updateExercise(exercise)
      exercise.id
    }

    val existingSets = getSetsForExercise(savedId)
    val existingWarmups = existingSets.filter { it.isWarmup }
    val existingWorkings = existingSets.filter { !it.isWarmup }
    val desiredWorking = exercise.targetSets.coerceIn(1, 20)

    val toInsert = mutableListOf<ExerciseSetEntity>()
    if (isNew && initialWarmupSets > 0) {
      for (w in 1..initialWarmupSets.coerceAtMost(4)) {
        toInsert.add(
          ExerciseSetEntity(
            exerciseId = savedId,
            setNumber = w,
            weightKg = defaultWeightKg?.let { it * 0.5 },
            reps = exercise.repRangeMin.coerceAtLeast(6),
            isCompleted = false,
            isWarmup = true,
            setType = SetTagType.WARMUP.code,
          ),
        )
      }
    }

    val warmupOffset = if (isNew) initialWarmupSets.coerceAtMost(4) else existingWarmups.size
    if (!isNew && existingWarmups.isNotEmpty()) {
      existingWarmups.forEachIndexed { wIdx, warmup ->
        val expectedNum = wIdx + 1
        if (warmup.setNumber != expectedNum) {
          updateSet(warmup.copy(setNumber = expectedNum))
        }
      }
    }
    if (existingWorkings.size > desiredWorking) {
      val excess = existingWorkings.drop(desiredWorking)
      excess.forEach { deleteSetById(it.id) }
    }

    for (idx in 0 until desiredWorking) {
      val existing = existingWorkings.getOrNull(idx)
      val setNum = warmupOffset + idx + 1
      if (existing == null) {
        toInsert.add(
          ExerciseSetEntity(
            exerciseId = savedId,
            setNumber = setNum,
            weightKg = defaultWeightKg,
            reps = exercise.targetReps,
            isCompleted = false,
            isWarmup = false,
          ),
        )
      } else if (defaultWeightKg != null && existing.weightKg == null) {
        updateSet(existing.copy(weightKg = defaultWeightKg, setNumber = setNum))
      } else if (existing.setNumber != setNum) {
        updateSet(existing.copy(setNumber = setNum))
      }
    }
    if (toInsert.isNotEmpty()) {
      insertSets(toInsert)
    }

    val ownerDay = getDayById(exercise.dayId)
    if (ownerDay != null && ownerDay.isRestDay) {
      updateDay(ownerDay.copy(isRestDay = false, isCompleted = false, completedAt = null))
    }

    recalculateExerciseAndDayCompletion(savedId, exercise.dayId)
    return savedId
  }

  @Transaction
  suspend fun toggleSetCompletion(
    setId: Long,
    completed: Boolean,
    sessionDateIso: String? = null,
  ): Long? {
    val set = getSetById(setId) ?: return null
    val exercise = getExerciseById(set.exerciseId) ?: return null
    val updatedReps = set.reps ?: exercise.targetReps
    updateSet(set.copy(isCompleted = completed, reps = updatedReps))
    recalculateExerciseAndDayCompletion(exercise.id, exercise.dayId, sessionDateIso)
    return exercise.dayId
  }

  @Transaction
  suspend fun toggleSetWarmup(setId: Long) {
    cycleSetType(setId)
  }

  /**
   * Cycles a set's tag: WORKING -> WARMUP (W) -> DROPSET (D) -> FAILURE (F) -> WORKING.
   * Prevents converting the last remaining working/dropset/failure set into a warm-up.
   */
  @Transaction
  suspend fun cycleSetType(setId: Long): String? {
    val set = getSetById(setId) ?: return null
    val exercise = getExerciseById(set.exerciseId) ?: return null
    val allBefore = getSetsForExercise(exercise.id)
    val currentType = SetTagType.from(set.setType, set.isWarmup)
    var nextType = currentType.next()
    // Never allow converting the last remaining non-warmup set into a warm-up
    if (nextType == SetTagType.WARMUP && !set.isWarmup && allBefore.count { !it.isWarmup } <= 1) {
      nextType = nextType.next() // skip straight to DROPSET
    }
    val nextIsWarmup = nextType == SetTagType.WARMUP
    updateSet(set.copy(isWarmup = nextIsWarmup, setType = nextType.code))
    val all = getSetsForExercise(exercise.id)
    val workingCount = all.count { !it.isWarmup }.coerceAtLeast(1)
    updateExercise(exercise.copy(targetSets = workingCount))
    recalculateExerciseAndDayCompletion(exercise.id, exercise.dayId)
    return nextType.code
  }

  @Transaction
  suspend fun updateExerciseSupersetGroup(exerciseId: Long, groupId: String?) {
    val exercise = getExerciseById(exerciseId) ?: return
    updateExercise(exercise.copy(supersetGroupId = groupId?.takeIf { it.isNotBlank() }))
  }

  @Transaction
  suspend fun addWarmupSet(exerciseId: Long) {
    val exercise = getExerciseById(exerciseId) ?: return
    val existing = getSetsForExercise(exerciseId)
    val firstWorking = existing.firstOrNull { !it.isWarmup }
    // Shift existing setNumbers by +1 and insert Warm-Up at position 1
    if (existing.isNotEmpty()) {
      updateSets(existing.map { it.copy(setNumber = it.setNumber + 1) })
    }
    insertSet(
      ExerciseSetEntity(
        exerciseId = exerciseId,
        setNumber = 1,
        weightKg = firstWorking?.weightKg?.let { (it * 0.5) },
        reps = exercise.repRangeMin.coerceAtLeast(6),
        isCompleted = false,
        isWarmup = true,
        setType = SetTagType.WARMUP.code,
      ),
    )
    recalculateExerciseAndDayCompletion(exerciseId, exercise.dayId)
  }

  @Transaction
  suspend fun toggleExerciseCompletion(
    exerciseId: Long,
    completed: Boolean,
    sessionDateIso: String? = null,
  ): Long? {
    val exercise = getExerciseById(exerciseId) ?: return null
    val sets = getSetsForExercise(exerciseId)
    if (sets.isNotEmpty()) {
      updateSets(
        sets.map { set ->
          if (!set.isWarmup) {
            set.copy(
              isCompleted = completed,
              reps = set.reps ?: exercise.targetReps,
            )
          } else if (!completed) {
            set.copy(isCompleted = false)
          } else {
            set
          }
        },
      )
    }
    updateExercise(exercise.copy(isCompleted = completed))
    recalculateDayCompletion(exercise.dayId, sessionDateIso)
    return exercise.dayId
  }

  @Transaction
  suspend fun swapExerciseWithAlternative(exerciseId: Long): Boolean {
    val exercise = getExerciseById(exerciseId) ?: return false
    val alt = exercise.altName?.takeIf { it.isNotBlank() } ?: return false
    updateExercise(
      exercise.copy(
        name = alt,
        altName = exercise.name,
        videoUrl = exercise.altVideoUrl ?: exercise.videoUrl,
        altVideoUrl = exercise.videoUrl,
      ),
    )
    return true
  }

  @Transaction
  suspend fun updateExerciseRir(exerciseId: Long, rir: Int) {
    val exercise = getExerciseById(exerciseId) ?: return
    updateExercise(exercise.copy(targetRir = rir.coerceIn(0, 4)))
  }

  @Transaction
  suspend fun addSetToExercise(exerciseId: Long) {
    val exercise = getExerciseById(exerciseId) ?: return
    val existing = getSetsForExercise(exerciseId)
    val lastWorking = existing.lastOrNull { !it.isWarmup } ?: existing.lastOrNull()
    val nextNumber = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
    insertSet(
      ExerciseSetEntity(
        exerciseId = exerciseId,
        setNumber = nextNumber,
        weightKg = lastWorking?.weightKg,
        reps = lastWorking?.reps ?: exercise.targetReps,
        isCompleted = false,
        isWarmup = false,
      ),
    )
    val workingCount = existing.count { !it.isWarmup } + 1
    updateExercise(exercise.copy(targetSets = workingCount, isCompleted = false))
    recalculateDayCompletion(exercise.dayId)
  }

  @Transaction
  suspend fun removeSetFromExercise(exerciseId: Long, setId: Long) {
    val exercise = getExerciseById(exerciseId) ?: return
    val existing = getSetsForExercise(exerciseId)
    if (existing.size <= 1) return
    val target = existing.firstOrNull { it.id == setId } ?: return
    // Never remove the last remaining working set
    if (!target.isWarmup && existing.count { !it.isWarmup } <= 1) return
    deleteSetById(setId)
    val remaining = getSetsForExercise(exerciseId).mapIndexed { index, set ->
      set.copy(setNumber = index + 1)
    }
    updateSets(remaining)
    val workingCount = remaining.count { !it.isWarmup }.coerceAtLeast(1)
    updateExercise(exercise.copy(targetSets = workingCount))
    recalculateExerciseAndDayCompletion(exerciseId, exercise.dayId)
  }

  @Transaction
  suspend fun deleteExerciseAndRecalculate(exerciseId: Long) {
    val exercise = getExerciseById(exerciseId) ?: return
    val dayId = exercise.dayId
    deleteExerciseById(exerciseId)
    val remaining = getExercisesForDay(dayId).mapIndexed { idx, item ->
      item.copy(sortOrder = idx)
    }
    if (remaining.isNotEmpty()) {
      updateExercises(remaining)
    }
    recalculateDayCompletion(dayId)
  }

  @Transaction
  suspend fun reorderExercises(dayId: Long, orderedExerciseIds: List<Long>) {
    val current = getExercisesForDay(dayId).associateBy { it.id }
    val updated = orderedExerciseIds.mapIndexedNotNull { index, id ->
      current[id]?.copy(sortOrder = index)
    }
    if (updated.isNotEmpty()) {
      updateExercises(updated)
    }
  }

  @Transaction
  suspend fun updateDayMeta(dayId: Long, customLabel: String, isRestDay: Boolean) {
    val day = getDayById(dayId) ?: return
    updateDay(
      day.copy(
        customLabel = customLabel.trim(),
        isRestDay = isRestDay,
        isCompleted = if (isRestDay) false else day.isCompleted,
        completedAt = if (isRestDay) null else day.completedAt,
        sessionDateIso = if (isRestDay) null else day.sessionDateIso,
      ),
    )
    if (!isRestDay) {
      recalculateDayCompletion(dayId)
    }
  }

  @Transaction
  suspend fun copyDayExercises(sourceDayId: Long, targetDayId: Long) {
    if (sourceDayId == targetDayId) return
    val sourceExercises = getExercisesWithSetsForDay(sourceDayId)
    if (sourceExercises.isEmpty()) return
    val targetDay = getDayById(targetDayId) ?: return
    var nextOrder = getMaxSortOrder(targetDayId) + 1

    for (item in sourceExercises) {
      val newExId = insertExercise(
        item.exercise.copy(
          id = 0,
          dayId = targetDayId,
          sortOrder = nextOrder++,
          isCompleted = false,
        ),
      )
      val copiedSets = item.sortedSets.mapIndexed { idx, set ->
        ExerciseSetEntity(
          exerciseId = newExId,
          setNumber = idx + 1,
          weightKg = set.weightKg,
          reps = set.reps ?: item.exercise.targetReps,
          isCompleted = false,
          lastWeightKg = null,
          lastReps = null,
          isWarmup = set.isWarmup,
        )
      }
      if (copiedSets.isNotEmpty()) {
        insertSets(copiedSets)
      }
    }

    if (targetDay.isRestDay) {
      updateDay(targetDay.copy(isRestDay = false, isCompleted = false, completedAt = null))
    } else {
      recalculateDayCompletion(targetDayId)
    }
  }

  /**
   * Missed-Day Protocol (from PDF Page 9):
   * Never combine two sessions. Marks [missedDayIndex] as Rest Day and shifts the missed day's
   * exercises (and any following days' exercises up to the next rest day) forward by 1 day.
   */
  @Transaction
  suspend fun shiftSplitForMissedDay(userId: Long, missedDayIndex: Int) {
    val daysWithEx = getDaysWithExercisesForUser(userId).sortedBy { it.day.dayIndex }
    if (daysWithEx.size < 7 || missedDayIndex !in 0..6) return
    val missed = daysWithEx[missedDayIndex]
    if (missed.day.isRestDay && missed.exercises.isEmpty()) return

    // Snapshot payloads (label, isRest, exercises) for all 7 days
    data class DayPayload(
      val label: String,
      val isRest: Boolean,
      val exercises: List<ExerciseWithSets>,
    )

    val payloads = daysWithEx.map { DayPayload(it.day.customLabel, it.day.isRestDay, it.sortedExercises) }.toMutableList()

    // Rotate from missedDayIndex through Sunday (wrapping Sunday's rest into missedDayIndex!)
    val restSlot = DayPayload("Active Recovery (Shifted Rest)", true, emptyList())
    val shifted = payloads.toMutableList()
    // Put restSlot at missedDayIndex, and move missedDayIndex..5 -> missedDayIndex+1..6
    shifted[missedDayIndex] = restSlot
    for (i in missedDayIndex until 6) {
      shifted[i + 1] = payloads[i]
    }

    // Rewrite affected days cleanly
    for (idx in missedDayIndex..6) {
      val dayEntity = daysWithEx[idx].day
      val targetPayload = shifted[idx]
      deleteExercisesForDay(dayEntity.id)
      updateDay(
        dayEntity.copy(
          customLabel = targetPayload.label,
          isRestDay = targetPayload.isRest,
          isCompleted = false,
          completedAt = null,
        ),
      )
      targetPayload.exercises.forEachIndexed { exIdx, item ->
        val newExId = insertExercise(
          item.exercise.copy(
            id = 0,
            dayId = dayEntity.id,
            sortOrder = exIdx,
            isCompleted = item.exercise.isCompleted,
          ),
        )
        val newSets = item.sortedSets.map { s ->
          s.copy(id = 0, exerciseId = newExId)
        }
        if (newSets.isNotEmpty()) insertSets(newSets)
      }
      recalculateDayCompletion(dayEntity.id)
    }
  }

  @Transaction
  suspend fun resetDayForNextWeek(dayId: Long) {
    val day = getDayById(dayId) ?: return
    val items = getExercisesWithSetsForDay(dayId)
    for (item in items) {
      val resetSets = item.sortedSets.map { set ->
        val shouldRecordHistory = !set.isWarmup && set.isCompleted && (set.weightKg != null || set.reps != null)
        set.copy(
          isCompleted = false,
          lastWeightKg = if (shouldRecordHistory) set.weightKg else set.lastWeightKg,
          lastReps = if (shouldRecordHistory) (set.reps ?: item.exercise.targetReps) else set.lastReps,
        )
      }
      if (resetSets.isNotEmpty()) {
        updateSets(resetSets)
      }
      if (item.exercise.isCompleted) {
        updateExercise(item.exercise.copy(isCompleted = false))
      }
    }
    updateDay(day.copy(isCompleted = false, completedAt = null, sessionDateIso = null))
  }

  /**
   * Atomic weekly rollover across all 7 days for a user:
   * promotes completed working set weights/reps into lastWeightKg/lastReps for progressive overload,
   * clears all set/exercise/day completion flags (including warm-ups), and clears sessionDateIso.
   */
  @Transaction
  suspend fun rolloverAllDaysForNewWeek(userId: Long) {
    val days = getDaysForUser(userId)
    for (day in days) {
      resetDayForNextWeek(day.id)
    }
  }

  @Transaction
  suspend fun recalculateExerciseAndDayCompletion(
    exerciseId: Long,
    dayId: Long,
    sessionDateIso: String? = null,
  ) {
    val exercise = getExerciseById(exerciseId) ?: return
    val sets = getSetsForExercise(exerciseId)
    val workingSets = sets.filter { !it.isWarmup }.ifEmpty { sets }
    val exDone = WorkoutLogic.shouldExerciseBeCompleted(workingSets.map { it.isCompleted })
    if (exercise.isCompleted != exDone) {
      updateExercise(exercise.copy(isCompleted = exDone))
    }
    recalculateDayCompletion(dayId, sessionDateIso)
  }

  @Transaction
  suspend fun recalculateDayCompletion(dayId: Long, sessionDateIso: String? = null) {
    val day = getDayById(dayId) ?: return
    val exercisesWithSets = getExercisesWithSetsForDay(dayId)
    val dayDone = WorkoutLogic.shouldDayBeCompleted(
      day.isRestDay,
      exercisesWithSets.map { it.exercise.isCompleted },
    )
    val hasAnyCompletedSets = exercisesWithSets.any { ex ->
      ex.exercise.isCompleted || ex.sets.any { it.isCompleted }
    }
    val nextSessionDate = when {
      !hasAnyCompletedSets -> null
      !sessionDateIso.isNullOrBlank() -> sessionDateIso
      else -> day.sessionDateIso
    }
    val nextCompletedAt = when {
      dayDone && day.isCompleted -> day.completedAt ?: System.currentTimeMillis()
      dayDone -> System.currentTimeMillis()
      else -> null
    }
    if (day.isCompleted != dayDone || day.sessionDateIso != nextSessionDate || day.completedAt != nextCompletedAt) {
      updateDay(
        day.copy(
          isCompleted = dayDone,
          completedAt = nextCompletedAt,
          sessionDateIso = nextSessionDate,
        ),
      )
    }
  }
}
