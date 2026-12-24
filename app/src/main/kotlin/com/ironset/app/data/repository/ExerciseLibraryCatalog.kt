package com.ironset.app.data.repository

import com.ironset.app.domain.model.MuscleGroup

data class LibraryExercise(
  val name: String,
  val muscleGroup: MuscleGroup,
  val equipment: String,
  val defaultSets: Int,
  val repRangeMin: Int,
  val repRangeMax: Int,
  val restSeconds: Int,
  val targetRir: Int = 1,
  val imagePath: String? = null,
  val videoUrl: String? = null,
  val altName: String? = null,
  val altVideoUrl: String? = null,
  val notes: String? = null,
)

/**
 * Searchable offline catalog of 105+ hypertrophy, strength & conditioning exercises.
 * Automatically merges all 35 illustrated PDF guide movements with 70+ classic gym variations.
 */
object ExerciseLibraryCatalog {

  private fun ex(
    name: String,
    muscle: MuscleGroup,
    equipment: String,
    sets: Int,
    minReps: Int,
    maxReps: Int,
    restSec: Int,
    rir: Int = 1,
    alt: String? = null,
    notes: String? = null,
  ): LibraryExercise = LibraryExercise(
    name = name,
    muscleGroup = muscle,
    equipment = equipment,
    defaultSets = sets,
    repRangeMin = minReps,
    repRangeMax = maxReps,
    restSeconds = restSec,
    targetRir = rir,
    altName = alt,
    notes = notes,
  )

  private fun inferEquipment(name: String): String {
    val n = name.lowercase()
    return when {
      "barbell" in n || "ez-bar" in n || "rdl" in n -> "Barbell"
      "dumbbell" in n || "db" in n -> "Dumbbell"
      "cable" in n || "rope" in n || "pulldown" in n -> "Cable"
      "machine" in n || "pec deck" in n || "hack squat" in n || "leg press" in n || "leg curl" in n || "leg extension" in n || "smith" in n -> "Machine"
      "pull-up" in n || "dip" in n || "hanging" in n -> "Bodyweight"
      else -> "Gym"
    }
  }

