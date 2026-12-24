package com.ironset.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlin.math.ceil

@Entity(
  tableName = "users",
  indices = [Index(value = ["email"], unique = true)],
)
data class UserEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val email: String,
  val displayName: String,
  val passwordHash: String,
  val passwordSalt: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "workout_days",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId", "dayIndex"], unique = true)],
)
data class WorkoutDayEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val dayIndex: Int,
  val shortName: String,
  val fullName: String,
  val customLabel: String = "",
  val isRestDay: Boolean = false,
  val isCompleted: Boolean = false,
  val completedAt: Long? = null,
  val sessionDateIso: String? = null,
)

@Entity(
  tableName = "exercises",
  foreignKeys = [
    ForeignKey(
      entity = WorkoutDayEntity::class,
      parentColumns = ["id"],
      childColumns = ["dayId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["dayId", "sortOrder"])],
)
data class ExerciseEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val dayId: Long,
  val name: String,
  val muscleGroup: String,
  val targetSets: Int,
  val targetReps: Int,
  val restSeconds: Int,
  val imagePath: String? = null,
  val videoUrl: String? = null,
  val notes: String? = null,
  val sortOrder: Int = 0,
  val isCompleted: Boolean = false,
  val repRangeMin: Int = 8,
  val repRangeMax: Int = 12,
  val altName: String? = null,
  val altVideoUrl: String? = null,
  val targetRir: Int = 1,
  val supersetGroupId: String? = null,
)

@Entity(
  tableName = "exercise_sets",
  foreignKeys = [
    ForeignKey(
      entity = ExerciseEntity::class,
      parentColumns = ["id"],
      childColumns = ["exerciseId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["exerciseId", "setNumber"])],
)
data class ExerciseSetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val exerciseId: Long,
  val setNumber: Int,
  val weightKg: Double? = null,
  val reps: Int? = null,
  val isCompleted: Boolean = false,
  val lastWeightKg: Double? = null,
  val lastReps: Int? = null,
  val isWarmup: Boolean = false,
  val setType: String = "WORKING",
)

@Entity(
  tableName = "workout_logs",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId", "dateIso"])],
)
data class WorkoutLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val dateIso: String,
  val dayName: String,
  val splitLabel: String,
  val exercisesCompleted: Int,
  val workingSetsCompleted: Int,
  val totalVolumeKg: Double,
  val loggedAt: Long = System.currentTimeMillis(),
  val durationSeconds: Int = 0,
  val prsCount: Int = 0,
)

@Entity(
  tableName = "exercise_progress_logs",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId", "exerciseName", "dateIso"])],
)
data class ExerciseProgressLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val exerciseName: String,
  val muscleGroup: String,
  val dateIso: String,
  val topWeightKg: Double,
  val topReps: Int,
  val estimated1RmKg: Double,
  val workingSetsCount: Int,
  val hitTopRepRange: Boolean,
  val loggedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "daily_habits",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId", "dateIso"], unique = true)],
)
data class DailyHabitEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val dateIso: String,
  val proteinDone: Boolean = false,
  val creatineDone: Boolean = false,
  val stepsDone: Boolean = false,
  val sleepDone: Boolean = false,
  val bodyweightKg: Double? = null,
)

@Entity(
  tableName = "program_templates",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId"])],
)
data class ProgramTemplateEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val name: String,
  val subtitle: String,
  val daysPerWeek: Int,
  val payloadJson: String,
  val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Automatic per-program live snapshot so switching splits preserves every logged weight,
 * rep, custom exercise, image, note, warm-up set, and completion state without data loss.
 */
@Entity(
  tableName = "program_snapshots",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId", "programKey"], unique = true)],
)
data class ProgramSnapshotEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val programKey: String,
  val programName: String,
  val payloadJson: String,
  val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Per-calendar-date workout snapshot so ANY date in ANY week (past, current, or future)
 * can be viewed and edited independently without ever leaking into another week.
 */
@Entity(
  tableName = "date_session_snapshots",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId", "dateIso"], unique = true)],
)
data class DateSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val dateIso: String,
  val customLabel: String = "",
  val isRestDay: Boolean = false,
  val isCompleted: Boolean = false,
  val exercisesJson: String = "[]",
  val updatedAt: Long = System.currentTimeMillis(),
)

