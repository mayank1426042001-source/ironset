package com.ironset.app.data.repository

import androidx.room.withTransaction
import com.ironset.app.data.backup.BackupDay
import com.ironset.app.data.backup.BackupExercise
import com.ironset.app.data.backup.BackupSet
import com.ironset.app.data.local.IronSetDatabase
import com.ironset.app.data.local.dao.ProgramTemplateDao
import com.ironset.app.data.local.dao.WorkoutDao
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ProgramSnapshotEntity
import com.ironset.app.data.local.entity.ProgramTemplateEntity
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.domain.util.WeeklyCycleLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

class ProgramRepository(
  private val database: IronSetDatabase,
  private val workoutDao: WorkoutDao,
  private val templateDao: ProgramTemplateDao,
  private val sessionManager: SessionManager,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun observeSavedTemplates(userId: Long): Flow<List<ProgramTemplateEntity>> =
    templateDao.observeTemplates(userId)

  suspend fun snapshotCurrentActiveProgram(userId: Long) = withContext(Dispatchers.IO) {
    val activeKey = sessionManager.activeProgramKey.first()
    val activeName = sessionManager.activeProgramName.first()
    val backupDays = serializeCurrentDays(userId, preserveCompletion = true)
    if (backupDays.isEmpty()) return@withContext
    val existing = templateDao.getSnapshot(userId, activeKey)
    templateDao.upsertSnapshot(
      ProgramSnapshotEntity(
        id = existing?.id ?: 0L,
        userId = userId,
        programKey = activeKey,
        programName = activeName,
        payloadJson = json.encodeToString(backupDays),
        updatedAt = System.currentTimeMillis(),
      ),
    )
  }

  suspend fun saveCurrentSplitAsTemplate(userId: Long, templateName: String): Result<Long> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanName = templateName.trim().ifBlank { "My Custom Split" }
        snapshotCurrentActiveProgram(userId)

        val days = workoutDao.getDaysWithExercisesForUser(userId)
        val backupDays = serializeCurrentDays(userId, preserveCompletion = true)
        val activeDays = days.count { !it.day.isRestDay && it.exercises.isNotEmpty() }
        val totalEx = days.sumOf { it.exercises.size }
        val subtitle = "$activeDays training days · $totalEx exercises"
        val payload = json.encodeToString(backupDays)

        val id = database.withTransaction {
          val newId = templateDao.insert(
            ProgramTemplateEntity(
              userId = userId,
              name = cleanName,
              subtitle = subtitle,
              daysPerWeek = activeDays,
              payloadJson = payload,
            ),
          )
          val targetKey = "custom:$newId"
          templateDao.upsertSnapshot(
            ProgramSnapshotEntity(
              userId = userId,
              programKey = targetKey,
              programName = cleanName,
              payloadJson = payload,
              updatedAt = System.currentTimeMillis(),
            ),
          )
          newId
        }
        sessionManager.setActiveProgram("custom:$id", cleanName)
        id
      }
    }

  /**
   * Switches to a built-in split atomically while ALWAYS snapshotting the outgoing program first
   * and restoring the target program's saved snapshot (weights, reps, edits).
   *
   * Completion checkmarks are preserved ONLY if the restored snapshot belongs to the current
   * ISO week; snapshots from earlier weeks automatically promote completed weights into
   * lastWeightKg/lastReps and start fresh at 0% done.
   */
  suspend fun applyBuiltInProgram(
    userId: Long,
    programId: String,
    resetToDefaults: Boolean = false,
  ): Boolean = withContext(Dispatchers.IO) {
    val program = ProgramTemplatesCatalog.findById(programId) ?: return@withContext false
    val targetKey = "builtin:$programId"
    val currentKey = sessionManager.activeProgramKey.first()

    if (targetKey == currentKey && !resetToDefaults) {
      return@withContext true
    }

    snapshotCurrentActiveProgram(userId)

    if (!resetToDefaults) {
      val savedSnapshot = templateDao.getSnapshot(userId, targetKey)
      if (savedSnapshot != null) {
        val restoredDays = runCatching {
          json.decodeFromString<List<BackupDay>>(savedSnapshot.payloadJson)
        }.getOrNull()
        if (!restoredDays.isNullOrEmpty()) {
          val sameWeek = WeeklyCycleLogic.isSnapshotFromCurrentWeek(savedSnapshot.updatedAt, LocalDate.now())
          restoreDaysFromBackup(
            userId = userId,
            backupDays = restoredDays,
            preserveCompletion = sameWeek,
            promoteCompletedWeightsWhenResetting = !sameWeek,
          )
          sessionManager.setActiveProgram(targetKey, program.name)
          return@withContext true
        }
      }
    } else {
      templateDao.deleteSnapshot(userId, targetKey)
    }

    // First time opening this split (or explicit reset): seed atomically from built-in catalog
    database.withTransaction {
      val existingDays = workoutDao.getDaysForUser(userId)
      val byIndex = existingDays.associateBy { it.dayIndex }

      for (dayPlan in program.weeklyPlan) {
        val dayEntity = byIndex[dayPlan.dayIndex] ?: continue
        workoutDao.deleteExercisesForDay(dayEntity.id)
        workoutDao.updateDay(
          dayEntity.copy(
            customLabel = dayPlan.customLabel,
            isRestDay = dayPlan.isRestDay,
            isCompleted = false,
            completedAt = null,
            sessionDateIso = null,
          ),
        )

        dayPlan.exercises.forEachIndexed { idx, spec ->
          val exId = workoutDao.insertExercise(
            ExerciseEntity(
              dayId = dayEntity.id,
              name = spec.name,
              muscleGroup = spec.muscleGroup,
              targetSets = spec.targetSets,
              targetReps = spec.targetReps,
              restSeconds = spec.restSeconds,
              imagePath = spec.assetImageUri,
              videoUrl = spec.videoUrl,
              notes = spec.notes,
              sortOrder = idx,
              isCompleted = false,
              repRangeMin = spec.repRangeMin,
              repRangeMax = spec.repRangeMax,
              altName = spec.altName,
              altVideoUrl = spec.altVideoUrl,
              targetRir = spec.targetRir,
            ),
          )
          val sets = buildList {
            var setNum = 1
            repeat(spec.warmupSets) {
              add(
                ExerciseSetEntity(
                  exerciseId = exId,
                  setNumber = setNum++,
                  reps = (spec.repRangeMin + 2).coerceAtMost(12),
                  isWarmup = true,
                ),
              )
            }
            repeat(spec.targetSets) {
              add(
                ExerciseSetEntity(
                  exerciseId = exId,
                  setNumber = setNum++,
                  reps = spec.targetReps,
                  isWarmup = false,
                ),
              )
            }
          }
          workoutDao.insertSets(sets)
        }
      }
    }
    sessionManager.setActiveProgram(targetKey, program.name)
    true
  }

  suspend fun applyCustomTemplate(userId: Long, templateId: Long): Boolean =
    withContext(Dispatchers.IO) {
      val template = templateDao.getById(templateId) ?: return@withContext false
      val targetKey = "custom:$templateId"
      val currentKey = sessionManager.activeProgramKey.first()

      if (targetKey == currentKey) {
        return@withContext true
      }

      snapshotCurrentActiveProgram(userId)

      val savedSnapshot = templateDao.getSnapshot(userId, targetKey)
      val sourceJson = savedSnapshot?.payloadJson ?: template.payloadJson
      val sameWeek = savedSnapshot != null &&
        WeeklyCycleLogic.isSnapshotFromCurrentWeek(savedSnapshot.updatedAt, LocalDate.now())

      val backupDays = runCatching {
        json.decodeFromString<List<BackupDay>>(sourceJson)
      }.getOrNull() ?: return@withContext false

      restoreDaysFromBackup(
        userId = userId,
        backupDays = backupDays,
        preserveCompletion = sameWeek,
        promoteCompletedWeightsWhenResetting = savedSnapshot != null && !sameWeek,
      )
      sessionManager.setActiveProgram(targetKey, template.name)
      true
    }

  suspend fun deleteTemplate(userId: Long, templateId: Long) = withContext(Dispatchers.IO) {
    val deletedKey = "custom:$templateId"
    val currentKey = sessionManager.activeProgramKey.first()
    val currentName = sessionManager.activeProgramName.first()
    database.withTransaction {
      templateDao.deleteSnapshot(userId, deletedKey)
      templateDao.deleteById(templateId)
    }
    if (currentKey == deletedKey) {
      sessionManager.setActiveProgram("custom:detached", "$currentName (Custom)")
    }
  }

  private suspend fun serializeCurrentDays(userId: Long, preserveCompletion: Boolean): List<BackupDay> {
    val days = workoutDao.getDaysWithExercisesForUser(userId).sortedBy { it.day.dayIndex }
    return days.map { dayItem ->
      BackupDay(
        dayIndex = dayItem.day.dayIndex,
        customLabel = dayItem.day.customLabel,
        isRestDay = dayItem.day.isRestDay,
        isCompleted = if (preserveCompletion) dayItem.day.isCompleted else false,
        sessionDateIso = if (preserveCompletion) dayItem.day.sessionDateIso else null,
        exercises = dayItem.sortedExercises.map { exItem ->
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
            sortOrder = exItem.exercise.sortOrder,
            isCompleted = if (preserveCompletion) exItem.exercise.isCompleted else false,
            supersetGroupId = exItem.exercise.supersetGroupId,
            sets = exItem.sortedSets.map { s ->
              BackupSet(
                setNumber = s.setNumber,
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
        },
      )
    }
  }

  private suspend fun restoreDaysFromBackup(
    userId: Long,
    backupDays: List<BackupDay>,
    preserveCompletion: Boolean,
    promoteCompletedWeightsWhenResetting: Boolean = false,
  ) {
    database.withTransaction {
      val existingDays = workoutDao.getDaysForUser(userId)
      val byIndex = existingDays.associateBy { it.dayIndex }

      for (bDay in backupDays) {
        val dayEntity = byIndex[bDay.dayIndex] ?: continue
        workoutDao.deleteExercisesForDay(dayEntity.id)
        val done = preserveCompletion && bDay.isCompleted
        workoutDao.updateDay(
          dayEntity.copy(
            customLabel = bDay.customLabel,
            isRestDay = bDay.isRestDay,
            isCompleted = done,
            completedAt = if (done) System.currentTimeMillis() else null,
            sessionDateIso = if (preserveCompletion) bDay.sessionDateIso else null,
          ),
        )

        bDay.exercises.sortedBy { it.sortOrder }.forEachIndexed { idx, bEx ->
          val exId = workoutDao.insertExercise(
            ExerciseEntity(
              dayId = dayEntity.id,
              name = bEx.name,
              muscleGroup = bEx.muscleGroup,
              targetSets = bEx.targetSets,
              targetReps = bEx.targetReps,
              restSeconds = bEx.restSeconds,
              imagePath = bEx.imagePath,
              videoUrl = bEx.videoUrl,
              notes = bEx.notes,
              sortOrder = idx,
              isCompleted = preserveCompletion && bEx.isCompleted,
              repRangeMin = bEx.repRangeMin,
              repRangeMax = bEx.repRangeMax,
              altName = bEx.altName,
              altVideoUrl = bEx.altVideoUrl,
              targetRir = bEx.targetRir,
              supersetGroupId = bEx.supersetGroupId,
            ),
          )
          val sets = bEx.sets.ifEmpty {
            (1..bEx.targetSets.coerceAtLeast(1)).map { BackupSet(it, reps = bEx.targetReps) }
          }.mapIndexed { sIdx, bSet ->
            val promote = promoteCompletedWeightsWhenResetting &&
              !bSet.isWarmup && bSet.isCompleted && (bSet.weightKg != null || bSet.reps != null)
            ExerciseSetEntity(
              exerciseId = exId,
              setNumber = sIdx + 1,
              weightKg = bSet.weightKg,
              reps = bSet.reps ?: bEx.targetReps,
              isCompleted = preserveCompletion && bSet.isCompleted,
              lastWeightKg = if (promote) bSet.weightKg else bSet.lastWeightKg,
              lastReps = if (promote) (bSet.reps ?: bEx.targetReps) else bSet.lastReps,
              isWarmup = bSet.isWarmup,
              setType = if (bSet.setType == "WORKING" && bSet.isWarmup) "WARMUP" else bSet.setType,
            )
          }
          workoutDao.insertSets(sets)
        }
      }
    }
  }
}
