package com.ironset.app.data.repository

data class BuiltInProgram(
  val id: String,
  val name: String,
  val subtitle: String,
  val daysPerWeek: Int,
  val weeklyPlan: List<ProgramDaySpec>,
)

/**
 * Curated built-in workout splits using bundled anatomical illustrations & verified tutorials.
 */
object ProgramTemplatesCatalog {
  private val pdfByName: Map<String, ProgramExerciseSpec> by lazy {
    DefaultHypertrophyProgram.weeklyPlan
      .flatMap { it.exercises }
      .associateBy { it.name.lowercase() }
  }

  private fun pick(exactName: String, setsOverride: Int? = null): ProgramExerciseSpec {
    val found = pdfByName[exactName.lowercase()]
      ?: pdfByName.entries.firstOrNull { it.key.contains(exactName.lowercase()) }?.value
      ?: error("Unknown program seed exercise: $exactName")
    return if (setsOverride != null) found.copy(targetSets = setsOverride) else found
  }

  private fun restDay(dayIndex: Int, label: String = "Active Recovery · Steps & Sleep"): ProgramDaySpec =
    ProgramDaySpec(dayIndex = dayIndex, customLabel = label, isRestDay = true, exercises = emptyList())

  val upperLower4Day: BuiltInProgram by lazy {
    BuiltInProgram(
      id = "upper_lower_4d",
      name = "4-Day Upper / Lower Hypertrophy",
      subtitle = "Mon–Tue & Thu–Fri · Balanced strength & recovery",
      daysPerWeek = 4,
      weeklyPlan = listOf(
        ProgramDaySpec(
          dayIndex = 0,
          customLabel = "Upper A · Press, Pull & Delts",
          isRestDay = false,
          exercises = listOf(
            pick("Incline Dumbbell Press (30°)", 3),
            pick("Neutral-Grip Lat Pulldown", 3),
            pick("Chest-Supported T-Bar Row (Wide)", 3),
            pick("Pec Deck Fly", 2),
            pick("Cable Lateral Raise (Behind Back)", 3),
            pick("Overhead Dumbbell Triceps Extension", 2),
            pick("Incline Dumbbell Curl (45–60°)", 2),
          ),
        ),
        ProgramDaySpec(
          dayIndex = 1,
          customLabel = "Lower A · Quads, Glutes & Abs",
          isRestDay = false,
          exercises = listOf(
            pick("45° Leg Press (Low Feet)", 3),
            pick("Romanian Deadlift (RDL)", 3),
            pick("Seated Leg Extension (Reclined)", 3),
            pick("Seated Leg Curl", 3),
            pick("Leg Press Calf Raise", 3),
            pick("Weighted Cable Crunch", 3),
          ),
        ),
        restDay(2, "Mid-Week Recovery · 8k Steps"),
        ProgramDaySpec(
          dayIndex = 3,
          customLabel = "Upper B · Shoulders, Back & Arms",
          isRestDay = false,
          exercises = listOf(
            pick("Seated DB Overhead Press", 3),
            pick("Flat Barbell Bench Press", 3),
            pick("Single-Arm Cable Lat Row (Tucked)", 3),
            pick("Wide-Grip Lat Pulldown", 3),
            pick("Reverse Pec Deck Fly", 3),
            pick("EZ-Bar Skullcrusher", 2),
            pick("Dumbbell Hammer Curl", 2),
          ),
        ),
        ProgramDaySpec(
          dayIndex = 4,
          customLabel = "Lower B · Posterior Chain & Quads",
          isRestDay = false,
          exercises = listOf(
            pick("Bulgarian Split Squat", 3),
            pick("Weighted 45° Back Extension", 3),
            pick("Seated Leg Curl", 3),
            pick("Seated Leg Extension", 3),
            pick("Leg Press Calf Raise", 3),
            pick("Hanging Leg Raise", 3),
          ),
        ),
        restDay(5, "Weekend Recovery · Mobility"),
        restDay(6, "Active Recovery · Fuel & Sleep"),
      ),
    )
  }

  val fullBody3Day: BuiltInProgram by lazy {
    BuiltInProgram(
      id = "full_body_3d",
      name = "3-Day Full Body Foundation",
      subtitle = "Mon / Wed / Fri · High frequency, minimal gym days",
      daysPerWeek = 3,
      weeklyPlan = listOf(
        ProgramDaySpec(
          dayIndex = 0,
          customLabel = "Full Body A · Press, Row & Legs",
          isRestDay = false,
          exercises = listOf(
            pick("45° Leg Press (Low Feet)", 3),
            pick("Incline Dumbbell Press (30°)", 3),
            pick("Chest-Supported T-Bar Row (Wide)", 3),
            pick("Seated Leg Curl", 3),
            pick("Cable Lateral Raise (Behind Back)", 3),
            pick("Incline Dumbbell Curl (45–60°)", 2),
          ),
        ),
        restDay(1),
        ProgramDaySpec(
          dayIndex = 2,
          customLabel = "Full Body B · Hinge, OHP & Pulldown",
          isRestDay = false,
          exercises = listOf(
            pick("Romanian Deadlift (RDL)", 3),
            pick("Seated DB Overhead Press", 3),
            pick("Neutral-Grip Lat Pulldown", 3),
            pick("Seated Leg Extension (Reclined)", 3),
            pick("Pec Deck Fly", 2),
            pick("Overhead Dumbbell Triceps Extension", 3),
          ),
        ),
        restDay(3),
        ProgramDaySpec(
          dayIndex = 4,
          customLabel = "Full Body C · Bench, Split Squat & Arms",
          isRestDay = false,
          exercises = listOf(
            pick("Flat Barbell Bench Press", 3),
            pick("Bulgarian Split Squat", 3),
            pick("Single-Arm Cable Lat Row (Tucked)", 3),
            pick("Weighted 45° Back Extension", 3),
            pick("Reverse Pec Deck Fly", 3),
            pick("Weighted Cable Crunch", 3),
          ),
        ),
        restDay(5, "Weekend Recovery · Walk & Stretch"),
        restDay(6, "Active Recovery · Fuel & Sleep"),
      ),
    )
  }

