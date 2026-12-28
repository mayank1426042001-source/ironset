package com.ironset.app.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ironset.app.MainActivity
import com.ironset.app.R
import com.ironset.app.domain.model.RestTimerState
import com.ironset.app.domain.util.WorkoutLogic

object RestTimerNotificationHelper {
  const val CHANNEL_REST_ONGOING = "ironset_rest_timer"
  const val CHANNEL_REST_DONE = "ironset_rest_done"
  const val CHANNEL_REMINDERS = "ironset_reminders"

  const val NOTIFICATION_ID_ONGOING = 4101
  const val NOTIFICATION_ID_DONE = 4102
  const val NOTIFICATION_ID_WORKOUT_REMINDER = 4201
  const val NOTIFICATION_ID_FUEL_REMINDER = 4202

  const val ACTION_ADD_15 = "com.ironset.app.action.REST_ADD_15"
  const val ACTION_SKIP = "com.ironset.app.action.REST_SKIP"
  const val ACTION_TOGGLE_PAUSE = "com.ironset.app.action.REST_TOGGLE_PAUSE"

  fun ensureChannels(context: Context) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

    val ongoing = NotificationChannel(
      CHANNEL_REST_ONGOING,
      "Rest timer countdown",
      NotificationManager.IMPORTANCE_LOW,
    ).apply {
      description = "Shows live rest countdown on your lock screen with +15s and Skip actions"
      setShowBadge(false)
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    }

    val done = NotificationChannel(
      CHANNEL_REST_DONE,
      "Rest complete alerts",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "Alerts you when rest between sets finishes"
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    }

    val reminders = NotificationChannel(
      CHANNEL_REMINDERS,
      "Daily training & fuel reminders",
      NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
      description = "Quiet optional reminders for training sessions and daily protein/creatine habits"
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    }

    manager.createNotificationChannel(ongoing)
    manager.createNotificationChannel(done)
    manager.createNotificationChannel(reminders)
  }

  fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun buildOngoingNotification(context: Context, state: RestTimerState): Notification {
    ensureChannels(context)
    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(MainActivity.EXTRA_OPEN_TODAY, true)
    }
    val contentPendingIntent = PendingIntent.getActivity(
      context,
      100,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val add15PendingIntent = PendingIntent.getBroadcast(
      context,
      101,
      Intent(context, RestTimerActionReceiver::class.java).apply { action = ACTION_ADD_15 },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val pausePendingIntent = PendingIntent.getBroadcast(
      context,
      102,
      Intent(context, RestTimerActionReceiver::class.java).apply { action = ACTION_TOGGLE_PAUSE },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val skipPendingIntent = PendingIntent.getBroadcast(
      context,
      103,
      Intent(context, RestTimerActionReceiver::class.java).apply { action = ACTION_SKIP },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val timeLabel = WorkoutLogic.formatRestDuration(state.remainingSeconds)
    val title = if (state.isPaused) "Rest paused · $timeLabel" else "Rest · $timeLabel"
    val subtitle = state.exerciseName.ifBlank { "Next working set" }
    val progressMax = state.totalSeconds.coerceAtLeast(1)
    val progressCurrent = (progressMax - state.remainingSeconds).coerceIn(0, progressMax)

    return NotificationCompat.Builder(context, CHANNEL_REST_ONGOING)
      .setSmallIcon(R.drawable.ic_stat_ironset)
      .setContentTitle(title)
      .setContentText(subtitle)
      .setContentIntent(contentPendingIntent)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setProgress(progressMax, progressCurrent, false)
      .addAction(0, "+15s", add15PendingIntent)
      .addAction(0, if (state.isPaused) "Resume" else "Pause", pausePendingIntent)
      .addAction(0, "Skip", skipPendingIntent)
      .build()
  }

  fun buildPlaceholderNotification(context: Context): Notification {
    ensureChannels(context)
    return NotificationCompat.Builder(context, CHANNEL_REST_ONGOING)
      .setSmallIcon(R.drawable.ic_stat_ironset)
      .setContentTitle("IronSet")
      .setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_MIN)
      .build()
  }

  fun notifyIfPermitted(context: Context, notificationId: Int, notification: Notification) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    try {
      NotificationManagerCompat.from(context).notify(notificationId, notification)
    } catch (_: SecurityException) {
      // Permission revoked concurrently
    }
  }

  fun postOngoingIfPermitted(context: Context, state: RestTimerState) {
    if (!hasNotificationPermission(context)) return
    notifyIfPermitted(context, NOTIFICATION_ID_ONGOING, buildOngoingNotification(context, state))
  }

  fun cancelOngoing(context: Context) {
    runCatching {
      NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_ONGOING)
    }
  }

  fun postRestFinishedNotification(context: Context, exerciseName: String) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)
    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(MainActivity.EXTRA_OPEN_TODAY, true)
    }
    val contentPendingIntent = PendingIntent.getActivity(
      context,
      104,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_REST_DONE)
      .setSmallIcon(R.drawable.ic_stat_ironset)
      .setContentTitle("Rest complete — next set")
      .setContentText(exerciseName.ifBlank { "Ready for your next working set" })
      .setContentIntent(contentPendingIntent)
      .setAutoCancel(true)
      .setTimeoutAfter(8_000L)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .build()

    notifyIfPermitted(context, NOTIFICATION_ID_DONE, notification)
  }

  fun playCompletionChimeAndVibrate(context: Context, playChime: Boolean) {
    if (playChime) {
      runCatching {
        val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
        toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 260)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
          { runCatching { toneGen.release() } },
          400L,
        )
      }
    }
    vibratePattern(context)
  }

  @Suppress("DEPRECATION")
  fun vibratePattern(context: Context) {
    runCatching {
      val pattern = longArrayOf(0L, 180L, 100L, 260L)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
      } else {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
      }
    }
  }
}
