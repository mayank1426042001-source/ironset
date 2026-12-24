package com.ironset.app.data.backup

import androidx.room.withTransaction
import com.ironset.app.data.local.IronSetDatabase
import com.ironset.app.data.local.dao.BodyMetricsDao
import com.ironset.app.data.local.dao.DateSessionDao
import com.ironset.app.data.local.dao.ProgramTemplateDao
import com.ironset.app.data.local.dao.ProgressDao
import com.ironset.app.data.local.dao.WorkoutDao
import com.ironset.app.data.local.entity.BodyMeasurementEntity
import com.ironset.app.data.local.entity.DailyHabitEntity
import com.ironset.app.data.local.entity.DateSessionEntity
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.local.entity.ExerciseProgressLogEntity
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ProgramSnapshotEntity
import com.ironset.app.data.local.entity.ProgramTemplateEntity
import com.ironset.app.data.local.entity.ProgressPhotoEntity
import com.ironset.app.data.local.entity.WorkoutLogEntity
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.data.repository.ProgressRepository
import com.ironset.app.data.repository.WorkoutRepository
import com.ironset.app.domain.util.RollingScheduleState
import com.ironset.app.domain.util.WeeklyCycleLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class IronSetBackupPayload(
  val schemaVersion: Int = 6,
  val exportedAt: Long = System.currentTimeMillis(),
  val days: List<BackupDay>,
  val workoutLogs: List<BackupWorkoutLog> = emptyList(),
  val exerciseProgress: List<BackupExerciseProgress> = emptyList(),
  val dailyHabits: List<BackupDailyHabit> = emptyList(),
  val activeProgramKey: String? = null,
  val activeProgramName: String? = null,
  val programSnapshots: List<BackupProgramSnapshot> = emptyList(),
  val programTemplates: List<BackupProgramTemplate> = emptyList(),
  val skippedDatesIso: List<String> = emptyList(),
  val restSkipSteps: Map<String, Int> = emptyMap(),
  val activeWeekStartIso: String? = null,
  val dateSessions: List<BackupDateSession> = emptyList(),
  val bodyMeasurements: List<BackupBodyMeasurement> = emptyList(),
  val progressPhotos: List<BackupProgressPhoto> = emptyList(),
)

@Serializable
data class BackupDay(
  val dayIndex: Int,
  val customLabel: String,
  val isRestDay: Boolean,
  val isCompleted: Boolean,
  val exercises: List<BackupExercise>,
  val sessionDateIso: String? = null,
)

@Serializable
data class BackupExercise(
  val name: String,
  val muscleGroup: String,
  val targetSets: Int,
  val targetReps: Int,
  val repRangeMin: Int = 8,
  val repRangeMax: Int = 12,
  val restSeconds: Int,
  val imagePath: String? = null,
  val videoUrl: String? = null,
  val altName: String? = null,
  val altVideoUrl: String? = null,
  val targetRir: Int = 1,
  val notes: String? = null,
  val sortOrder: Int = 0,
  val isCompleted: Boolean = false,
  val supersetGroupId: String? = null,
  val sets: List<BackupSet>,
)

@Serializable
data class BackupSet(
  val setNumber: Int,
  val weightKg: Double? = null,
  val reps: Int? = null,
  val isCompleted: Boolean = false,
  val lastWeightKg: Double? = null,
  val lastReps: Int? = null,
  val isWarmup: Boolean = false,
  val setType: String = "WORKING",
)

@Serializable
data class BackupWorkoutLog(
  val dateIso: String,
  val dayName: String,
  val splitLabel: String,
  val exercisesCompleted: Int,
  val workingSetsCompleted: Int,
  val totalVolumeKg: Double,
  val loggedAt: Long,
  val durationSeconds: Int = 0,
  val prsCount: Int = 0,
)

@Serializable
data class BackupExerciseProgress(
  val exerciseName: String,
  val muscleGroup: String,
  val dateIso: String,
  val topWeightKg: Double,
  val topReps: Int,
  val estimated1RmKg: Double,
  val workingSetsCount: Int,
  val hitTopRepRange: Boolean,
  val loggedAt: Long,
)

@Serializable
data class BackupDailyHabit(
  val dateIso: String,
  val proteinDone: Boolean,
  val creatineDone: Boolean,
  val stepsDone: Boolean,
  val sleepDone: Boolean,
  val bodyweightKg: Double? = null,
)

@Serializable
data class BackupProgramSnapshot(
  val programKey: String,
  val programName: String,
  val payloadJson: String,
  val updatedAt: Long,
)

@Serializable
data class BackupProgramTemplate(
  val name: String,
  val subtitle: String,
  val daysPerWeek: Int,
  val payloadJson: String,
  val createdAt: Long,
)

