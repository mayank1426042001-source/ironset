package com.ironset.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ironset.app.data.local.dao.BodyMetricsDao
import com.ironset.app.data.local.dao.DateSessionDao
import com.ironset.app.data.local.dao.ProgramTemplateDao
import com.ironset.app.data.local.dao.ProgressDao
import com.ironset.app.data.local.dao.UserDao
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
import com.ironset.app.data.local.entity.UserEntity
import com.ironset.app.data.local.entity.WorkoutDayEntity
import com.ironset.app.data.local.entity.WorkoutLogEntity

@Database(
  entities = [
    UserEntity::class,
    WorkoutDayEntity::class,
    ExerciseEntity::class,
    ExerciseSetEntity::class,
    WorkoutLogEntity::class,
    ExerciseProgressLogEntity::class,
    DailyHabitEntity::class,
    ProgramTemplateEntity::class,
    ProgramSnapshotEntity::class,
    DateSessionEntity::class,
    BodyMeasurementEntity::class,
    ProgressPhotoEntity::class,
  ],
  version = 7,
  exportSchema = false,
)
abstract class IronSetDatabase : RoomDatabase() {
  abstract fun userDao(): UserDao
  abstract fun workoutDao(): WorkoutDao
  abstract fun progressDao(): ProgressDao
  abstract fun programTemplateDao(): ProgramTemplateDao
  abstract fun dateSessionDao(): DateSessionDao
  abstract fun bodyMetricsDao(): BodyMetricsDao

  companion object {
    @Volatile
    private var INSTANCE: IronSetDatabase? = null

    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN repRangeMin INTEGER NOT NULL DEFAULT 8")
        db.execSQL("ALTER TABLE exercises ADD COLUMN repRangeMax INTEGER NOT NULL DEFAULT 12")
        db.execSQL("ALTER TABLE exercises ADD COLUMN altName TEXT")
        db.execSQL("ALTER TABLE exercises ADD COLUMN altVideoUrl TEXT")
        db.execSQL("ALTER TABLE exercises ADD COLUMN targetRir INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE exercise_sets ADD COLUMN isWarmup INTEGER NOT NULL DEFAULT 0")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS workout_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            userId INTEGER NOT NULL,
            dateIso TEXT NOT NULL,
            dayName TEXT NOT NULL,
            splitLabel TEXT NOT NULL,
            exercisesCompleted INTEGER NOT NULL,
            workingSetsCompleted INTEGER NOT NULL,
            totalVolumeKg REAL NOT NULL,
            loggedAt INTEGER NOT NULL,
            FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_workout_logs_userId_dateIso ON workout_logs(userId, dateIso)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS exercise_progress_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            userId INTEGER NOT NULL,
            exerciseName TEXT NOT NULL,
            muscleGroup TEXT NOT NULL,
            dateIso TEXT NOT NULL,
            topWeightKg REAL NOT NULL,
            topReps INTEGER NOT NULL,
            estimated1RmKg REAL NOT NULL,
            workingSetsCount INTEGER NOT NULL,
            hitTopRepRange INTEGER NOT NULL,
            loggedAt INTEGER NOT NULL,
            FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_exercise_progress_logs_userId_exerciseName_dateIso ON exercise_progress_logs(userId, exerciseName, dateIso)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS daily_habits (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            userId INTEGER NOT NULL,
            dateIso TEXT NOT NULL,
            proteinDone INTEGER NOT NULL DEFAULT 0,
            creatineDone INTEGER NOT NULL DEFAULT 0,
            stepsDone INTEGER NOT NULL DEFAULT 0,
            sleepDone INTEGER NOT NULL DEFAULT 0,
            bodyweightKg REAL,
            FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_daily_habits_userId_dateIso ON daily_habits(userId, dateIso)")
      }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS program_templates (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            userId INTEGER NOT NULL,
            name TEXT NOT NULL,
            subtitle TEXT NOT NULL,
            daysPerWeek INTEGER NOT NULL,
            payloadJson TEXT NOT NULL,
            createdAt INTEGER NOT NULL,
            FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_program_templates_userId ON program_templates(userId)")
      }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS program_snapshots (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            userId INTEGER NOT NULL,
            programKey TEXT NOT NULL,
            programName TEXT NOT NULL,
            payloadJson TEXT NOT NULL,
            updatedAt INTEGER NOT NULL,
            FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_program_snapshots_userId_programKey ON program_snapshots(userId, programKey)")
      }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workout_days ADD COLUMN sessionDateIso TEXT DEFAULT NULL")
      }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS date_session_snapshots (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            userId INTEGER NOT NULL,
            dateIso TEXT NOT NULL,
            customLabel TEXT NOT NULL DEFAULT '',
            isRestDay INTEGER NOT NULL DEFAULT 0,
            isCompleted INTEGER NOT NULL DEFAULT 0,
            exercisesJson TEXT NOT NULL DEFAULT '[]',
            updatedAt INTEGER NOT NULL,
            FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_date_session_snapshots_userId_dateIso ON date_session_snapshots(userId, dateIso)")
      }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN supersetGroupId TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE exercise_sets ADD COLUMN setType TEXT NOT NULL DEFAULT 'WORKING'")
        db.execSQL("UPDATE exercise_sets SET setType = 'WARMUP' WHERE isWarmup = 1")
        db.execSQL("ALTER TABLE workout_logs ADD COLUMN durationSeconds INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE workout_logs ADD COLUMN prsCount INTEGER NOT NULL DEFAULT 0")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS body_measurements (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            userId INTEGER NOT NULL,
            dateIso TEXT NOT NULL,
            weightKg REAL,
            chestCm REAL,
            waistCm REAL,
            armsCm REAL,
            thighsCm REAL,
            shouldersCm REAL,
            hipsCm REAL,
            notes TEXT,
            updatedAt INTEGER NOT NULL,
            FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_body_measurements_userId_dateIso ON body_measurements(userId, dateIso)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS progress_photos (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            userId INTEGER NOT NULL,
            dateIso TEXT NOT NULL,
            poseTag TEXT NOT NULL DEFAULT 'Front',
            imagePath TEXT NOT NULL,
            weightKg REAL,
            notes TEXT,
            createdAt INTEGER NOT NULL,
            FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_progress_photos_userId_dateIso ON progress_photos(userId, dateIso)")
      }
    }

    fun getInstance(context: Context): IronSetDatabase =
      INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          IronSetDatabase::class.java,
          "ironset_workout.db",
        )
          .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
          .build()
          .also { INSTANCE = it }
      }
  }
}
