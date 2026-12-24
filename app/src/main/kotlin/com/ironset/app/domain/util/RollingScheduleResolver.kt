package com.ironset.app.domain.util

import java.time.LocalDate

data class RollingScheduleState(
  val skippedDatesIso: Set<String> = emptySet(),
  val restSkipSteps: Map<String, Int> = emptyMap(),
) {
  val isEmpty: Boolean get() = skippedDatesIso.isEmpty() && restSkipSteps.isEmpty()
}

data class ResolvedDatePlan(
  val date: LocalDate,
  val slotIndex: Int,
  val isSkippedRest: Boolean,
  val isEffectiveRest: Boolean,
)

/**
 * Pure, deterministic continuous-rolling schedule resolver.
 *
 * Skipping a specific calendar date (e.g. Wed Dec 23) turns ONLY that single date into Rest
 * and shifts every workout & rest slot from the next day (Dec 24) onward forward by +1 day,
 * without mutating the underlying 7-day base split or earlier occurrences of that weekday.
 *
 * Conversely, converting any rest date into a workout day pulls that date and every following
 * date forward to the next training slot so the entire schedule stays seamlessly aligned.
 */
object RollingScheduleResolver {

  fun resolve(
    date: LocalDate,
    restSlotIndices: Set<Int>,
    state: RollingScheduleState,
  ): ResolvedDatePlan {
    val iso = date.toString() // ISO YYYY-MM-DD sorts identically to LocalDate
    val skipsBefore = state.skippedDatesIso.count { it < iso }
    val advancesOnOrBefore = state.restSkipSteps.entries.sumOf { (k, v) -> if (k <= iso) v else 0 }
    val baseWeekday = (date.dayOfWeek.value - 1).coerceIn(0, 6)
    val slotIndex = Math.floorMod(baseWeekday - skipsBefore + advancesOnOrBefore, 7)
    val isSkipped = iso in state.skippedDatesIso
    val isEffectiveRest = isSkipped || slotIndex in restSlotIndices
    return ResolvedDatePlan(
      date = date,
      slotIndex = slotIndex,
      isSkippedRest = isSkipped,
      isEffectiveRest = isEffectiveRest,
    )
  }

  /**
   * Skips the workout on [date]: marks only [date] as Rest and moves all future workouts +1 day.
   * If [date] was previously converted from Rest -> Workout, simply reverts that conversion cleanly.
   */
  fun skipWorkoutDate(
    date: LocalDate,
    state: RollingScheduleState,
  ): RollingScheduleState {
    val iso = date.toString()
    if (iso in state.restSkipSteps) {
      return state.copy(restSkipSteps = state.restSkipSteps - iso)
    }
    return state.copy(skippedDatesIso = state.skippedDatesIso + iso)
  }

  /**
   * Converts a rest day on [date] into a workout day and adjusts every following day accordingly.
   * - If [date] was previously skipped, removes the skip so [date] and future days snap back.
   * - If [date] is a scheduled rest slot, advances the rolling offset to the next training slot.
   */
  fun makeRestDayWorkout(
    date: LocalDate,
    restSlotIndices: Set<Int>,
    state: RollingScheduleState,
  ): RollingScheduleState {
    val iso = date.toString()
    if (iso in state.skippedDatesIso) {
      return state.copy(skippedDatesIso = state.skippedDatesIso - iso)
    }
    val current = resolve(date, restSlotIndices, state)
    if (!current.isEffectiveRest) return state

    val step = (1..6).firstOrNull { offset ->
      Math.floorMod(current.slotIndex + offset, 7) !in restSlotIndices
    } ?: return state

    val updatedSteps = state.restSkipSteps.toMutableMap()
    updatedSteps[iso] = (updatedSteps[iso] ?: 0) + step
    return state.copy(restSkipSteps = updatedSteps)
  }

  fun encodeSkippedDates(dates: Set<String>): String =
    dates.asSequence().filter { it.length == 10 }.sorted().joinToString(",")

  fun decodeSkippedDates(raw: String?): Set<String> =
    raw.orEmpty()
      .split(',')
      .map { it.trim() }
      .filter { it.length == 10 }
      .toSet()

  fun encodeRestSkipSteps(steps: Map<String, Int>): String =
    steps.entries
      .filter { it.key.length == 10 && it.value > 0 }
      .sortedBy { it.key }
      .joinToString(",") { "${it.key}:${it.value}" }

  fun decodeRestSkipSteps(raw: String?): Map<String, Int> =
    raw.orEmpty()
      .split(',')
      .mapNotNull { entry ->
        val parts = entry.trim().split(':')
        if (parts.size == 2 && parts[0].length == 10) {
          val v = parts[1].toIntOrNull()
          if (v != null && v > 0) parts[0] to v else null
        } else {
          null
        }
      }
      .toMap()
}