/** Body measurements log (cm + kg) per date for physique tracking. */
@Entity(
  tableName = "body_measurements",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId", "dateIso"], unique = true)],
)
data class BodyMeasurementEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val dateIso: String,
  val weightKg: Double? = null,
  val chestCm: Double? = null,
  val waistCm: Double? = null,
  val armsCm: Double? = null,
  val thighsCm: Double? = null,
  val shouldersCm: Double? = null,
  val hipsCm: Double? = null,
  val notes: String? = null,
  val updatedAt: Long = System.currentTimeMillis(),
)

/** Private local progress photos timeline with pose tag & bodyweight snapshot. */
@Entity(
  tableName = "progress_photos",
  foreignKeys = [
    ForeignKey(
      entity = UserEntity::class,
      parentColumns = ["id"],
      childColumns = ["userId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["userId", "dateIso"])],
)
data class ProgressPhotoEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val userId: Long,
  val dateIso: String,
  val poseTag: String = "Front",
  val imagePath: String,
  val weightKg: Double? = null,
  val notes: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

data class ExerciseWithSets(
  @Embedded val exercise: ExerciseEntity,
  @Relation(
    parentColumn = "id",
    entityColumn = "exerciseId",
  )
  val sets: List<ExerciseSetEntity>,
) {
  val sortedSets: List<ExerciseSetEntity> get() = sets.sortedBy { it.setNumber }
  val workingSets: List<ExerciseSetEntity> get() = sortedSets.filter { !it.isWarmup }
  val completedSetsCount: Int get() = workingSets.count { it.isCompleted }
  val totalVolumeKg: Double
    get() = workingSets
      .filter { it.isCompleted }
      .sumOf { (it.weightKg ?: 0.0) * (it.reps ?: exercise.targetReps) }

  val lastBestSummary: Pair<Double, Int>?
    get() {
      val withHistory = workingSets.filter { it.lastWeightKg != null && (it.lastWeightKg > 0.0) }
      if (withHistory.isEmpty()) return null
      val best = withHistory.maxByOrNull { it.lastWeightKg ?: 0.0 } ?: return null
      return (best.lastWeightKg ?: 0.0) to (best.lastReps ?: exercise.targetReps)
    }

  /**
   * Double-Progression Cue (from PDF Page 1):
   * True when all working sets hit >= repRangeMax in the previous session (or current completed session).
   */
  val isReadyToProgressWeight: Boolean
    get() {
      if (workingSets.isEmpty()) return false
      val repCeiling = exercise.repRangeMax.coerceAtLeast(exercise.targetReps)
      val prevReady = workingSets.all { (it.lastReps ?: 0) >= repCeiling && (it.lastWeightKg ?: 0.0) > 0.0 }
      val currReady = workingSets.all { it.isCompleted && (it.reps ?: 0) >= repCeiling && (it.weightKg ?: 0.0) > 0.0 }
      return prevReady || currReady
    }

  fun deloadWorkingSetTarget(): Int = ceil(workingSets.size / 2.0).toInt().coerceAtLeast(1)
}

data class DayWithExercises(
  @Embedded val day: WorkoutDayEntity,
  @Relation(
    entity = ExerciseEntity::class,
    parentColumn = "id",
    entityColumn = "dayId",
  )
  val exercises: List<ExerciseWithSets>,
) {
  val sortedExercises: List<ExerciseWithSets> get() = exercises.sortedBy { it.exercise.sortOrder }
  val completedExercisesCount: Int get() = exercises.count { it.exercise.isCompleted }
  val totalSetsCompleted: Int get() = exercises.sumOf { it.completedSetsCount }
  val totalVolumeKg: Double get() = exercises.sumOf { it.totalVolumeKg }
}