  val allExercises: List<LibraryExercise> by lazy {
    val fromGuide = DefaultHypertrophyProgram.weeklyPlan
      .flatMap { it.exercises }
      .distinctBy { it.name.lowercase() }
      .map { spec ->
        LibraryExercise(
          name = spec.name,
          muscleGroup = MuscleGroup.fromLabel(spec.muscleGroup),
          equipment = inferEquipment(spec.name),
          defaultSets = spec.targetSets,
          repRangeMin = spec.repRangeMin,
          repRangeMax = spec.repRangeMax,
          restSeconds = spec.restSeconds,
          targetRir = spec.targetRir,
          imagePath = spec.assetImageUri,
          videoUrl = spec.videoUrl,
          altName = spec.altName,
          altVideoUrl = spec.altVideoUrl,
          notes = spec.notes,
        )
      }

    val guideNames = fromGuide.map { it.name.lowercase() }.toSet()

    val extras = listOf(
      // CHEST
      ex("Flat Dumbbell Bench Press", MuscleGroup.CHEST, "Dumbbell", 3, 8, 12, 150, 2, "Flat Barbell Bench Press", "Retract scapulae, lower dumbbells deep with a 45° elbow tuck."),
      ex("Smith Machine Incline Press", MuscleGroup.CHEST, "Machine", 3, 8, 12, 150, 1, "Incline Dumbbell Press (30°)"),
      ex("Machine Chest Press", MuscleGroup.CHEST, "Machine", 3, 8, 12, 120, 1, "Flat Dumbbell Bench Press"),
      ex("Decline Barbell Bench Press", MuscleGroup.CHEST, "Barbell", 3, 6, 10, 150, 2, "Weighted Chest Dips"),
      ex("Weighted Chest Dips", MuscleGroup.CHEST, "Bodyweight", 3, 8, 12, 120, 1, "Decline Barbell Bench Press", "Lean torso forward ~25° to bias lower pecs."),
      ex("Low-to-High Cable Fly", MuscleGroup.CHEST, "Cable", 3, 12, 15, 90, 1, "Incline Dumbbell Fly"),
      ex("High-to-Low Cable Crossover", MuscleGroup.CHEST, "Cable", 3, 12, 15, 90, 1, "Pec Deck Fly"),
      ex("Deficit Push-Ups", MuscleGroup.CHEST, "Bodyweight", 3, 12, 20, 90, 1, "Flat Dumbbell Bench Press"),
      ex("Dumbbell Pullover", MuscleGroup.CHEST, "Dumbbell", 3, 10, 15, 90, 1, "Straight-Arm Cable Pulldown"),
      ex("Converging Incline Press Machine", MuscleGroup.CHEST, "Machine", 3, 8, 12, 120, 1, "Incline Dumbbell Press (30°)"),

      // BACK
      ex("Bent-Over Barbell Row", MuscleGroup.BACK, "Barbell", 3, 6, 10, 150, 2, "Chest-Supported T-Bar / Machine Row"),
      ex("Pendlay Row", MuscleGroup.BACK, "Barbell", 3, 5, 8, 180, 2, "Bent-Over Barbell Row"),
      ex("Chin-Up (Underhand)", MuscleGroup.BACK, "Bodyweight", 3, 6, 10, 150, 1, "Neutral-Grip Lat Pulldown"),
      ex("Wide-Grip Lat Pulldown", MuscleGroup.BACK, "Cable", 3, 8, 12, 120, 1, "Weighted Pull-Up / Lat Pulldown"),
      ex("Single-Arm Dumbbell Row", MuscleGroup.BACK, "Dumbbell", 3, 8, 12, 105, 1, "Single-Arm Cable / DB Row"),
      ex("Meadows Row", MuscleGroup.BACK, "Barbell", 3, 8, 12, 120, 1, "Single-Arm Dumbbell Row"),
      ex("Seal Row (Chest-Supported DB)", MuscleGroup.BACK, "Dumbbell", 3, 8, 12, 120, 1, "Chest-Supported T-Bar / Machine Row"),
      ex("Seated Cable Row (Wide Grip)", MuscleGroup.BACK, "Cable", 3, 10, 12, 120, 1, "Chest-Supported T-Bar / Machine Row"),
      ex("Rack Pull (Below Knee)", MuscleGroup.BACK, "Barbell", 3, 5, 8, 180, 2, "Back Extension (Weighted)"),
      ex("Back Extension (45° Weighted)", MuscleGroup.BACK, "Bodyweight", 3, 10, 15, 90, 1, "Romanian Deadlift (RDL)"),
      ex("Barbell Shrug", MuscleGroup.BACK, "Barbell", 3, 10, 15, 90, 1, "Dumbbell Shrug"),
      ex("Dumbbell Shrug", MuscleGroup.BACK, "Dumbbell", 3, 12, 15, 90, 1, "Barbell Shrug"),
      ex("Assisted Pull-Up Machine", MuscleGroup.BACK, "Machine", 3, 8, 12, 120, 1, "Wide-Grip Lat Pulldown"),
      ex("Inverted Bodyweight Row", MuscleGroup.BACK, "Bodyweight", 3, 10, 15, 90, 1, "Seated Cable Row (Wide Grip)"),

      // SHOULDERS
      ex("Standing Barbell Overhead Press", MuscleGroup.SHOULDERS, "Barbell", 3, 5, 8, 180, 2, "Seated DB Overhead Press"),
      ex("Arnold Press", MuscleGroup.SHOULDERS, "Dumbbell", 3, 8, 12, 120, 1, "Seated DB Overhead Press"),
      ex("Machine Shoulder Press", MuscleGroup.SHOULDERS, "Machine", 3, 8, 12, 120, 1, "Seated DB Overhead Press"),
      ex("Dumbbell Lateral Raise", MuscleGroup.SHOULDERS, "Dumbbell", 4, 12, 15, 75, 0, "Cable Lateral Raise"),
      ex("Machine Lateral Raise", MuscleGroup.SHOULDERS, "Machine", 4, 12, 15, 75, 0, "Cable Lateral Raise"),
      ex("Leaning Single-Arm DB Lateral Raise", MuscleGroup.SHOULDERS, "Dumbbell", 3, 12, 15, 75, 0, "Cable Lateral Raise"),
      ex("Rope Face Pull", MuscleGroup.SHOULDERS, "Cable", 3, 15, 20, 75, 1, "Rear Delt Reverse Pec Deck", "Pull toward forehead with external rotation at top."),
      ex("Bent-Over DB Rear Delt Fly", MuscleGroup.SHOULDERS, "Dumbbell", 3, 12, 18, 75, 1, "Rear Delt Reverse Pec Deck"),
      ex("Cable Rear Delt Cross-Pull", MuscleGroup.SHOULDERS, "Cable", 3, 12, 15, 75, 1, "Rear Delt Reverse Pec Deck"),
      ex("EZ-Bar Upright Row", MuscleGroup.SHOULDERS, "Barbell", 3, 10, 15, 90, 1, "Cable Lateral Raise"),
      ex("Dumbbell Front Raise", MuscleGroup.SHOULDERS, "Dumbbell", 3, 10, 15, 75, 1, "Seated DB Overhead Press"),

      // LEGS
      ex("Barbell Back Squat", MuscleGroup.LEGS, "Barbell", 3, 5, 8, 180, 2, "Hack Squat / Barbell Back Squat"),
      ex("Front Squat", MuscleGroup.LEGS, "Barbell", 3, 6, 10, 180, 2, "Hack Squat / Barbell Back Squat"),
      ex("Goblet Squat (Heels Elevated)", MuscleGroup.LEGS, "Dumbbell", 3, 10, 15, 105, 1, "Bulgarian Split Squat"),
      ex("Pendulum Squat", MuscleGroup.LEGS, "Machine", 3, 8, 12, 150, 1, "Hack Squat / Barbell Back Squat"),
      ex("Smith Machine Squat", MuscleGroup.LEGS, "Machine", 3, 8, 12, 150, 1, "Hack Squat / Barbell Back Squat"),
      ex("Conventional Deadlift", MuscleGroup.LEGS, "Barbell", 3, 3, 6, 210, 2, "Romanian Deadlift (RDL)"),
      ex("Sumo Deadlift", MuscleGroup.LEGS, "Barbell", 3, 4, 6, 210, 2, "Conventional Deadlift"),
      ex("Dumbbell Romanian Deadlift", MuscleGroup.LEGS, "Dumbbell", 3, 8, 12, 120, 1, "Romanian Deadlift (RDL)"),
      ex("Dumbbell Walking Lunge", MuscleGroup.LEGS, "Dumbbell", 3, 10, 14, 120, 1, "Bulgarian Split Squat"),
      ex("Reverse Lunge (DB or Smith)", MuscleGroup.LEGS, "Dumbbell", 3, 8, 12, 120, 1, "Bulgarian Split Squat"),
      ex("Step-Up (High Box)", MuscleGroup.LEGS, "Dumbbell", 3, 10, 12, 105, 1, "Bulgarian Split Squat"),
      ex("Glute Kickback (Cable)", MuscleGroup.LEGS, "Cable", 3, 12, 15, 75, 1, "Hip Thrust (Barbell / Machine)"),
      ex("Hip Adductor Machine", MuscleGroup.LEGS, "Machine", 3, 12, 15, 75, 1, "Bulgarian Split Squat"),
      ex("Hip Abductor Machine", MuscleGroup.LEGS, "Machine", 3, 12, 18, 75, 1, "Glute Kickback (Cable)"),
      ex("Nordic Hamstring Curl", MuscleGroup.LEGS, "Bodyweight", 3, 6, 10, 120, 1, "Lying Leg Curl"),
      ex("Leg Press Calf Raise", MuscleGroup.LEGS, "Machine", 4, 10, 15, 75, 0, "Standing Calf Raise"),
      ex("Single-Leg Dumbbell Calf Raise", MuscleGroup.LEGS, "Dumbbell", 3, 12, 15, 60, 0, "Standing Calf Raise"),

      // ARMS
      ex("Barbell Bicep Curl", MuscleGroup.ARMS, "Barbell", 3, 8, 12, 90, 1, "EZ-Bar Preacher Curl"),
      ex("Alternating Dumbbell Curl", MuscleGroup.ARMS, "Dumbbell", 3, 10, 12, 75, 1, "Incline Dumbbell Curl"),
      ex("Spider Curl (DB or EZ-Bar)", MuscleGroup.ARMS, "Dumbbell", 3, 10, 14, 75, 0, "EZ-Bar Preacher Curl"),
      ex("Concentration Curl", MuscleGroup.ARMS, "Dumbbell", 3, 10, 15, 60, 0, "Single-Arm Cable Curl"),
      ex("Bayesian Cable Curl", MuscleGroup.ARMS, "Cable", 3, 10, 15, 75, 0, "Incline Dumbbell Curl", "Face away from low cable for peak long-head stretch."),
      ex("Reverse EZ-Bar Curl", MuscleGroup.ARMS, "Barbell", 3, 12, 15, 60, 1, "Hammer Curl (DB or Rope)"),
      ex("Wrist Curl (Dumbbell or Cable)", MuscleGroup.ARMS, "Dumbbell", 3, 15, 20, 60, 0, "Reverse EZ-Bar Curl"),
      ex("Straight-Bar Triceps Pushdown", MuscleGroup.ARMS, "Cable", 3, 10, 14, 75, 1, "Rope Triceps Pushdown"),
      ex("Rope Triceps Pushdown", MuscleGroup.ARMS, "Cable", 3, 10, 15, 75, 1, "Straight-Bar Triceps Pushdown"),
      ex("Single-Arm Cable Triceps Pushdown", MuscleGroup.ARMS, "Cable", 3, 10, 15, 75, 0, "Rope Triceps Pushdown"),
      ex("Close-Grip Barbell Bench Press", MuscleGroup.ARMS, "Barbell", 3, 6, 10, 150, 2, "JM Press"),
      ex("Triceps Dip (Upright)", MuscleGroup.ARMS, "Bodyweight", 3, 8, 12, 120, 1, "Close-Grip Barbell Bench Press"),
      ex("Overhead Dumbbell Triceps Extension", MuscleGroup.ARMS, "Dumbbell", 3, 10, 14, 90, 1, "Overhead Cable Triceps Extension"),
      ex("JM Press (Smith or Barbell)", MuscleGroup.ARMS, "Barbell", 3, 8, 12, 120, 1, "EZ-Bar Skullcrusher"),

      // CORE
      ex("Ab Wheel Rollout", MuscleGroup.CORE, "Bodyweight", 3, 8, 15, 90, 1, "Cable Crunch"),
      ex("Decline Weighted Crunch", MuscleGroup.CORE, "Bodyweight", 3, 12, 18, 75, 1, "Cable Crunch"),
      ex("Captain's Chair Knee Raise", MuscleGroup.CORE, "Bodyweight", 3, 12, 18, 75, 1, "Hanging Leg Raise"),
      ex("Pallof Press (Cable)", MuscleGroup.CORE, "Cable", 3, 12, 15, 60, 1, "Cable Woodchopper"),
      ex("Cable Woodchopper", MuscleGroup.CORE, "Cable", 3, 12, 15, 60, 1, "Pallof Press (Cable)"),
      ex("Weighted Plank (Seconds)", MuscleGroup.CORE, "Bodyweight", 3, 45, 60, 60, 1, "Ab Wheel Rollout"),
      ex("Hollow Body Hold", MuscleGroup.CORE, "Bodyweight", 3, 30, 45, 60, 1, "Hanging Leg Raise"),
      ex("Dead Bug (Controlled)", MuscleGroup.CORE, "Bodyweight", 3, 10, 16, 60, 1, "Hollow Body Hold"),

      // FULL BODY
      ex("Kettlebell Swing", MuscleGroup.FULL_BODY, "Gym", 4, 15, 20, 75, 1, "Romanian Deadlift (RDL)"),
      ex("Farmer's Carry (Heavy DB)", MuscleGroup.FULL_BODY, "Dumbbell", 3, 30, 45, 90, 1, "Barbell Shrug"),
      ex("Trap Bar Deadlift", MuscleGroup.FULL_BODY, "Barbell", 3, 5, 8, 180, 2, "Conventional Deadlift"),
      ex("Sled Push / Prowler", MuscleGroup.FULL_BODY, "Machine", 4, 20, 30, 90, 1, "Farmer's Carry (Heavy DB)"),
      ex("Dumbbell Thruster", MuscleGroup.FULL_BODY, "Dumbbell", 3, 10, 12, 105, 1, "Goblet Squat (Heels Elevated)"),
      ex("Turkish Get-Up", MuscleGroup.FULL_BODY, "Gym", 3, 3, 5, 90, 2, "Pallof Press (Cable)"),

      // CARDIO
      ex("Incline Treadmill Walk (12% / 3 mph)", MuscleGroup.CARDIO, "Machine", 1, 20, 30, 0, 2, "StairMaster Climb", "Low-impact Zone 2 recovery & step target."),
      ex("StairMaster Climb", MuscleGroup.CARDIO, "Machine", 1, 15, 25, 0, 2, "Incline Treadmill Walk (12% / 3 mph)"),
      ex("Rowing Ergometer (Zone 2)", MuscleGroup.CARDIO, "Machine", 1, 15, 20, 0, 2, "Assault / Air Bike Intervals"),
      ex("Assault / Air Bike Intervals", MuscleGroup.CARDIO, "Machine", 6, 30, 30, 60, 1, "Rowing Ergometer (Zone 2)"),
      ex("Stationary Bike (Zone 2)", MuscleGroup.CARDIO, "Machine", 1, 25, 35, 0, 2, "Incline Treadmill Walk (12% / 3 mph)"),
      ex("Jump Rope Conditioning", MuscleGroup.CARDIO, "Gym", 5, 60, 90, 45, 1, "Assault / Air Bike Intervals"),
    ).filter { it.name.lowercase() !in guideNames }

    fromGuide + extras
  }

  fun search(query: String, muscleFilter: MuscleGroup? = null): List<LibraryExercise> {
    val q = query.trim().lowercase()
    return allExercises.filter { item ->
      val muscleMatch = muscleFilter == null || item.muscleGroup == muscleFilter
      val textMatch = q.isEmpty() ||
        item.name.lowercase().contains(q) ||
        item.muscleGroup.label.lowercase().contains(q) ||
        item.equipment.lowercase().contains(q)
      muscleMatch && textMatch
    }
  }
}
