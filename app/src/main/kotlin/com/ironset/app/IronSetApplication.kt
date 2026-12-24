package com.ironset.app

import android.app.Application
import com.ironset.app.data.backup.BackupManager
import com.ironset.app.data.cloud.CloudSyncManager
import com.ironset.app.data.cloud.SupabaseClient
import com.ironset.app.data.local.IronSetDatabase
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.data.repository.AuthRepository
import com.ironset.app.data.repository.BodyMetricsRepository
import com.ironset.app.data.repository.DateSessionRepository
import com.ironset.app.data.repository.ProgramRepository
import com.ironset.app.data.repository.ProgressRepository
import com.ironset.app.data.repository.WorkoutRepository
import com.ironset.app.data.util.ImageStorageHelper
import com.ironset.app.system.RestTimerController
import com.ironset.app.system.RestTimerNotificationHelper
import com.ironset.app.system.WorkoutSessionController

class IronSetApplication : Application() {
  lateinit var database: IronSetDatabase
    private set
  lateinit var sessionManager: SessionManager
    private set
  lateinit var authRepository: AuthRepository
    private set
  lateinit var workoutRepository: WorkoutRepository
    private set
  lateinit var progressRepository: ProgressRepository
    private set
  lateinit var dateSessionRepository: DateSessionRepository
    private set
  lateinit var bodyMetricsRepository: BodyMetricsRepository
    private set
  lateinit var programRepository: ProgramRepository
    private set
  lateinit var backupManager: BackupManager
    private set
  lateinit var supabaseClient: SupabaseClient
    private set
  lateinit var cloudSyncManager: CloudSyncManager
    private set
  lateinit var imageStorageHelper: ImageStorageHelper
    private set
  lateinit var restTimerController: RestTimerController
    private set
  lateinit var workoutSessionController: WorkoutSessionController
    private set

  override fun onCreate() {
    super.onCreate()
    RestTimerNotificationHelper.ensureChannels(this)
    database = IronSetDatabase.getInstance(this)
    sessionManager = SessionManager(this)
    workoutRepository = WorkoutRepository(database.workoutDao(), database.dateSessionDao())
    progressRepository = ProgressRepository(
      database = database,
      progressDao = database.progressDao(),
      workoutDao = database.workoutDao(),
    )
    dateSessionRepository = DateSessionRepository(
      dateSessionDao = database.dateSessionDao(),
      workoutDao = database.workoutDao(),
      progressRepository = progressRepository,
    )
    bodyMetricsRepository = BodyMetricsRepository(database.bodyMetricsDao())
    programRepository = ProgramRepository(
      database = database,
      workoutDao = database.workoutDao(),
      templateDao = database.programTemplateDao(),
      sessionManager = sessionManager,
    )
    backupManager = BackupManager(
      database = database,
      workoutDao = database.workoutDao(),
      progressDao = database.progressDao(),
      templateDao = database.programTemplateDao(),
      dateSessionDao = database.dateSessionDao(),
      bodyMetricsDao = database.bodyMetricsDao(),
      sessionManager = sessionManager,
      workoutRepository = workoutRepository,
      progressRepository = progressRepository,
    )
    supabaseClient = SupabaseClient()
    cloudSyncManager = CloudSyncManager(
      appContext = this,
      sessionManager = sessionManager,
      backupManager = backupManager,
      supabaseClient = supabaseClient,
    )
    cloudSyncManager.startNetworkMonitor()
    authRepository = AuthRepository(
      userDao = database.userDao(),
      workoutDao = database.workoutDao(),
      sessionManager = sessionManager,
      cloudSyncManager = cloudSyncManager,
    )
    imageStorageHelper = ImageStorageHelper(this)
    restTimerController = RestTimerController(
      context = this,
      sessionManager = sessionManager,
    )
    workoutSessionController = WorkoutSessionController()
  }
}
