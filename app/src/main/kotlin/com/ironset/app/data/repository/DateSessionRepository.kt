package com.ironset.app.data.repository

import com.ironset.app.data.backup.BackupExercise
import com.ironset.app.data.backup.BackupSet
import com.ironset.app.data.local.dao.DateSessionDao
import com.ironset.app.data.local.dao.WorkoutDao
import com.ironset.app.data.local.entity.DateSessionEntity
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ExerciseWithSets
import com.ironset.app.data.local.entity.WorkoutDayEntity
import com.ironset.app.domain.util.RollingScheduleResolver
import com.ironset.app.domain.util.RollingScheduleState
import com.ironset.app.domain.util.SetTagType
import com.ironset.app.domain.util.WorkoutLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Deterministic negative synthetic IDs for per-date session exercises & sets so they:
 * - Never collide with positive Room auto-increment IDs
 * - Are always non-zero (compatible with ExerciseEditorViewModel edit mode)
 * - Decode back to (exerciseIndex, setIndex) in O(1)
 */
object DateSessionCodec {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun encodeExerciseId(exIndex: Int): Long = -(exIndex + 1).toLong()

  fun decodeExerciseIndex(syntheticId: Long): Int? {
    if (syntheticId >= 0L) return null
    val idx = (-syntheticId - 1L).toInt()
    return idx.takeIf { it >= 0 }
  }

  fun encodeSetId(exIndex: Int, setIndex: Int): Long =
    -(((exIndex + 1).toLong() * 1000L) + (setIndex + 1).toLong())

  fun decodeSetIndices(syntheticSetId: Long): Pair<Int, Int>? {
    if (syntheticSetId >= -1000L) return null
    val positive = -syntheticSetId
    val exIndex = (positive / 1000L - 1L).toInt()
    val setIndex = (positive % 1000L - 1L).toInt()
    if (exIndex < 0 || setIndex < 0) return null
    return exIndex to setIndex
  }

  fun encodeExercises(exercises: List<BackupExercise>): String = json.encodeToString(exercises)

  fun decodeExercises(rawJson: String): List<BackupExercise> =
    runCatching { json.decodeFromString<List<BackupExercise>>(rawJson) }.getOrDefault(emptyList())

  fun fromDayWithExercises(day: DayWithExercises, preserveCompletion: Boolean): List<BackupExercise> =
    day.sortedExercises.mapIndexed { idx, exItem ->
      BackupExercise(
        name = exItem.exercise.name,
        muscleGroup = exItem.exercise.muscleGroup,
        targetSets = exItem.exercise.targetSets,
        targetReps = exItem.exercise.targetReps,
        repRangeMin = exItem.exercise.repRangeMin,
        repRangeMax = exItem.exercise.repRangeMax,
        restSeconds = exItem.exercise.restSeconds,
        imagePath = exItem.exercise.imagePath,
        videoUrl = exItem.exercise.videoUrl,
        altName = exItem.exercise.altName,
        altVideoUrl = exItem.exercise.altVideoUrl,
        targetRir = exItem.exercise.targetRir,
        notes = exItem.exercise.notes,
        sortOrder = idx,
        isCompleted = if (preserveCompletion) exItem.exercise.isCompleted else false,
        supersetGroupId = exItem.exercise.supersetGroupId,
        sets = exItem.sortedSets.mapIndexed { sIdx, s ->
          BackupSet(
            setNumber = sIdx + 1,
            weightKg = s.weightKg,
            reps = s.reps ?: exItem.exercise.targetReps,
            isCompleted = if (preserveCompletion) s.isCompleted else false,
            lastWeightKg = s.lastWeightKg,
            lastReps = s.lastReps,
            isWarmup = s.isWarmup,
            setType = s.setType,
          )
        },
      )
    }

  /**
   * Projects a [DateSessionEntity] into a standard [DayWithExercises] with deterministic
   * negative synthetic IDs so all UI screens & ExerciseCards render identically to live days.
   */
  fun toDayWithExercises(
    date: LocalDate,
    session: DateSessionEntity,
    fallbackDayId: Long = -((date.toEpochDay() % 100_000L) + 1L),
  ): DayWithExercises {
    val dayIndex = (date.dayOfWeek.value - 1).coerceIn(0, 6)
    val shortName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ENGLISH)
    val fullName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val exercises = decodeExercises(session.exercisesJson)

