package com.ironset.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ironset.app.IronSetApplication

class RestTimerActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val app = context.applicationContext as? IronSetApplication ?: return
    val controller = app.restTimerController
    when (intent.action) {
      RestTimerNotificationHelper.ACTION_ADD_15 -> controller.adjust(15)
      RestTimerNotificationHelper.ACTION_TOGGLE_PAUSE -> controller.togglePause()
      RestTimerNotificationHelper.ACTION_SKIP -> controller.skip()
    }
  }
}
