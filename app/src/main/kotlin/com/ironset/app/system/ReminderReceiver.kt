package com.ironset.app.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ironset.app.IronSetApplication
import com.ironset.app.MainActivity
import com.ironset.app.R
import com.ironset.app.data.local.IronSetDatabase
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.data.repository.ProgressRepository
import com.ironset.app.data.repository.WorkoutRepository
import com.ironset.app.domain.util.RollingScheduleResolver
import com.ironset.app.domain.util.RollingScheduleState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

class ReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val appContext = context.applicationContext
        val ironApp = appContext as? IronSetApplication
        val sessionManager = ironApp?.sessionManager ?: SessionManager(appContext)

        if (action == Intent.ACTION_BOOT_COMPLETED) {
          val wOn = sessionManager.workoutReminderEnabled.first()
          val wHour = sessionManager.workoutReminderHour.first()
          val fOn = sessionManager.fuelReminderEnabled.first()
          val fHour = sessionManager.fuelReminderHour.first()
          ReminderScheduler.scheduleWorkoutReminder(appContext, wOn, wHour)
          ReminderScheduler.scheduleFuelReminder(appContext, fOn, fHour)
          return@launch
        }

        if (!RestTimerNotificationHelper.hasNotificationPermission(appContext)) return@launch
        val userId = sessionManager.loggedInUserId.first() ?: return@launch
        val db = IronSetDatabase.getInstance(appContext)
        RestTimerNotificationHelper.ensureChannels(appContext)

        when (action) {
          ReminderScheduler.ACTION_WORKOUT_REMINDER -> {
            val today = LocalDate.now()
            val todayIso = today.toString()
            val workoutRepo = ironApp?.workoutRepository ?: WorkoutRepository(db.workoutDao(), db.dateSessionDao())
            val progressRepo = ironApp?.progressRepository ?: ProgressRepository(db, db.progressDao(), db.workoutDao())
            runCatching {
              workoutRepo.ensureCurrentWeekFresh(userId, sessionManager, progressRepo, today)
            }

            val days = db.workoutDao().getDaysWithExercisesForUser(userId)
            val restSlots = days.filter { it.day.isRestDay }.map { it.day.dayIndex }.toSet()
            val rolling = runCatching { sessionManager.rollingSchedule.first() }.getOrDefault(RollingScheduleState())
            val resolved = RollingScheduleResolver.resolve(today, restSlots, rolling)
            if (resolved.isEffectiveRest) return@launch

            val todayDay = days.firstOrNull { it.day.dayIndex == resolved.slotIndex } ?: return@launch
            val slotMatchesToday = todayDay.day.sessionDateIso.isNullOrBlank() || todayDay.day.sessionDateIso == todayIso
            val alreadyCompletedToday = slotMatchesToday && todayDay.day.isCompleted
            if (alreadyCompletedToday || todayDay.exercises.isEmpty()) {
              return@launch
            }

            val doneCount = if (slotMatchesToday) todayDay.completedExercisesCount else 0
            val todayName = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
            val split = todayDay.day.customLabel.ifBlank { "${todayDay.exercises.size} exercises" }
            val openIntent = Intent(appContext, MainActivity::class.java).apply {
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
              putExtra(MainActivity.EXTRA_OPEN_TODAY, true)
            }
            val pi = PendingIntent.getActivity(
              appContext,
              601,
              openIntent,
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(appContext, RestTimerNotificationHelper.CHANNEL_REMINDERS)
              .setSmallIcon(R.drawable.ic_stat_ironset)
              .setContentTitle("$todayName session ready")
              .setContentText("$split · $doneCount/${todayDay.exercises.size} done")
              .setContentIntent(pi)
              .setAutoCancel(true)
              .build()
            RestTimerNotificationHelper.notifyIfPermitted(
              appContext,
              RestTimerNotificationHelper.NOTIFICATION_ID_WORKOUT_REMINDER,
              notif,
            )
          }

          ReminderScheduler.ACTION_FUEL_REMINDER -> {
            val todayIso = LocalDate.now().toString()
            val habit = db.progressDao().getDailyHabit(userId, todayIso)
            val missing = buildList {
              if (habit?.proteinDone != true) add("Protein")
              if (habit?.creatineDone != true) add("Creatine")
              if (habit?.stepsDone != true) add("Steps")
            }
            if (missing.isEmpty()) return@launch

            val openIntent = Intent(appContext, MainActivity::class.java).apply {
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
              putExtra(MainActivity.EXTRA_OPEN_PROGRESS, true)
            }
            val pi = PendingIntent.getActivity(
              appContext,
              602,
              openIntent,
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(appContext, RestTimerNotificationHelper.CHANNEL_REMINDERS)
              .setSmallIcon(R.drawable.ic_stat_ironset)
              .setContentTitle("Evening fuel check-in")
              .setContentText("Still open today: ${missing.joinToString(", ")}")
              .setContentIntent(pi)
              .setAutoCancel(true)
              .build()
            RestTimerNotificationHelper.notifyIfPermitted(
              appContext,
              RestTimerNotificationHelper.NOTIFICATION_ID_FUEL_REMINDER,
              notif,
            )
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