    val dayEntity = WorkoutDayEntity(
      id = fallbackDayId,
      userId = session.userId,
      dayIndex = dayIndex,
      shortName = shortName,
      fullName = fullName,
      customLabel = session.customLabel,
      isRestDay = session.isRestDay,
      isCompleted = session.isCompleted,
      completedAt = if (session.isCompleted) session.updatedAt else null,
      sessionDateIso = session.dateIso,
    )

    val exWithSets = exercises.sortedBy { it.sortOrder }.mapIndexed { exIdx, bEx ->
      val exId = encodeExerciseId(exIdx)
      val exEntity = ExerciseEntity(
        id = exId,
        dayId = fallbackDayId,
        name = bEx.name,
        muscleGroup = bEx.muscleGroup,
        targetSets = bEx.targetSets,
        targetReps = bEx.targetReps,
        restSeconds = bEx.restSeconds,
        imagePath = bEx.imagePath,
        videoUrl = bEx.videoUrl,
        notes = bEx.notes,
        sortOrder = exIdx,
        isCompleted = bEx.isCompleted,
        repRangeMin = bEx.repRangeMin,
        repRangeMax = bEx.repRangeMax,
        altName = bEx.altName,
        altVideoUrl = bEx.altVideoUrl,
        targetRir = bEx.targetRir,
        supersetGroupId = bEx.supersetGroupId,
      )
      val setEntities = bEx.sets.ifEmpty {
        (1..bEx.targetSets.coerceAtLeast(1)).map { BackupSet(it, reps = bEx.targetReps) }
      }.mapIndexed { sIdx, bSet ->
        ExerciseSetEntity(
          id = encodeSetId(exIdx, sIdx),
          exerciseId = exId,
          setNumber = sIdx + 1,
          weightKg = bSet.weightKg,
          reps = bSet.reps ?: bEx.targetReps,
          isCompleted = bSet.isCompleted,
          lastWeightKg = bSet.lastWeightKg,
          lastReps = bSet.lastReps,
          isWarmup = bSet.isWarmup,
          setType = if (bSet.setType == "WORKING" && bSet.isWarmup) SetTagType.WARMUP.code else bSet.setType,
        )
      }
      ExerciseWithSets(exercise = exEntity, sets = setEntities)
    }

    return DayWithExercises(day = dayEntity, exercises = exWithSets)
  }

  /**
   * Projects a template [DayWithExercises] as a clean, unchecked preview for any non-current-week
   * date that does not yet have a saved [DateSessionEntity], using synthetic IDs so first edit
   * materializes cleanly into that date's own snapshot without touching the live weekly template.
   */
  fun projectTemplateUnchecked(
    date: LocalDate,
    templateDay: DayWithExercises,
    isEffectiveRest: Boolean,
  ): DayWithExercises {
    val exercises = fromDayWithExercises(templateDay, preserveCompletion = false)
    val dummySession = DateSessionEntity(
      userId = templateDay.day.userId,
      dateIso = date.toString(),
      customLabel = templateDay.day.customLabel,
      isRestDay = isEffectiveRest,
      isCompleted = false,
      exercisesJson = encodeExercises(exercises),
    )
    return toDayWithExercises(date = date, session = dummySession)
  }

  fun recalculateCompletion(exercises: List<BackupExercise>): Pair<List<BackupExercise>, Boolean> {
    val updated = exercises.mapIndexed { idx, ex ->
      val working = ex.sets.filter { !it.isWarmup }.ifEmpty { ex.sets }
      val exDone = WorkoutLogic.shouldExerciseBeCompleted(working.map { it.isCompleted })
      ex.copy(
        sortOrder = idx,
        targetSets = ex.sets.count { !it.isWarmup }.coerceAtLeast(1),
        isCompleted = exDone,
      )
    }
    val dayDone = WorkoutLogic.shouldDayBeCompleted(
      isRestDay = false,
      exerciseCompletions = updated.map { it.isCompleted },
    )
    return updated to dayDone
  }
}

