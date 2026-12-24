package com.ironset.app.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object ReminderScheduler {
  const val ACTION_WORKOUT_REMINDER = "com.ironset.app.action.WORKOUT_REMINDER"
  const val ACTION_FUEL_REMINDER = "com.ironset.app.action.FUEL_REMINDER"

  private const val REQ_WORKOUT = 7001
  private const val REQ_FUEL = 7002

  fun scheduleWorkoutReminder(context: Context, enabled: Boolean, hourOfDay: Int) {
    if (!enabled) {
      cancel(context, ACTION_WORKOUT_REMINDER, REQ_WORKOUT)
      return
    }
    scheduleDaily(context, ACTION_WORKOUT_REMINDER, REQ_WORKOUT, hourOfDay.coerceIn(5, 23))
  }

  fun scheduleFuelReminder(context: Context, enabled: Boolean, hourOfDay: Int) {
    if (!enabled) {
      cancel(context, ACTION_FUEL_REMINDER, REQ_FUEL)
      return
    }
    scheduleDaily(context, ACTION_FUEL_REMINDER, REQ_FUEL, hourOfDay.coerceIn(17, 23))
  }

  private fun scheduleDaily(context: Context, action: String, requestCode: Int, hourOfDay: Int) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val pendingIntent = buildPendingIntent(context, action, requestCode)

    val cal = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, hourOfDay)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }

    runCatching {
      alarmManager.setInexactRepeating(
        AlarmManager.RTC_WAKEUP,
        cal.timeInMillis,
        AlarmManager.INTERVAL_DAY,
        pendingIntent,
      )
    }
  }

  private fun cancel(context: Context, action: String, requestCode: Int) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    alarmManager.cancel(buildPendingIntent(context, action, requestCode))
  }

  private fun buildPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
    val intent = Intent(context, ReminderReceiver::class.java).apply { this.action = action }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  fun formatHour(hourOfDay: Int): String {
    val h = hourOfDay.coerceIn(0, 23)
    val suffix = if (h < 12) "AM" else "PM"
    val display = when {
      h == 0 -> 12
      h > 12 -> h - 12
      else -> h
    }
    return "$display:00 $suffix"
  }
}
