package com.ironset.app.system

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.ironset.app.IronSetApplication

class RestTimerService : Service() {

  private var stoppedByTimeout = false

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    stoppedByTimeout = false
    val app = application as? IronSetApplication
    val state = app?.restTimerController?.state?.value
    if (state == null || !state.isVisible) {
      // Android 8+ requires startForeground() after startForegroundService() even if
      // the timer was already skipped/cancelled before onStartCommand ran.
      val placeholder = RestTimerNotificationHelper.buildPlaceholderNotification(this)
      runCatching { promoteToForeground(placeholder) }
      runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
      stopSelf()
      return START_NOT_STICKY
    }

    val notification = RestTimerNotificationHelper.buildOngoingNotification(this, state)
    runCatching {
      promoteToForeground(notification)
    }.onFailure {
      RestTimerNotificationHelper.postOngoingIfPermitted(this, state)
      stopSelf()
    }
    return START_NOT_STICKY
  }

  private fun promoteToForeground(notification: android.app.Notification) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        RestTimerNotificationHelper.NOTIFICATION_ID_ONGOING,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE,
      )
    } else {
      startForeground(
        RestTimerNotificationHelper.NOTIFICATION_ID_ONGOING,
        notification,
      )
    }
  }

  override fun onTimeout(startId: Int) {
    // Android 14+ caps shortService at 3 minutes; keep the countdown notification
    // alive via NotificationManager if the rest timer is still running (e.g. 4–5m rest).
    stoppedByTimeout = true
    val state = (application as? IronSetApplication)?.restTimerController?.state?.value
    runCatching { stopForeground(STOP_FOREGROUND_DETACH) }
    if (state != null && state.isVisible) {
      RestTimerNotificationHelper.postOngoingIfPermitted(this, state)
    }
    stopSelf()
  }

  override fun onDestroy() {
    val state = (application as? IronSetApplication)?.restTimerController?.state?.value
    if (!stoppedByTimeout || state == null || !state.isVisible) {
      RestTimerNotificationHelper.cancelOngoing(this)
    }
    super.onDestroy()
  }
}
