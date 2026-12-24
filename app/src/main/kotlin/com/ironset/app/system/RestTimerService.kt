package com.ironset.app.system

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.ironset.app.IronSetApplication

class RestTimerService : Service() {

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val app = application as? IronSetApplication
    val state = app?.restTimerController?.state?.value
    if (state == null || !state.isVisible) {
      stopSelf()
      return START_NOT_STICKY
    }

    val notification = RestTimerNotificationHelper.buildOngoingNotification(this, state)
    runCatching {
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
    }.onFailure {
      RestTimerNotificationHelper.postOngoingIfPermitted(this, state)
      stopSelf()
    }
    return START_NOT_STICKY
  }

  override fun onTimeout(startId: Int) {
    stopSelf()
  }

  override fun onDestroy() {
    RestTimerNotificationHelper.cancelOngoing(this)
    super.onDestroy()
  }
}
