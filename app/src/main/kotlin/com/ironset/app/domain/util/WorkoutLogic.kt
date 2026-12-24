package com.ironset.app.domain.util

import com.ironset.app.domain.model.WeightUnit
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

object WorkoutLogic {
  private const val KG_TO_LBS = 2.20462

  private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

  fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

  fun shouldExerciseBeCompleted(setCompletions: List<Boolean>): Boolean =
    setCompletions.isNotEmpty() && setCompletions.all { it }

  fun shouldDayBeCompleted(isRestDay: Boolean, exerciseCompletions: List<Boolean>): Boolean =
    !isRestDay && exerciseCompletions.isNotEmpty() && exerciseCompletions.all { it }

  /** Epley estimated 1RM formula (standard strength-tracking metric). */
  fun estimate1RmKg(weightKg: Double, reps: Int): Double {
    if (weightKg <= 0.0 || reps <= 0) return 0.0
    if (reps == 1) return weightKg
    return roundToHalf(weightKg * (1.0 + reps / 30.0))
  }

  /** Suggests a 2.5–5% load bump rounded to practical gym increments (2.5 kg or 5 lbs). */
  fun suggestedDoubleProgressionBump(unit: WeightUnit): String =
    when (unit) {
      WeightUnit.KG -> "+2.5 kg"
      WeightUnit.LBS -> "+5 lbs"
    }

  /** Deload week weight suggestion (~15% lighter, rounded to 0.5). */
  fun deloadWeightKg(weightKg: Double): Double = roundToHalf(weightKg * 0.85)

  /** Calculates current training streak in consecutive active days or weeks from ISO dates. */
  fun computeCurrentStreakDays(loggedDatesIso: Set<String>, today: LocalDate = LocalDate.now()): Int {
    if (loggedDatesIso.isEmpty()) return 0
    val parsed = loggedDatesIso.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
    var cursor = if (today in parsed) today else today.minusDays(1)
    if (cursor !in parsed) return 0
    var streak = 0
    while (cursor in parsed) {
      streak++
      cursor = cursor.minusDays(1)
    }
    return streak
  }

  fun formatRestDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
  }

  fun formatRestChip(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return if (safe < 60) {
      "${safe}s"
    } else if (safe % 60 == 0) {
      "${safe / 60}m"
    } else {
      "${safe / 60}m ${safe % 60}s"
    }
  }

  fun kgToDisplay(weightKg: Double, unit: WeightUnit): Double =
    when (unit) {
      WeightUnit.KG -> roundToHalf(weightKg)
      WeightUnit.LBS -> roundToHalf(weightKg * KG_TO_LBS)
    }

  fun displayToKg(displayWeight: Double, unit: WeightUnit): Double =
    when (unit) {
      WeightUnit.KG -> displayWeight
      WeightUnit.LBS -> displayWeight / KG_TO_LBS
    }

  fun formatNumber(value: Double): String {
    val rounded = roundToHalf(value)
    return if (abs(rounded - rounded.roundToInt()) < 0.01) {
      rounded.roundToInt().toString()
    } else {
      "%.1f".format(rounded)
    }
  }

  fun formatWeightWithUnit(weightKg: Double, unit: WeightUnit): String =
    "${formatNumber(kgToDisplay(weightKg, unit))} ${unit.label}"

  private fun roundToHalf(value: Double): Double = (value * 2.0).roundToInt() / 2.0

  fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex == toIndex || fromIndex !in items.indices || toIndex !in items.indices) return items
    val mutable = items.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return mutable
  }
}
