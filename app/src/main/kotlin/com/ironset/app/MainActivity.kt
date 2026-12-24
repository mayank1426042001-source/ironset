package com.ironset.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class LaunchTarget {
  NONE,
  TODAY_EXERCISES,
  PROGRESS,
}

data class LaunchDeepLink(
  val target: LaunchTarget = LaunchTarget.NONE,
  val token: Long = 0L,
)

class MainActivity : ComponentActivity() {
  private var deepLink by mutableStateOf(LaunchDeepLink())

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    consumeIntent(intent)
    val app = application as IronSetApplication
    setContent {
      IronSetApp(
        app = app,
        deepLink = deepLink,
        onDeepLinkConsumed = { deepLink = LaunchDeepLink() },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeIntent(intent)
  }

  private fun consumeIntent(intent: Intent?) {
    if (intent == null) return
    val target = when {
      intent.getBooleanExtra(EXTRA_OPEN_TODAY, false) -> LaunchTarget.TODAY_EXERCISES
      intent.getBooleanExtra(EXTRA_OPEN_PROGRESS, false) -> LaunchTarget.PROGRESS
      else -> LaunchTarget.NONE
    }
    if (target != LaunchTarget.NONE) {
      deepLink = LaunchDeepLink(target = target, token = System.currentTimeMillis())
      intent.removeExtra(EXTRA_OPEN_TODAY)
      intent.removeExtra(EXTRA_OPEN_PROGRESS)
    }
  }

  companion object {
    const val EXTRA_OPEN_TODAY = "extra_open_today"
    const val EXTRA_OPEN_PROGRESS = "extra_open_progress"
  }
}
