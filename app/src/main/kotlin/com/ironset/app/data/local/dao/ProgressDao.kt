package com.ironset.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ironset.app.data.local.entity.DailyHabitEntity
import com.ironset.app.data.local.entity.ExerciseProgressLogEntity
import com.ironset.app.data.local.entity.WorkoutLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
  @Query("SELECT * FROM workout_logs WHERE userId = :userId ORDER BY loggedAt DESC")
  fun observeWorkoutLogs(userId: Long): Flow<List<WorkoutLogEntity>>

  @Query("SELECT * FROM workout_logs WHERE userId = :userId ORDER BY loggedAt DESC")
  suspend fun getWorkoutLogs(userId: Long): List<WorkoutLogEntity>

  @Query("SELECT * FROM workout_logs WHERE userId = :userId AND dateIso = :dateIso AND dayName = :dayName LIMIT 1")
  suspend fun findWorkoutLog(userId: Long, dateIso: String, dayName: String): WorkoutLogEntity?

  @Query("SELECT * FROM workout_logs WHERE userId = :userId AND dateIso = :dateIso ORDER BY loggedAt DESC LIMIT 1")
  suspend fun findWorkoutLogByDate(userId: Long, dateIso: String): WorkoutLogEntity?

  @Query("SELECT * FROM workout_logs WHERE userId = :userId AND dateIso = :dateIso ORDER BY loggedAt DESC LIMIT 1")
  fun observeWorkoutLogByDate(userId: Long, dateIso: String): Flow<WorkoutLogEntity?>

  @Query("DELETE FROM workout_logs WHERE userId = :userId AND dateIso = :dateIso")
  suspend fun deleteWorkoutLogsByDate(userId: Long, dateIso: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertWorkoutLog(log: WorkoutLogEntity): Long

  @Query("DELETE FROM workout_logs WHERE userId = :userId")
  suspend fun deleteWorkoutLogsForUser(userId: Long)

  @Query("SELECT * FROM exercise_progress_logs WHERE userId = :userId ORDER BY loggedAt ASC")
  fun observeExerciseProgress(userId: Long): Flow<List<ExerciseProgressLogEntity>>

  @Query("SELECT * FROM exercise_progress_logs WHERE userId = :userId ORDER BY loggedAt ASC")
  suspend fun getExerciseProgress(userId: Long): List<ExerciseProgressLogEntity>

  @Query("SELECT * FROM exercise_progress_logs WHERE userId = :userId AND exerciseName = :exerciseName AND dateIso = :dateIso LIMIT 1")
  suspend fun findExerciseProgress(userId: Long, exerciseName: String, dateIso: String): ExerciseProgressLogEntity?

  @Query("SELECT * FROM exercise_progress_logs WHERE userId = :userId AND dateIso = :dateIso ORDER BY id ASC")
  suspend fun getExerciseProgressByDate(userId: Long, dateIso: String): List<ExerciseProgressLogEntity>

  @Query("SELECT * FROM exercise_progress_logs WHERE userId = :userId AND dateIso = :dateIso ORDER BY id ASC")
  fun observeExerciseProgressByDate(userId: Long, dateIso: String): Flow<List<ExerciseProgressLogEntity>>

  @Query("DELETE FROM exercise_progress_logs WHERE userId = :userId AND dateIso = :dateIso")
  suspend fun deleteExerciseProgressByDate(userId: Long, dateIso: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertExerciseProgress(log: ExerciseProgressLogEntity): Long

  @Query("DELETE FROM exercise_progress_logs WHERE userId = :userId")
  suspend fun deleteExerciseProgressForUser(userId: Long)

  @Query("SELECT * FROM daily_habits WHERE userId = :userId AND dateIso = :dateIso LIMIT 1")
  fun observeDailyHabit(userId: Long, dateIso: String): Flow<DailyHabitEntity?>

  @Query("SELECT * FROM daily_habits WHERE userId = :userId ORDER BY dateIso DESC")
  fun observeAllDailyHabits(userId: Long): Flow<List<DailyHabitEntity>>

  @Query("SELECT * FROM daily_habits WHERE userId = :userId ORDER BY dateIso DESC")
  suspend fun getAllDailyHabits(userId: Long): List<DailyHabitEntity>

  @Query("SELECT * FROM daily_habits WHERE userId = :userId AND dateIso = :dateIso LIMIT 1")
  suspend fun getDailyHabit(userId: Long, dateIso: String): DailyHabitEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDailyHabit(habit: DailyHabitEntity): Long

  @Query("DELETE FROM daily_habits WHERE userId = :userId")
  suspend fun deleteDailyHabitsForUser(userId: Long)
}
