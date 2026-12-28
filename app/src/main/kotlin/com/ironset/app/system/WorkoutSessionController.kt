package com.ironset.app.system

import android.os.SystemClock
import com.ironset.app.domain.util.DetectedPr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LiveWorkoutSessionState(
  val isActive: Boolean = false,
  val isPaused: Boolean = false,
  val dateIso: String = "",
  val splitLabel: String = "",
  val elapsedSeconds: Int = 0,
  val sessionPrs: List<DetectedPr> = emptyList(),
)

data class CompletedSessionSummary(
  val dateIso: String,
  val dayTitle: String,
  val splitLabel: String,
  val durationSeconds: Int,
  val exercisesCompleted: Int,
  val totalExercises: Int,
  val workingSetsCompleted: Int,
  val totalVolumeKg: Double,
  val streakDays: Int,
  val prsHit: List<DetectedPr>,
)

/**
 * Isolated live workout session controller (1-second elapsed ticks ONLY recompose
 * the slim live session banner, never the Exercise LazyColumn).
 * Uses monotonic elapsedRealtime deltas so the clock stays accurate across Doze/sleep.
 */
class WorkoutSessionController(
  private val clockMs: () -> Long = {
    try {
      SystemClock.elapsedRealtime()
    } catch (_: Throwable) {
      System.currentTimeMillis()
    }
  },
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var tickJob: Job? = null
  private var accumulatedMs: Long = 0L
  private var resumedAtMs: Long = 0L

  private val _state = MutableStateFlow(LiveWorkoutSessionState())
  val state: StateFlow<LiveWorkoutSessionState> = _state.asStateFlow()

  private fun currentElapsedSeconds(paused: Boolean): Int {
    val totalMs = if (paused) {
      accumulatedMs
    } else {
      accumulatedMs + (clockMs() - resumedAtMs).coerceAtLeast(0L)
    }
    return (totalMs / 1_000L).toInt().coerceAtLeast(0)
  }

  fun start(dateIso: String, splitLabel: String) {
    tickJob?.cancel()
    accumulatedMs = 0L
    resumedAtMs = clockMs()
    _state.value = LiveWorkoutSessionState(
      isActive = true,
      isPaused = false,
      dateIso = dateIso,
      splitLabel = splitLabel,
      elapsedSeconds = 0,
      sessionPrs = emptyList(),
    )
    startTicker()
  }

  fun togglePause() {
    val cur = _state.value
    if (!cur.isActive) return
    val nextPaused = !cur.isPaused
    if (nextPaused) {
      accumulatedMs += (clockMs() - resumedAtMs).coerceAtLeast(0L)
      tickJob?.cancel()
      _state.update { it.copy(isPaused = true, elapsedSeconds = (accumulatedMs / 1_000L).toInt()) }
    } else {
      resumedAtMs = clockMs()
      _state.update { it.copy(isPaused = false) }
      startTicker()
    }
  }

  fun recordPr(pr: DetectedPr) {
    if (!_state.value.isActive) return
    _state.update { cur ->
      val deduped = cur.sessionPrs.filterNot {
        it.exerciseName.equals(pr.exerciseName, ignoreCase = true) && it.kind == pr.kind
      }
      cur.copy(sessionPrs = deduped + pr)
    }
  }

  fun finish(): LiveWorkoutSessionState {
    tickJob?.cancel()
    val cur = _state.value
    val snapshot = if (cur.isActive) {
      cur.copy(elapsedSeconds = currentElapsedSeconds(cur.isPaused))
    } else {
      cur
    }
    accumulatedMs = 0L
    resumedAtMs = 0L
    _state.value = LiveWorkoutSessionState()
    return snapshot
  }

  fun cancel() {
    tickJob?.cancel()
    accumulatedMs = 0L
    resumedAtMs = 0L
    _state.value = LiveWorkoutSessionState()
  }

  private fun startTicker() {
    tickJob?.cancel()
    tickJob = scope.launch {
      while (true) {
        delay(500L)
        _state.update { cur ->
          if (!cur.isActive || cur.isPaused) return@update cur
          val sec = currentElapsedSeconds(paused = false)
          if (sec != cur.elapsedSeconds) cur.copy(elapsedSeconds = sec) else cur
        }
      }
    }
  }

  companion object {
    fun formatElapsed(seconds: Int): String {
      val safe = seconds.coerceAtLeast(0)
      val hrs = safe / 3600
      val mins = (safe % 3600) / 60
      val secs = safe % 60
      return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
    }
  }
}
