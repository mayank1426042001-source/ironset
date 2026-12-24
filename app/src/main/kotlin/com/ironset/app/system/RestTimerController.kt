package com.ironset.app.system

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.domain.model.RestTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Process-wide rest timer controller that keeps the in-app floating dock
 * and the Android lock-screen notification (+15s / Pause / Skip) in exact sync.
 */
class RestTimerController(
  private val context: Context,
  private val sessionManager: SessionManager,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _state = MutableStateFlow(RestTimerState())
  val state: StateFlow<RestTimerState> = _state.asStateFlow()

  private var timerJob: Job? = null

  fun start(exerciseName: String, seconds: Int) {
    if (seconds <= 0) return
    timerJob?.cancel()
    val next = RestTimerState(
      isRunning = true,
      isPaused = false,
      exerciseName = exerciseName,
      totalSeconds = seconds,
      remainingSeconds = seconds,
      finishedTrigger = _state.value.finishedTrigger,
    )
    _state.value = next
    startOrUpdateService(next)
    launchTicker()
  }

  fun adjust(deltaSeconds: Int) {
    val current = _state.value
    if (!current.isVisible) return
    val newRemaining = (current.remainingSeconds + deltaSeconds).coerceAtLeast(0)
    if (newRemaining == 0) {
      finishTimer(current.exerciseName)
      return
    }
    val updated = current.copy(
      totalSeconds = maxOf(current.totalSeconds, newRemaining),
      remainingSeconds = newRemaining,
    )
    _state.value = updated
    RestTimerNotificationHelper.postOngoingIfPermitted(context, updated)
  }

  fun togglePause() {
    val current = _state.value
    if (!current.isVisible) return
    if (current.isPaused) {
      val resumed = current.copy(isPaused = false, isRunning = true)
      _state.value = resumed
      RestTimerNotificationHelper.postOngoingIfPermitted(context, resumed)
      launchTicker()
    } else {
      timerJob?.cancel()
      val paused = current.copy(isPaused = true, isRunning = false)
      _state.value = paused
      RestTimerNotificationHelper.postOngoingIfPermitted(context, paused)
    }
  }

  fun skip() {
    timerJob?.cancel()
    _state.value = RestTimerState(finishedTrigger = _state.value.finishedTrigger)
    stopServiceAndNotification()
  }

  private fun launchTicker() {
    timerJob?.cancel()
    timerJob = scope.launch {
      while (true) {
        delay(1_000L)
        val current = _state.value
        if (!current.isRunning || current.isPaused) break
        val nextSec = current.remainingSeconds - 1
        if (nextSec <= 0) {
          finishTimer(current.exerciseName)
          break
        } else {
          val updated = current.copy(remainingSeconds = nextSec)
          _state.value = updated
          RestTimerNotificationHelper.postOngoingIfPermitted(context, updated)
        }
      }
    }
  }

  private fun finishTimer(exerciseName: String) {
    timerJob?.cancel()
    _state.value = RestTimerState(
      isRunning = false,
      isPaused = false,
      exerciseName = exerciseName,
      totalSeconds = 0,
      remainingSeconds = 0,
      finishedTrigger = System.currentTimeMillis(),
    )
    stopServiceAndNotification()
    scope.launch {
      val playChime = runCatching { sessionManager.restChimeEnabled.first() }.getOrDefault(true)
      RestTimerNotificationHelper.playCompletionChimeAndVibrate(context, playChime)
      RestTimerNotificationHelper.postRestFinishedNotification(context, exerciseName)
    }
  }

  private fun startOrUpdateService(state: RestTimerState) {
    if (!RestTimerNotificationHelper.hasNotificationPermission(context)) return
    val intent = Intent(context, RestTimerService::class.java)
    val startedForeground = runCatching {
      ContextCompat.startForegroundService(context, intent)
    }.isSuccess
    if (!startedForeground) {
      RestTimerNotificationHelper.postOngoingIfPermitted(context, state)
    }
  }

  private fun stopServiceAndNotification() {
    runCatching {
      context.stopService(Intent(context, RestTimerService::class.java))
    }
    RestTimerNotificationHelper.cancelOngoing(context)
  }
}
