package com.ironset.app.system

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
 */
class WorkoutSessionController {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var tickJob: Job? = null

  private val _state = MutableStateFlow(LiveWorkoutSessionState())
  val state: StateFlow<LiveWorkoutSessionState> = _state.asStateFlow()

  fun start(dateIso: String, splitLabel: String) {
    tickJob?.cancel()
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
    _state.update { it.copy(isPaused = nextPaused) }
    if (nextPaused) {
      tickJob?.cancel()
    } else {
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
    val snapshot = _state.value
    _state.value = LiveWorkoutSessionState()
    return snapshot
  }

  fun cancel() {
    tickJob?.cancel()
    _state.value = LiveWorkoutSessionState()
  }

  private fun startTicker() {
    tickJob?.cancel()
    tickJob = scope.launch {
      while (true) {
        delay(1_000L)
        _state.update { cur ->
          if (cur.isActive && !cur.isPaused) cur.copy(elapsedSeconds = cur.elapsedSeconds + 1) else cur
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