  val travelDumbbell4Day: BuiltInProgram by lazy {
    BuiltInProgram(
      id = "travel_dumbbell_4d",
      name = "4-Day Travel / Dumbbell Only",
      subtitle = "Hotel & home-gym friendly · Dumbbells + bodyweight",
      daysPerWeek = 4,
      weeklyPlan = listOf(
        ProgramDaySpec(
          dayIndex = 0,
          customLabel = "Upper Push · Dumbbells",
          isRestDay = false,
          exercises = listOf(
            pick("Incline Dumbbell Press (30°)", 4),
            pick("Seated DB Overhead Press", 3),
            pick("Weighted Chest Dips", 3),
            pick("Cable Lateral Raise", 4).copy(name = "Dumbbell Lateral Raise", altName = "Cable Lateral Raise"),
            pick("Overhead Dumbbell Triceps Extension", 3),
          ),
        ),
        ProgramDaySpec(
          dayIndex = 1,
          customLabel = "Lower Quads & Glutes · Dumbbells",
          isRestDay = false,
          exercises = listOf(
            pick("Bulgarian Split Squat", 4),
            pick("Romanian Deadlift (RDL)", 3).copy(name = "Dumbbell Romanian Deadlift", altName = "Romanian Deadlift (RDL)"),
            pick("45° Leg Press (Low Feet)", 3).copy(name = "Goblet Squat (Heels Elevated)", altName = "Bulgarian Split Squat"),
            pick("Leg Press Calf Raise", 4).copy(name = "Single-Leg DB Calf Raise", altName = "Leg Press Calf Raise"),
            pick("Hanging Leg Raise", 3).copy(name = "Lying Leg Raise / Hollow Hold", altName = "Hanging Leg Raise"),
          ),
        ),
        restDay(2, "Travel Recovery · Walk 8–10k Steps"),
        ProgramDaySpec(
          dayIndex = 3,
          customLabel = "Upper Pull & Arms · Dumbbells",
          isRestDay = false,
          exercises = listOf(
            pick("Chest-Supported DB Row (30°)", 4),
            pick("Single-Arm Cable Lat Row (Tucked)", 3).copy(name = "Single-Arm Dumbbell Row", altName = "Chest-Supported DB Row (30°)"),
            pick("Reverse Pec Deck Fly", 3).copy(name = "Bent-Over DB Rear Delt Fly", altName = "Reverse Pec Deck Fly"),
            pick("Incline Dumbbell Curl (45–60°)", 3),
            pick("Dumbbell Hammer Curl", 3),
          ),
        ),
        ProgramDaySpec(
          dayIndex = 4,
          customLabel = "Full Body Conditioning · Dumbbells",
          isRestDay = false,
          exercises = listOf(
            pick("Flat Barbell Bench Press", 3).copy(name = "Flat Dumbbell Bench Press", altName = "Incline Dumbbell Press (30°)"),
            pick("Straight-Arm Cable Pulldown", 3).copy(name = "Dumbbell Pullover", altName = "Single-Arm Dumbbell Row"),
            pick("Bulgarian Split Squat", 3).copy(name = "Dumbbell Walking Lunge", altName = "Bulgarian Split Squat"),
            pick("Weighted 45° Back Extension", 3).copy(name = "Dumbbell Glute Bridge", altName = "Romanian Deadlift (RDL)"),
            pick("Cable Lateral Raise (Behind Back)", 3).copy(name = "Leaning DB Lateral Raise", altName = "Dumbbell Lateral Raise"),
          ),
        ),
        restDay(5),
        restDay(6, "Active Recovery · Fuel & Sleep"),
      ),
    )
  }

  val allBuiltIn: List<BuiltInProgram> by lazy {
    listOf(
      BuiltInProgram(
        id = "hypertrophy_6d_ppl",
        name = "6-Day Science-Based Hypertrophy",
        subtitle = "Push / Pull / Legs A & B · 35 exercises · 103 working sets",
        daysPerWeek = 6,
        weeklyPlan = DefaultHypertrophyProgram.weeklyPlan,
      ),
      upperLower4Day,
      fullBody3Day,
      travelDumbbell4Day,
    )
  }

  fun findById(id: String): BuiltInProgram? = allBuiltIn.firstOrNull { it.id == id }
}