@Serializable
data class BackupDateSession(
  val dateIso: String,
  val customLabel: String,
  val isRestDay: Boolean,
  val isCompleted: Boolean,
  val exercisesJson: String,
  val updatedAt: Long,
)

@Serializable
data class BackupBodyMeasurement(
  val dateIso: String,
  val weightKg: Double? = null,
  val chestCm: Double? = null,
  val waistCm: Double? = null,
  val armsCm: Double? = null,
  val thighsCm: Double? = null,
  val shouldersCm: Double? = null,
  val hipsCm: Double? = null,
  val notes: String? = null,
  val updatedAt: Long = 0L,
)

@Serializable
data class BackupProgressPhoto(
  val dateIso: String,
  val poseTag: String = "Front",
  val imagePath: String,
  val weightKg: Double? = null,
  val notes: String? = null,
  val createdAt: Long = 0L,
)

class BackupManager(
  private val database: IronSetDatabase,
  private val workoutDao: WorkoutDao,
  private val progressDao: ProgressDao,
  private val templateDao: ProgramTemplateDao,
  private val dateSessionDao: DateSessionDao,
  private val bodyMetricsDao: BodyMetricsDao,
  private val sessionManager: SessionManager,
  private val workoutRepository: WorkoutRepository,
  private val progressRepository: ProgressRepository,
) {
  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  suspend fun exportUserJson(userId: Long): String = withContext(Dispatchers.IO) {
    val days = workoutDao.getDaysWithExercisesForUser(userId).sortedBy { it.day.dayIndex }
    val logs = progressDao.getWorkoutLogs(userId)
    val progress = progressDao.getExerciseProgress(userId)
    val habits = progressDao.getAllDailyHabits(userId)
    val snapshots = templateDao.getAllSnapshots(userId)
    val templates = templateDao.getTemplatesOnce(userId)
    val dateSessions = dateSessionDao.getAllForUser(userId)
    val bodyMeasurements = bodyMetricsDao.getMeasurements(userId)
    val progressPhotos = bodyMetricsDao.getPhotos(userId)
    val activeKey = sessionManager.activeProgramKey.first()
    val activeName = sessionManager.activeProgramName.first()
    val rollingSchedule = sessionManager.rollingSchedule.first()
    val activeWeekStart = sessionManager.activeWeekStartIso.first() ?: WeeklyCycleLogic.weekStartIso(LocalDate.now())

    val payload = IronSetBackupPayload(
      schemaVersion = 6,
      days = days.map { d ->
        BackupDay(
          dayIndex = d.day.dayIndex,
          customLabel = d.day.customLabel,
          isRestDay = d.day.isRestDay,
          isCompleted = d.day.isCompleted,
          sessionDateIso = d.day.sessionDateIso,
          exercises = d.sortedExercises.map { ex ->
            BackupExercise(
              name = ex.exercise.name,
              muscleGroup = ex.exercise.muscleGroup,
              targetSets = ex.exercise.targetSets,
              targetReps = ex.exercise.targetReps,
              repRangeMin = ex.exercise.repRangeMin,
              repRangeMax = ex.exercise.repRangeMax,
              restSeconds = ex.exercise.restSeconds,
              imagePath = ex.exercise.imagePath,
              videoUrl = ex.exercise.videoUrl,
              altName = ex.exercise.altName,
              altVideoUrl = ex.exercise.altVideoUrl,
              targetRir = ex.exercise.targetRir,
              notes = ex.exercise.notes,
              sortOrder = ex.exercise.sortOrder,
              isCompleted = ex.exercise.isCompleted,
              supersetGroupId = ex.exercise.supersetGroupId,
              sets = ex.sortedSets.map { s ->
                BackupSet(
                  setNumber = s.setNumber,
                  weightKg = s.weightKg,
                  reps = s.reps,
                  isCompleted = s.isCompleted,
                  lastWeightKg = s.lastWeightKg,
                  lastReps = s.lastReps,
                  isWarmup = s.isWarmup,
                  setType = s.setType,
                )
              },
            )
          },
        )
      },
      workoutLogs = logs.map {
        BackupWorkoutLog(it.dateIso, it.dayName, it.splitLabel, it.exercisesCompleted, it.workingSetsCompleted, it.totalVolumeKg, it.loggedAt, it.durationSeconds, it.prsCount)
      },
      exerciseProgress = progress.map {
        BackupExerciseProgress(it.exerciseName, it.muscleGroup, it.dateIso, it.topWeightKg, it.topReps, it.estimated1RmKg, it.workingSetsCount, it.hitTopRepRange, it.loggedAt)
      },
      dailyHabits = habits.map {
        BackupDailyHabit(it.dateIso, it.proteinDone, it.creatineDone, it.stepsDone, it.sleepDone, it.bodyweightKg)
      },
      activeProgramKey = activeKey,
      activeProgramName = activeName,
      programSnapshots = snapshots.map {
        BackupProgramSnapshot(it.programKey, it.programName, it.payloadJson, it.updatedAt)
      },
      programTemplates = templates.map {
        BackupProgramTemplate(it.name, it.subtitle, it.daysPerWeek, it.payloadJson, it.createdAt)
      },
      skippedDatesIso = rollingSchedule.skippedDatesIso.sorted(),
      restSkipSteps = rollingSchedule.restSkipSteps,
      activeWeekStartIso = activeWeekStart,
      dateSessions = dateSessions.map {
        BackupDateSession(it.dateIso, it.customLabel, it.isRestDay, it.isCompleted, it.exercisesJson, it.updatedAt)
      },
      bodyMeasurements = bodyMeasurements.map {
        BackupBodyMeasurement(it.dateIso, it.weightKg, it.chestCm, it.waistCm, it.armsCm, it.thighsCm, it.shouldersCm, it.hipsCm, it.notes, it.updatedAt)
      },
      progressPhotos = progressPhotos.map {
        BackupProgressPhoto(it.dateIso, it.poseTag, it.imagePath, it.weightKg, it.notes, it.createdAt)
      },
    )
    json.encodeToString(payload)
  }

  suspend fun importUserJson(userId: Long, rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val payload = json.decodeFromString<IronSetBackupPayload>(rawJson)
      var restoredExercises = 0

      database.withTransaction {
        val userDays = workoutDao.getDaysForUser(userId).associateBy { it.dayIndex }

        for (bDay in payload.days) {
          val targetDay = userDays[bDay.dayIndex] ?: continue
          workoutDao.deleteExercisesForDay(targetDay.id)
          workoutDao.updateDay(
            targetDay.copy(
              customLabel = bDay.customLabel,
              isRestDay = bDay.isRestDay,
              isCompleted = bDay.isCompleted,
              completedAt = if (bDay.isCompleted) payload.exportedAt else null,
              sessionDateIso = bDay.sessionDateIso,
            ),
          )
          bDay.exercises.sortedBy { it.sortOrder }.forEachIndexed { idx, bEx ->
            val newExId = workoutDao.insertExercise(
              ExerciseEntity(
                dayId = targetDay.id,
                name = bEx.name,
                muscleGroup = bEx.muscleGroup,
                targetSets = bEx.targetSets,
                targetReps = bEx.targetReps,
                restSeconds = bEx.restSeconds,
                imagePath = bEx.imagePath,
                videoUrl = bEx.videoUrl,
                notes = bEx.notes,
                sortOrder = idx,
                isCompleted = bEx.isCompleted,
                repRangeMin = bEx.repRangeMin,
                repRangeMax = bEx.repRangeMax,
                altName = bEx.altName,
                altVideoUrl = bEx.altVideoUrl,
                targetRir = bEx.targetRir,
                supersetGroupId = bEx.supersetGroupId,
              ),
            )
            restoredExercises++
            val newSets = bEx.sets.mapIndexed { sIdx, s ->
              ExerciseSetEntity(
                exerciseId = newExId,
                setNumber = sIdx + 1,
                weightKg = s.weightKg,
                reps = s.reps,
                isCompleted = s.isCompleted,
                lastWeightKg = s.lastWeightKg,
                lastReps = s.lastReps,
                isWarmup = s.isWarmup,
                setType = if (s.setType == "WORKING" && s.isWarmup) "WARMUP" else s.setType,
              )
            }
            if (newSets.isNotEmpty()) workoutDao.insertSets(newSets)
          }
        }

        // Replace logs/progress/habits atomically so stale data from prior sessions never lingers
        progressDao.deleteWorkoutLogsForUser(userId)
        payload.workoutLogs.forEach {
          progressDao.upsertWorkoutLog(
            WorkoutLogEntity(
              userId = userId,
              dateIso = it.dateIso,
              dayName = it.dayName,
              splitLabel = it.splitLabel,
              exercisesCompleted = it.exercisesCompleted,
              workingSetsCompleted = it.workingSetsCompleted,
              totalVolumeKg = it.totalVolumeKg,
              loggedAt = it.loggedAt,
              durationSeconds = it.durationSeconds,
              prsCount = it.prsCount,
            ),
          )
        }

        progressDao.deleteExerciseProgressForUser(userId)
        payload.exerciseProgress.forEach {
          progressDao.upsertExerciseProgress(
            ExerciseProgressLogEntity(
              userId = userId,
              exerciseName = it.exerciseName,
              muscleGroup = it.muscleGroup,
              dateIso = it.dateIso,
              topWeightKg = it.topWeightKg,
              topReps = it.topReps,
              estimated1RmKg = it.estimated1RmKg,
              workingSetsCount = it.workingSetsCount,
              hitTopRepRange = it.hitTopRepRange,
              loggedAt = it.loggedAt,
            ),
          )
        }

        progressDao.deleteDailyHabitsForUser(userId)
        payload.dailyHabits.forEach {
          progressDao.upsertDailyHabit(
            DailyHabitEntity(
              userId = userId,
              dateIso = it.dateIso,
              proteinDone = it.proteinDone,
              creatineDone = it.creatineDone,
              stepsDone = it.stepsDone,
              sleepDone = it.sleepDone,
              bodyweightKg = it.bodyweightKg,
            ),
          )
        }

        // For v3+ backups, replace snapshots & templates cleanly; for legacy v1/v2, keep local if empty
        if (payload.schemaVersion >= 3 || payload.programSnapshots.isNotEmpty()) {
          templateDao.deleteSnapshotsForUser(userId)
          payload.programSnapshots.forEach {
            templateDao.upsertSnapshot(
              ProgramSnapshotEntity(
                userId = userId,
                programKey = it.programKey,
                programName = it.programName,
                payloadJson = it.payloadJson,
                updatedAt = it.updatedAt,
              ),
            )
          }
        }

        if (payload.schemaVersion >= 3 || payload.programTemplates.isNotEmpty()) {
          templateDao.deleteTemplatesForUser(userId)
          payload.programTemplates.forEach {
            templateDao.insert(
              ProgramTemplateEntity(
                userId = userId,
                name = it.name,
                subtitle = it.subtitle,
                daysPerWeek = it.daysPerWeek,
                payloadJson = it.payloadJson,
                createdAt = it.createdAt,
              ),
            )
          }
        }

        if (payload.schemaVersion >= 5 || payload.dateSessions.isNotEmpty()) {
          dateSessionDao.deleteAllForUser(userId)
          payload.dateSessions.forEach {
            dateSessionDao.upsert(
              DateSessionEntity(
                userId = userId,
                dateIso = it.dateIso,
                customLabel = it.customLabel,
                isRestDay = it.isRestDay,
                isCompleted = it.isCompleted,
                exercisesJson = it.exercisesJson,
                updatedAt = it.updatedAt,
              ),
            )
          }
        }

        if (payload.schemaVersion >= 6 || payload.bodyMeasurements.isNotEmpty()) {
          bodyMetricsDao.deleteMeasurementsForUser(userId)
          payload.bodyMeasurements.forEach {
            bodyMetricsDao.upsertMeasurement(
              BodyMeasurementEntity(
                userId = userId,
                dateIso = it.dateIso,
                weightKg = it.weightKg,
                chestCm = it.chestCm,
                waistCm = it.waistCm,
                armsCm = it.armsCm,
                thighsCm = it.thighsCm,
                shouldersCm = it.shouldersCm,
                hipsCm = it.hipsCm,
                notes = it.notes,
                updatedAt = it.updatedAt,
              ),
            )
          }
        }

        if (payload.schemaVersion >= 6 || payload.progressPhotos.isNotEmpty()) {
          bodyMetricsDao.deletePhotosForUser(userId)
          payload.progressPhotos.forEach {
            bodyMetricsDao.insertPhoto(
              ProgressPhotoEntity(
                userId = userId,
                dateIso = it.dateIso,
                poseTag = it.poseTag,
                imagePath = it.imagePath,
                weightKg = it.weightKg,
                notes = it.notes,
                createdAt = it.createdAt,
              ),
            )
          }
        }
      }

      if (!payload.activeProgramKey.isNullOrBlank() && !payload.activeProgramName.isNullOrBlank()) {
        sessionManager.setActiveProgram(payload.activeProgramKey, payload.activeProgramName)
      }

      sessionManager.setRollingSchedule(
        RollingScheduleState(
          skippedDatesIso = payload.skippedDatesIso.toSet(),
          restSkipSteps = payload.restSkipSteps,
        ),
      )

      // Restore the backup's week marker (or infer from exportedAt) and auto-rollover if from an older week!
      val importedWeekStart = payload.activeWeekStartIso?.takeIf { it.length == 10 }
        ?: if (payload.exportedAt > 0L) {
          val expDate = java.time.Instant.ofEpochMilli(payload.exportedAt)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
          WeeklyCycleLogic.weekStartIso(expDate)
        } else {
          null
        }
      if (importedWeekStart != null) {
        sessionManager.setActiveWeekStartIso(importedWeekStart)
      } else {
        sessionManager.clearActiveWeekStartIso()
      }

      // Immediately roll over if the restored cloud/file snapshot came from a previous week
      workoutRepository.ensureCurrentWeekFresh(
        userId = userId,
        sessionManager = sessionManager,
        progressRepository = progressRepository,
      )

      restoredExercises
    }
  }
}
