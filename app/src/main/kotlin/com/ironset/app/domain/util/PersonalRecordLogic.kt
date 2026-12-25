package com.ironset.app.domain.util

import com.ironset.app.data.local.entity.ExerciseProgressLogEntity
import com.ironset.app.data.local.entity.ExerciseWithSets

enum class SetTagType(val code: String, val badge: String, val label: String) {
  WORKING("WORKING", "", "Working"),
  WARMUP("WARMUP", "W", "Warm-up"),
  DROPSET("DROPSET", "D", "Dropset"),
  FAILURE("FAILURE", "F", "Failure / AMRAP");

  fun next(): SetTagType = when (this) {
    WORKING -> WARMUP
    WARMUP -> DROPSET
    DROPSET -> FAILURE
    FAILURE -> WORKING
  }

  companion object {
    fun from(code: String?, isWarmupFallback: Boolean = false): SetTagType {
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) }?.let { return it }
      return if (isWarmupFallback) WARMUP else WORKING
    }
  }
}

enum class PrKind(val label: String) {
  WEIGHT("Weight PR"),
  EST_1RM("1RM PR"),
  REPS("Rep PR"),
}

data class DetectedPr(
  val exerciseName: String,
  val kind: PrKind,
  val weightKg: Double,
  val reps: Int,
  val estimated1RmKg: Double,
)

/**
 * One-shot celebration event for a freshly detected PR. [id] increments per
 * event so the UI restarts its animation even for an identical repeat PR,
 * and so a stale auto-dismiss can't clear a newer celebration.
 */
data class PrCelebrationEvent(
  val id: Long,
  val pr: DetectedPr,
)

data class PersonalRecordSummary(
  val exerciseName: String,
  val muscleGroup: String,
  val bestWeightKg: Double,
  val bestWeightReps: Int,
  val best1RmKg: Double,
  val best1RmDateIso: String,
  val sessionsLogged: Int,
)

object PersonalRecordLogic {

  /**
   * Evaluates whether a newly completed working set beats the user's prior all-time record
   * for [exerciseName] in [historicalLogs] (ignoring same-date logs so re-toggling doesn't re-trigger).
   */
  fun detectNewPr(
    exerciseName: String,
    weightKg: Double?,
    reps: Int?,
    isWarmup: Boolean,
    currentDateIso: String,
    historicalLogs: List<ExerciseProgressLogEntity>,
  ): DetectedPr? {
    if (isWarmup) return null
    val w = weightKg ?: return null
    val r = reps ?: return null
    if (w <= 0.0 || r <= 0) return null

    val prior = historicalLogs.filter {
      it.exerciseName.equals(exerciseName, ignoreCase = true) &&
        it.dateIso != currentDateIso &&
        it.topWeightKg > 0.0
    }
    if (prior.isEmpty()) return null

    val prevBestWeight = prior.maxOf { it.topWeightKg }
    val prevBest1Rm = prior.maxOf { it.estimated1RmKg }
    val prevBestRepsAtOrAbove = prior.filter { it.topWeightKg >= w - 0.01 }.maxOfOrNull { it.topReps } ?: 0
    val current1Rm = WorkoutLogic.estimate1RmKg(w, r)

    return when {
      w > prevBestWeight + 0.01 -> DetectedPr(exerciseName, PrKind.WEIGHT, w, r, current1Rm)
      current1Rm > prevBest1Rm + 0.49 -> DetectedPr(exerciseName, PrKind.EST_1RM, w, r, current1Rm)
      prevBestRepsAtOrAbove > 0 && r > prevBestRepsAtOrAbove -> DetectedPr(exerciseName, PrKind.REPS, w, r, current1Rm)
      else -> null
    }
  }

  /**
   * Aggregates all-time Personal Records per exercise sorted by peak estimated 1RM descending.
   */
  fun buildTrophyWall(logs: List<ExerciseProgressLogEntity>): List<PersonalRecordSummary> {
    if (logs.isEmpty()) return emptyList()
    return logs
      .filter { it.topWeightKg > 0.0 && it.topReps > 0 }
      .groupBy { it.exerciseName }
      .mapNotNull { (name, items) ->
        val best1RmLog = items.maxByOrNull { it.estimated1RmKg } ?: return@mapNotNull null
        val heaviestLog = items.maxByOrNull { it.topWeightKg * 1000.0 + it.topReps } ?: best1RmLog
        PersonalRecordSummary(
          exerciseName = name,
          muscleGroup = best1RmLog.muscleGroup,
          bestWeightKg = heaviestLog.topWeightKg,
          bestWeightReps = heaviestLog.topReps,
          best1RmKg = best1RmLog.estimated1RmKg,
          best1RmDateIso = best1RmLog.dateIso,
          sessionsLogged = items.map { it.dateIso }.distinct().size,
        )
      }
      .sortedByDescending { it.best1RmKg }
  }
}

object SupersetLogic {
  val AVAILABLE_GROUPS = listOf("A", "B", "C", "D")

  fun nextAvailableGroupLabel(existingExercises: List<ExerciseWithSets>): String {
    val used = existingExercises.mapNotNull { it.exercise.supersetGroupId?.takeIf { g -> g.isNotBlank() } }.toSet()
    return AVAILABLE_GROUPS.firstOrNull { it !in used } ?: "A"
  }

  /**
   * Smart superset rest-timer decision:
   * - If [exercise] is NOT in a superset (or is the only member), always start rest timer.
   * - If [exercise] IS in a superset group with other exercises, check if another exercise in the
   *   same group has fewer completed working sets right now — if so, return that next partner name
   *   so the user moves straight to the partner without starting the rest timer yet!
   * - Once all members in the superset finish the round, return `null` (trigger rest timer!).
   */
  fun nextSupersetPartnerForRound(
    exercise: ExerciseWithSets,
    allDayExercises: List<ExerciseWithSets>,
  ): String? {
    val group = exercise.exercise.supersetGroupId?.takeIf { it.isNotBlank() } ?: return null
    val members = allDayExercises
      .filter { it.exercise.supersetGroupId == group }
      .sortedBy { it.exercise.sortOrder }
    if (members.size <= 1) return null

    val myDone = exercise.completedSetsCount
    val myIndex = members.indexOfFirst { it.exercise.id == exercise.exercise.id }
    if (myIndex < 0) return null

    // Check members AFTER me first (normal A1 -> A2 -> A3 order), then wrap around
    val orderedPeers = members.drop(myIndex + 1) + members.take(myIndex)
    val pendingPeer = orderedPeers.firstOrNull { peer ->
      !peer.exercise.isCompleted && peer.completedSetsCount < myDone
    }
    return pendingPeer?.exercise?.name
  }
}
