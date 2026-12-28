package com.ironset.app.domain.util

import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.WorkoutDayEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class CalendarDateScope {
  PAST_WEEK,
  CURRENT_WEEK,
  FUTURE_WEEK,
}

enum class WorkoutDayActionMode {
  REST,
  TODAY_READY,
  TODAY_COMPLETED,
  PAST_LOG_MISSED,
  PAST_COMPLETED,
  FUTURE_PLANNED,
}

/**
 * Pure, deterministic weekly-cycle & calendar-date classification helpers.
 *
 * IronSet uses Monday–Sunday ISO weeks for the live 7-day workout deck.
 * These helpers determine:
 * - When a new ISO week has started (triggering automatic archive + checkmark reset)
 * - Whether an existing user upgrading from a pre-rollover build has stale checkmarks from last week
 * - Whether a saved program snapshot belongs to the current week or an older week
 * - Whether any calendar date falls in a past week, current week, or future week
 */
object WeeklyCycleLogic {

  fun weekStartDate(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)

  fun weekStartIso(date: LocalDate): String = weekStartDate(date).toString()

  fun weekEndDate(date: LocalDate): LocalDate = weekStartDate(date).plusDays(6)

  fun currentWeekDates(today: LocalDate): List<LocalDate> {
    val monday = weekStartDate(today)
    return List(7) { monday.plusDays(it.toLong()) }
  }

  fun classifyDate(date: LocalDate, today: LocalDate): CalendarDateScope {
    val monday = weekStartDate(today)
    val sunday = monday.plusDays(6)
    return when {
      date.isBefore(monday) -> CalendarDateScope.PAST_WEEK
      date.isAfter(sunday) -> CalendarDateScope.FUTURE_WEEK
      else -> CalendarDateScope.CURRENT_WEEK
    }
  }

  fun resolveDayActionMode(
    targetDate: LocalDate,
    today: LocalDate,
    isEffectiveRest: Boolean,
    isCompleted: Boolean,
  ): WorkoutDayActionMode = when {
    isEffectiveRest -> WorkoutDayActionMode.REST
    targetDate.isAfter(today) -> WorkoutDayActionMode.FUTURE_PLANNED
    targetDate.isBefore(today) -> if (isCompleted) WorkoutDayActionMode.PAST_COMPLETED else WorkoutDayActionMode.PAST_LOG_MISSED
    isCompleted -> WorkoutDayActionMode.TODAY_COMPLETED
    else -> WorkoutDayActionMode.TODAY_READY
  }

  /**
   * Returns true if the user's live weekly slots belong to a previous week and must be rolled over.
   *
   * Handles both steady-state week boundaries (`storedWeekStartIso < currentWeekStartIso`)
   * AND first-launch migration from older builds where `storedWeekStartIso` was never stored yet:
   * if any day has a `sessionDateIso` or `completedAt` from before this week's Monday, OR if
   * days later in the week than `today` already have completed exercises/sets (e.g. today is Monday
   * and Tue–Sat still have last week's checkmarks), rollover triggers automatically.
   */
  fun needsWeeklyRollover(
    storedWeekStartIso: String?,
    today: LocalDate,
    days: List<DayWithExercises>,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): Boolean {
    val currentWeekStart = weekStartDate(today)
    val currentWeekIso = currentWeekStart.toString()

    if (!storedWeekStartIso.isNullOrBlank()) {
      return storedWeekStartIso < currentWeekIso
    }

    // Legacy upgrade detection (no storedWeekStartIso persisted yet)
    val todayIndex = (today.dayOfWeek.value - 1).coerceIn(0, 6)
    for (dayItem in days) {
      val day = dayItem.day
      val hasAnyProgress = day.isCompleted ||
        dayItem.exercises.any { ex -> ex.exercise.isCompleted || ex.sets.any { it.isCompleted } }
      if (!hasAnyProgress) continue

      val stampedDate = day.sessionDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
      if (stampedDate != null && stampedDate.isBefore(currentWeekStart)) {
        return true
      }

      val completedAt = day.completedAt
      if (completedAt != null && completedAt > 0L) {
        val completedDate = Instant.ofEpochMilli(completedAt).atZone(zoneId).toLocalDate()
        if (completedDate.isBefore(currentWeekStart)) {
          return true
        }
      }

      // If a later weekday in the week already has checkmarks (e.g. today is Monday and Wed is done),
      // those checkmarks can only have come from a previous week.
      if (day.dayIndex > todayIndex) {
        return true
      }
    }
    return false
  }

  /**
   * Returns true if a saved program snapshot was updated during the same ISO week as [today].
   * Snapshots from older weeks restore weights/edits/notes cleanly while resetting stale checkmarks.
   */
  fun isSnapshotFromCurrentWeek(
    snapshotUpdatedAtMs: Long,
    today: LocalDate,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): Boolean {
    if (snapshotUpdatedAtMs <= 0L) return false
    val snapDate = Instant.ofEpochMilli(snapshotUpdatedAtMs).atZone(zoneId).toLocalDate()
    return weekStartDate(snapDate) == weekStartDate(today)
  }

  /**
   * Infers the best historical date (strictly before current week's Monday) to archive an unarchived
   * session from the previous week before wiping its checkmarks during weekly rollover.
   */
  fun inferPreviousWeekDateForDay(
    day: WorkoutDayEntity,
    storedWeekStartIso: String?,
    today: LocalDate,
    restSlotIndices: Set<Int>,
    rollingSchedule: RollingScheduleState,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): LocalDate {
    val currentWeekStart = weekStartDate(today)

    val stamped = day.sessionDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    if (stamped != null && stamped.isBefore(currentWeekStart)) {
      return stamped
    }

    val completedAt = day.completedAt
    if (completedAt != null && completedAt > 0L) {
      val completedDate = Instant.ofEpochMilli(completedAt).atZone(zoneId).toLocalDate()
      if (completedDate.isBefore(currentWeekStart)) {
        return completedDate
      }
    }

    val prevWeekStart = storedWeekStartIso
      ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
      ?.takeIf { it.isBefore(currentWeekStart) }
      ?: currentWeekStart.minusWeeks(1)

    // Match which date in that previous week resolved to this slot under the rolling schedule
    val matchedDate = (0L..6L).map { prevWeekStart.plusDays(it) }.firstOrNull { date ->
      val plan = RollingScheduleResolver.resolve(date, restSlotIndices, rollingSchedule)
      !plan.isEffectiveRest && plan.slotIndex == day.dayIndex
    }
    return matchedDate ?: prevWeekStart.plusDays(day.dayIndex.coerceIn(0, 6).toLong())
  }
}