class DateSessionRepository(
  private val dateSessionDao: DateSessionDao,
  private val workoutDao: WorkoutDao,
  private val progressRepository: ProgressRepository,
) {
  fun observeWeekSessions(userId: Long, weekStart: LocalDate): Flow<List<DateSessionEntity>> =
    dateSessionDao.observeForDateRange(
      userId = userId,
      startIso = weekStart.toString(),
      endIso = weekStart.plusDays(6).toString(),
    )

  suspend fun getSession(userId: Long, dateIso: String): DateSessionEntity? = withContext(Dispatchers.IO) {
    dateSessionDao.getForDate(userId, dateIso)
  }

  /**
   * Captures the current live Room day slot into `date_session_snapshots` for [date] so it stays
   * permanently browsable and editable when navigating back to this week in the future.
   */
  suspend fun snapshotLiveDayForDate(userId: Long, dayId: Long, date: LocalDate) = withContext(Dispatchers.IO) {
    val days = workoutDao.getDaysWithExercisesForUser(userId)
    val target = days.firstOrNull { it.day.id == dayId } ?: return@withContext
    val dateIso = date.toString()
    val existing = dateSessionDao.getForDate(userId, dateIso)
    val exercises = DateSessionCodec.fromDayWithExercises(target, preserveCompletion = true)
    dateSessionDao.upsert(
      DateSessionEntity(
        id = existing?.id ?: 0L,
        userId = userId,
        dateIso = dateIso,
        customLabel = target.day.customLabel,
        isRestDay = target.day.isRestDay,
        isCompleted = target.day.isCompleted,
        exercisesJson = DateSessionCodec.encodeExercises(exercises),
        updatedAt = System.currentTimeMillis(),
      ),
    )
  }

  suspend fun getExerciseForDate(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    rollingSchedule: RollingScheduleState,
  ): ExerciseWithSets? = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext null
    val session = getOrMaterializeSession(userId, date, rollingSchedule)
    val dayWithEx = DateSessionCodec.toDayWithExercises(date, session)
    dayWithEx.sortedExercises.getOrNull(exIndex)
  }

  suspend fun toggleExerciseCompleted(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    completed: Boolean,
    rollingSchedule: RollingScheduleState,
  ): Pair<Boolean, BackupExercise?> = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext (false to null)
    var toggledEx: BackupExercise? = null
    val saved = mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val updatedList = list.mapIndexed { idx, ex ->
        if (idx != exIndex) {
          ex
        } else {
          toggledEx = ex
          ex.copy(
            isCompleted = completed,
            sets = ex.sets.map { s ->
              when {
                !s.isWarmup -> s.copy(isCompleted = completed, reps = s.reps ?: ex.targetReps)
                !completed -> s.copy(isCompleted = false)
                else -> s
              }
            },
          )
        }
      }
      session to updatedList
    }
    saved.isCompleted to toggledEx
  }

  suspend fun toggleSetCompleted(
    userId: Long,
    date: LocalDate,
    syntheticSetId: Long,
    completed: Boolean,
    rollingSchedule: RollingScheduleState,
  ): Boolean = withContext(Dispatchers.IO) {
    val (exIndex, setIndex) = DateSessionCodec.decodeSetIndices(syntheticSetId) ?: return@withContext false
    val saved = mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val updatedList = list.mapIndexed { idx, ex ->
        if (idx != exIndex) {
          ex
        } else {
          val updatedSets = ex.sets.mapIndexed { sIdx, s ->
            if (sIdx == setIndex) s.copy(isCompleted = completed, reps = s.reps ?: ex.targetReps) else s
          }
          ex.copy(sets = updatedSets)
        }
      }
      session to updatedList
    }
    saved.isCompleted
  }

  suspend fun updateSetMetrics(
    userId: Long,
    date: LocalDate,
    syntheticSetId: Long,
    weightKg: Double?,
    reps: Int?,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val (exIndex, setIndex) = DateSessionCodec.decodeSetIndices(syntheticSetId) ?: return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val updatedList = list.mapIndexed { idx, ex ->
        if (idx != exIndex) {
          ex
        } else {
          ex.copy(
            sets = ex.sets.mapIndexed { sIdx, s ->
              if (sIdx == setIndex) s.copy(weightKg = weightKg, reps = reps) else s
            },
          )
        }
      }
      session to updatedList
    }
  }

  suspend fun addSet(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val updatedList = list.mapIndexed { idx, ex ->
        if (idx != exIndex) {
          ex
        } else {
          val lastWorking = ex.sets.lastOrNull { !it.isWarmup } ?: ex.sets.lastOrNull()
          val nextNum = ex.sets.size + 1
          ex.copy(
            sets = ex.sets + BackupSet(
              setNumber = nextNum,
              weightKg = lastWorking?.weightKg,
              reps = lastWorking?.reps ?: ex.targetReps,
              isCompleted = false,
              isWarmup = false,
            ),
          )
        }
      }
      session to updatedList
    }
  }

  suspend fun removeSet(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    syntheticSetId: Long,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext
    val (setExIdx, setIndex) = DateSessionCodec.decodeSetIndices(syntheticSetId) ?: return@withContext
    if (exIndex != setExIdx) return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val updatedList = list.mapIndexed { idx, ex ->
        if (idx != exIndex || ex.sets.size <= 1 || setIndex !in ex.sets.indices) {
          ex
        } else {
          val target = ex.sets[setIndex]
          if (!target.isWarmup && ex.sets.count { !it.isWarmup } <= 1) {
            ex
          } else {
            val remaining = ex.sets.filterIndexed { i, _ -> i != setIndex }
              .mapIndexed { i, s -> s.copy(setNumber = i + 1) }
            ex.copy(sets = remaining)
          }
        }
      }
      session to updatedList
    }
  }

  suspend fun toggleSetWarmup(
    userId: Long,
    date: LocalDate,
    syntheticSetId: Long,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val (exIndex, setIndex) = DateSessionCodec.decodeSetIndices(syntheticSetId) ?: return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val updatedList = list.mapIndexed { idx, ex ->
        if (idx != exIndex || setIndex !in ex.sets.indices) {
          ex
        } else {
          val target = ex.sets[setIndex]
          val current = SetTagType.from(target.setType, target.isWarmup)
          var next = current.next()
          if (next == SetTagType.WARMUP && !target.isWarmup && ex.sets.count { !it.isWarmup } <= 1) {
            next = next.next()
          }
          ex.copy(
            sets = ex.sets.mapIndexed { i, s ->
              if (i == setIndex) s.copy(isWarmup = next == SetTagType.WARMUP, setType = next.code) else s
            },
          )
        }
      }
      session to updatedList
    }
  }

  suspend fun updateSupersetGroup(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    groupId: String?,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      session to list.mapIndexed { idx, ex ->
        if (idx == exIndex) ex.copy(supersetGroupId = groupId?.takeIf { it.isNotBlank() }) else ex
      }
    }
  }

  suspend fun addWarmupSet(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val updatedList = list.mapIndexed { idx, ex ->
        if (idx != exIndex) {
          ex
        } else {
          val firstWorking = ex.sets.firstOrNull { !it.isWarmup }
          val warmup = BackupSet(
            setNumber = 1,
            weightKg = firstWorking?.weightKg?.let { it * 0.5 },
            reps = ex.repRangeMin.coerceAtLeast(6),
            isCompleted = false,
            isWarmup = true,
            setType = SetTagType.WARMUP.code,
          )
          val shifted = ex.sets.mapIndexed { i, s -> s.copy(setNumber = i + 2) }
          ex.copy(sets = listOf(warmup) + shifted)
        }
      }
      session to updatedList
    }
  }

  suspend fun swapAlternative(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    rollingSchedule: RollingScheduleState,
  ): Boolean = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext false
    var swapped = false
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val updatedList = list.mapIndexed { idx, ex ->
        val alt = ex.altName?.takeIf { it.isNotBlank() }
        if (idx != exIndex || alt == null) {
          ex
        } else {
          swapped = true
          ex.copy(
            name = alt,
            altName = ex.name,
            videoUrl = ex.altVideoUrl ?: ex.videoUrl,
            altVideoUrl = ex.videoUrl,
          )
        }
      }
      session to updatedList
    }
    swapped
  }

  suspend fun updateRir(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    rir: Int,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      session to list.mapIndexed { idx, ex ->
        if (idx == exIndex) ex.copy(targetRir = rir.coerceIn(0, 4)) else ex
      }
    }
  }

  suspend fun updateImage(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    imagePath: String?,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      session to list.mapIndexed { idx, ex ->
        if (idx == exIndex) ex.copy(imagePath = imagePath) else ex
      }
    }
  }

  suspend fun reorderExercises(
    userId: Long,
    date: LocalDate,
    orderedSyntheticIds: List<Long>,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    mutateSession(userId, date, rollingSchedule) { session, list ->
      val reordered = orderedSyntheticIds.mapNotNull { id ->
        val idx = DateSessionCodec.decodeExerciseIndex(id) ?: return@mapNotNull null
        list.getOrNull(idx)
      }
      if (reordered.size == list.size) {
        session to reordered.mapIndexed { i, ex -> ex.copy(sortOrder = i) }
      } else {
        session to list
      }
    }
  }

  suspend fun saveExercise(
    userId: Long,
    date: LocalDate,
    exercise: ExerciseEntity,
    defaultWeightKg: Double?,
    rollingSchedule: RollingScheduleState,
  ): Long = withContext(Dispatchers.IO) {
    var savedSyntheticId = 0L
    mutateSession(userId, date, rollingSchedule) { session, list ->
      val editIndex = DateSessionCodec.decodeExerciseIndex(exercise.id)
      val desiredWorking = exercise.targetSets.coerceIn(1, 20)
      if (editIndex != null && editIndex in list.indices) {
        val existing = list[editIndex]
        val existingWarmups = existing.sets.filter { it.isWarmup }
        val existingWorkings = existing.sets.filter { !it.isWarmup }
        val newSets = buildList {
          existingWarmups.forEachIndexed { wIdx, w -> add(w.copy(setNumber = wIdx + 1)) }
          for (i in 0 until desiredWorking) {
            val prev = existingWorkings.getOrNull(i)
            val num = existingWarmups.size + i + 1
            if (prev != null) {
              add(
                prev.copy(
                  setNumber = num,
                  weightKg = prev.weightKg ?: defaultWeightKg,
                ),
              )
            } else {
              add(
                BackupSet(
                  setNumber = num,
                  weightKg = defaultWeightKg,
                  reps = exercise.targetReps,
                  isCompleted = false,
                  isWarmup = false,
                ),
              )
            }
          }
        }
        val updated = existing.copy(
          name = exercise.name,
          muscleGroup = exercise.muscleGroup,
          targetSets = desiredWorking,
          targetReps = exercise.targetReps,
          repRangeMin = exercise.repRangeMin,
          repRangeMax = exercise.repRangeMax,
          restSeconds = exercise.restSeconds,
          imagePath = exercise.imagePath,
          videoUrl = exercise.videoUrl,
          altName = exercise.altName,
          altVideoUrl = exercise.altVideoUrl,
          targetRir = exercise.targetRir,
          notes = exercise.notes,
          sets = newSets,
        )
        savedSyntheticId = DateSessionCodec.encodeExerciseId(editIndex)
        session.copy(isRestDay = false) to list.mapIndexed { idx, ex -> if (idx == editIndex) updated else ex }
      } else {
        val newSets = (1..desiredWorking).map { num ->
          BackupSet(
            setNumber = num,
            weightKg = defaultWeightKg,
            reps = exercise.targetReps,
            isCompleted = false,
            isWarmup = false,
          )
        }
        val created = BackupExercise(
          name = exercise.name,
          muscleGroup = exercise.muscleGroup,
          targetSets = desiredWorking,
          targetReps = exercise.targetReps,
          repRangeMin = exercise.repRangeMin,
          repRangeMax = exercise.repRangeMax,
          restSeconds = exercise.restSeconds,
          imagePath = exercise.imagePath,
          videoUrl = exercise.videoUrl,
          altName = exercise.altName,
          altVideoUrl = exercise.altVideoUrl,
          targetRir = exercise.targetRir,
          notes = exercise.notes,
          sortOrder = list.size,
          isCompleted = false,
          sets = newSets,
        )
        savedSyntheticId = DateSessionCodec.encodeExerciseId(list.size)
        session.copy(isRestDay = false) to (list + created)
      }
    }
    savedSyntheticId
  }

  suspend fun deleteExercise(
    userId: Long,
    date: LocalDate,
    syntheticExerciseId: Long,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    val exIndex = DateSessionCodec.decodeExerciseIndex(syntheticExerciseId) ?: return@withContext
    mutateSession(userId, date, rollingSchedule) { session, list ->
      if (exIndex !in list.indices) return@mutateSession session to list
      val remaining = list.filterIndexed { i, _ -> i != exIndex }
        .mapIndexed { i, ex -> ex.copy(sortOrder = i) }
      session to remaining
    }
  }

  suspend fun updateDayMeta(
    userId: Long,
    date: LocalDate,
    customLabel: String,
    isRestDay: Boolean,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    mutateSession(userId, date, rollingSchedule) { session, list ->
      val updatedList = if (isRestDay) {
        list.map { ex ->
          ex.copy(
            isCompleted = false,
            sets = ex.sets.map { s -> s.copy(isCompleted = false) },
          )
        }
      } else {
        list
      }
      session.copy(customLabel = customLabel.trim(), isRestDay = isRestDay) to updatedList
    }
  }

  suspend fun resetDateSession(
    userId: Long,
    date: LocalDate,
    rollingSchedule: RollingScheduleState,
  ) = withContext(Dispatchers.IO) {
    mutateSession(userId, date, rollingSchedule) { session, list ->
      val reset = list.map { ex ->
        ex.copy(
          isCompleted = false,
          sets = ex.sets.map { s ->
            val record = !s.isWarmup && s.isCompleted && (s.weightKg != null || s.reps != null)
            s.copy(
              isCompleted = false,
              lastWeightKg = if (record) s.weightKg else s.lastWeightKg,
              lastReps = if (record) (s.reps ?: ex.targetReps) else s.lastReps,
            )
          },
        )
      }
      session.copy(isCompleted = false) to reset
    }
  }

  private suspend fun getOrMaterializeSession(
    userId: Long,
    date: LocalDate,
    rollingSchedule: RollingScheduleState,
  ): DateSessionEntity {
    val dateIso = date.toString()
    dateSessionDao.getForDate(userId, dateIso)?.let { return it }

    val days = workoutDao.getDaysWithExercisesForUser(userId)
    val restSlots = days.filter { it.day.isRestDay }.map { it.day.dayIndex }.toSet()
    val resolved = RollingScheduleResolver.resolve(date, restSlots, rollingSchedule)
    val templateDay = days.firstOrNull { it.day.dayIndex == resolved.slotIndex } ?: days.firstOrNull()

    val exercises = if (templateDay != null) {
      DateSessionCodec.fromDayWithExercises(templateDay, preserveCompletion = false)
    } else {
      emptyList()
    }
    return DateSessionEntity(
      userId = userId,
      dateIso = dateIso,
      customLabel = templateDay?.day?.customLabel.orEmpty(),
      isRestDay = resolved.isEffectiveRest,
      isCompleted = false,
      exercisesJson = DateSessionCodec.encodeExercises(exercises),
      updatedAt = System.currentTimeMillis(),
    )
  }

  private suspend fun mutateSession(
    userId: Long,
    date: LocalDate,
    rollingSchedule: RollingScheduleState,
    transform: (DateSessionEntity, List<BackupExercise>) -> Pair<DateSessionEntity, List<BackupExercise>>,
  ): DateSessionEntity {
    val base = getOrMaterializeSession(userId, date, rollingSchedule)
    val currentExercises = DateSessionCodec.decodeExercises(base.exercisesJson)
    val (nextSessionRaw, nextExercisesRaw) = transform(base, currentExercises)
    val (recalculatedExercises, allDone) = DateSessionCodec.recalculateCompletion(nextExercisesRaw)
    val isDone = !nextSessionRaw.isRestDay && allDone
    val persisted = nextSessionRaw.copy(
      isCompleted = isDone,
      exercisesJson = DateSessionCodec.encodeExercises(recalculatedExercises),
      updatedAt = System.currentTimeMillis(),
    )
    dateSessionDao.upsert(persisted)

    // Keep workout_logs & exercise_progress_logs 100% synced for calendar dots, streak & 1RM charts
    progressRepository.syncDateSessionLog(
      userId = userId,
      date = date,
      customLabel = persisted.customLabel,
      isRestDay = persisted.isRestDay,
      exercises = recalculatedExercises,
    )
    return persisted
  }
}
