package com.ironset.app.domain.model

enum class WeightUnit(val label: String) {
  KG("kg"),
  LBS("lbs"),
}

enum class AppThemeMode(val label: String) {
  DARK("Obsidian Dark"),
  LIGHT("Chalk Light"),
  SYSTEM("System"),
}

enum class MuscleGroup(val label: String) {
  SHOULDERS("Shoulders"),
  CHEST("Chest"),
  BACK("Back"),
  LEGS("Legs"),
  ARMS("Arms"),
  CORE("Core"),
  FULL_BODY("Full Body"),
  CARDIO("Cardio");

  companion object {
    fun fromLabel(label: String): MuscleGroup =
      entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: FULL_BODY
  }
}

data class RestTimerState(
  val isRunning: Boolean = false,
  val isPaused: Boolean = false,
  val exerciseName: String = "",
  val totalSeconds: Int = 0,
  val remainingSeconds: Int = 0,
  val finishedTrigger: Long = 0L,
) {
  val isVisible: Boolean get() = totalSeconds > 0 && (isRunning || isPaused)
  val progress: Float get() = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds.toFloat() else 0f
}
