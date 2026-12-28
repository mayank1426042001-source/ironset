package com.ironset.app

import com.ironset.app.data.backup.BackupBodyMeasurement
import com.ironset.app.data.backup.BackupDailyHabit
import com.ironset.app.data.backup.BackupDateSession
import com.ironset.app.data.backup.BackupDay
import com.ironset.app.data.backup.BackupExercise
import com.ironset.app.data.backup.BackupProgramSnapshot
import com.ironset.app.data.backup.BackupProgramTemplate
import com.ironset.app.data.backup.BackupProgressPhoto
import com.ironset.app.data.backup.BackupSet
import com.ironset.app.data.backup.BackupWorkoutLog
import com.ironset.app.data.backup.IronSetBackupPayload
import com.ironset.app.data.cloud.CloudSyncConfig
import com.ironset.app.data.cloud.SupabaseClient
import com.ironset.app.data.preferences.CloudCredentials
import com.ironset.app.data.local.entity.DateSessionEntity
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.local.entity.ExerciseProgressLogEntity
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ExerciseWithSets
import com.ironset.app.data.local.entity.WorkoutDayEntity
import com.ironset.app.data.repository.DateSessionCodec
import com.ironset.app.data.repository.DefaultHypertrophyProgram
import com.ironset.app.data.repository.ExerciseLibraryCatalog
import com.ironset.app.data.repository.ProgramTemplatesCatalog
import com.ironset.app.domain.model.MuscleGroup
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.CalendarDateScope
import com.ironset.app.domain.util.PasswordHasher
import com.ironset.app.domain.util.PersonalRecordLogic
import com.ironset.app.domain.util.PrKind
import com.ironset.app.domain.util.RollingScheduleResolver
import com.ironset.app.domain.util.RollingScheduleState
import com.ironset.app.domain.util.SetTagType
import com.ironset.app.domain.util.SupersetLogic
import com.ironset.app.domain.util.WeeklyCycleLogic
import com.ironset.app.domain.util.WorkoutDayActionMode
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.domain.util.YouTubeUrlParser
import com.ironset.app.system.ReminderScheduler
import com.ironset.app.system.WorkoutSessionController
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

class IronSetDomainTests {

  @Test
  fun passwordHasher_verifiesMatchingAndRejectsWrongPassword() {
    val salt1 = PasswordHasher.generateSaltHex()
    val salt2 = PasswordHasher.generateSaltHex()
    assertNotEquals(salt1, salt2)

    val hash1 = PasswordHasher.hashPassword("HeavyLift99", salt1)
    val hash2 = PasswordHasher.hashPassword("HeavyLift99", salt2)
    assertNotEquals(hash1, hash2)

    assertTrue(PasswordHasher.verifyPassword("HeavyLift99", salt1, hash1))
    assertFalse(PasswordHasher.verifyPassword("WrongPass", salt1, hash1))
  }

  @Test
  fun youtubeUrlParser_extractsIdsAndThumbnailsAcrossFormats() {
    assertEquals("3VcKaXpzqRo", YouTubeUrlParser.extractVideoId("https://www.youtube.com/watch?v=3VcKaXpzqRo"))
    assertEquals("3VcKaXpzqRo", YouTubeUrlParser.extractVideoId("https://youtu.be/3VcKaXpzqRo?si=abc123"))
    assertEquals("3VcKaXpzqRo", YouTubeUrlParser.extractVideoId("https://youtube.com/shorts/3VcKaXpzqRo"))
    assertEquals("3VcKaXpzqRo", YouTubeUrlParser.extractVideoId("https://www.youtube.com/embed/3VcKaXpzqRo"))
    assertEquals(
      "https://img.youtube.com/vi/3VcKaXpzqRo/hqdefault.jpg",
      YouTubeUrlParser.thumbnailUrl("youtu.be/3VcKaXpzqRo"),
    )
    assertNull(YouTubeUrlParser.extractVideoId("https://vimeo.com/123456"))
    assertNull(YouTubeUrlParser.extractVideoId(""))
    assertEquals("https://youtu.be/3VcKaXpzqRo", YouTubeUrlParser.normalizeUrl("youtu.be/3VcKaXpzqRo"))
  }

  @Test
  fun workoutLogic_autoCompletionRulesBehaveCorrectly() {
    assertFalse(WorkoutLogic.shouldExerciseBeCompleted(emptyList()))
    assertFalse(WorkoutLogic.shouldExerciseBeCompleted(listOf(true, false, true)))
    assertTrue(WorkoutLogic.shouldExerciseBeCompleted(listOf(true, true, true)))

    assertFalse(WorkoutLogic.shouldDayBeCompleted(isRestDay = false, exerciseCompletions = emptyList()))
    assertFalse(WorkoutLogic.shouldDayBeCompleted(isRestDay = false, exerciseCompletions = listOf(true, false)))
    assertTrue(WorkoutLogic.shouldDayBeCompleted(isRestDay = false, exerciseCompletions = listOf(true, true)))
    assertFalse(WorkoutLogic.shouldDayBeCompleted(isRestDay = true, exerciseCompletions = listOf(true, true)))
  }

  @Test
  fun workoutLogic_formatsDurationsWeightsAndReordersCleanly() {
    assertTrue(WorkoutLogic.isValidEmail("athlete@ironset.fit"))
    assertFalse(WorkoutLogic.isValidEmail("not-an-email"))

    assertEquals("1:30", WorkoutLogic.formatRestDuration(90))
    assertEquals("0:45", WorkoutLogic.formatRestDuration(45))
    assertEquals("45s", WorkoutLogic.formatRestChip(45))
    assertEquals("2m", WorkoutLogic.formatRestChip(120))
    assertEquals("1m 30s", WorkoutLogic.formatRestChip(90))

    assertEquals("10 kg", WorkoutLogic.formatWeightWithUnit(10.0, WeightUnit.KG))
    assertEquals("22 lbs", WorkoutLogic.formatWeightWithUnit(10.0, WeightUnit.LBS))

    val list = listOf("Squat", "Bench", "Deadlift")
    assertEquals(listOf("Bench", "Squat", "Deadlift"), WorkoutLogic.moveItem(list, 0, 1))
    assertEquals(listOf("Deadlift", "Squat", "Bench"), WorkoutLogic.moveItem(list, 2, 0))
    assertEquals(list, WorkoutLogic.moveItem(list, 0, 99))
  }

  @Test
  fun defaultHypertrophyProgram_matchesPdfSplitAndAllAssetsAndLinksExist() {
    val plan = DefaultHypertrophyProgram.weeklyPlan
    assertEquals(7, plan.size)
    assertFalse(plan[0].isRestDay)
    assertTrue(plan[6].isRestDay)

    val allExercises = plan.flatMap { it.exercises }
    assertEquals(35, allExercises.size)
    // Working sets: Push A(15) + Pull A(17) + Legs A(19) + Push B(17) + Pull B(16) + Legs B(19) = 103
    assertEquals(103, allExercises.sumOf { it.targetSets })

    for (ex in allExercises) {
      assertNotNull("Missing valid YouTube ID for ${ex.name}", YouTubeUrlParser.extractVideoId(ex.videoUrl))
      assertTrue("Invalid rep range for ${ex.name}", ex.repRangeMin in 1..ex.repRangeMax)
      assertTrue("Drawable URI format invalid for ${ex.name}", ex.assetImageUri.startsWith("drawable://ex_"))
      val resName = ex.assetImageUri.removePrefix("drawable://")
      val drawableFile = File("src/main/res/drawable-nodpi/$resName.webp")
      assertTrue("Missing bundled drawable file: ${drawableFile.path}", drawableFile.exists())
      if (ex.altVideoUrl != null) {
        assertNotNull("Missing valid alt YouTube ID for ${ex.name}", YouTubeUrlParser.extractVideoId(ex.altVideoUrl))
      }
    }
  }

  @Test
  fun trainingScience_progressionDeloadOneRmAndStreakWorkAccurately() {
    // Epley 1RM (rounded to nearest 0.5 kg)
    assertEquals(100.0, WorkoutLogic.estimate1RmKg(100.0, 1), 0.01)
    assertEquals(133.5, WorkoutLogic.estimate1RmKg(100.0, 10), 0.01)

    // Deload weight (-15% rounded to nearest 0.5 kg)
    assertEquals(85.0, WorkoutLogic.deloadWeightKg(100.0), 0.01)
    assertEquals(51.0, WorkoutLogic.deloadWeightKg(60.0), 0.01)
    assertEquals("+2.5 kg", WorkoutLogic.suggestedDoubleProgressionBump(WeightUnit.KG))
    assertEquals("+5 lbs", WorkoutLogic.suggestedDoubleProgressionBump(WeightUnit.LBS))

    // Double progression & warm-up exclusion
    val readyEx = ExerciseWithSets(
      exercise = ExerciseEntity(1, 1, "Cable Lateral Raise", "Shoulders", 3, 12, 90, repRangeMin = 12, repRangeMax = 15),
      sets = listOf(
        ExerciseSetEntity(1, 1, 1, 5.0, 10, isCompleted = false, isWarmup = true),
        ExerciseSetEntity(2, 1, 2, 10.0, 15, isCompleted = true, isWarmup = false),
        ExerciseSetEntity(3, 1, 3, 10.0, 15, isCompleted = true, isWarmup = false),
      ),
    )
    assertEquals(2, readyEx.workingSets.size)
    assertEquals(2, readyEx.completedSetsCount)
    assertTrue(readyEx.isReadyToProgressWeight)
    assertEquals(1, readyEx.deloadWorkingSetTarget())

    val notReadyEx = readyEx.copy(
      sets = listOf(
        ExerciseSetEntity(2, 1, 1, 10.0, 15, isCompleted = true, isWarmup = false),
        ExerciseSetEntity(3, 1, 2, 10.0, 13, isCompleted = true, isWarmup = false),
      ),
    )
    assertFalse(notReadyEx.isReadyToProgressWeight)

    // Consistency streak
    val today = LocalDate.of(2026, 6, 15)
    val streakDates = setOf("2026-06-15", "2026-06-14", "2026-06-13", "2026-06-10")
    assertEquals(3, WorkoutLogic.computeCurrentStreakDays(streakDates, today))
    assertEquals(2, WorkoutLogic.computeCurrentStreakDays(setOf("2026-06-14", "2026-06-13"), today))
    assertEquals(0, WorkoutLogic.computeCurrentStreakDays(setOf("2026-06-10"), today))
  }

  @Test
  fun backupPayload_roundTripsCleanlyToJson() {
    val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    val original = IronSetBackupPayload(
      schemaVersion = 2,
      exportedAt = 1_750_000_000_000L,
      days = listOf(
        BackupDay(
          dayIndex = 0,
          customLabel = "Push A",
          isRestDay = false,
          isCompleted = true,
          exercises = listOf(
            BackupExercise(
              name = "Incline Dumbbell Press (30°)",
              muscleGroup = "Chest",
              targetSets = 3,
              targetReps = 10,
              repRangeMin = 6,
              repRangeMax = 10,
              restSeconds = 150,
              altName = "Smith Incline Press",
              targetRir = 1,
              sets = listOf(
                BackupSet(1, 15.0, 10, true, isWarmup = true),
                BackupSet(2, 30.0, 10, true, isWarmup = false),
              ),
            ),
          ),
        ),
      ),
      dailyHabits = listOf(
        BackupDailyHabit("2026-06-15", proteinDone = true, creatineDone = true, stepsDone = true, sleepDone = false, bodyweightKg = 74.2),
      ),
    )

    val encoded = json.encodeToString(original)
    val decoded = json.decodeFromString<IronSetBackupPayload>(encoded)
    assertEquals(original, decoded)
  }

  @Test
  fun programTemplatesAndExerciseLibrary_areCompleteAndSearchable() {
    // 4 built-in splits, every one with 7 days and valid bundled assets
    val builtIns = ProgramTemplatesCatalog.allBuiltIn
    assertEquals(4, builtIns.size)
    for (prog in builtIns) {
      assertEquals("Program ${prog.name} should have 7 days", 7, prog.weeklyPlan.size)
      val exercises = prog.weeklyPlan.flatMap { it.exercises }
      assertTrue("Program ${prog.name} should have exercises", exercises.isNotEmpty())
      for (ex in exercises) {
        val resName = ex.assetImageUri.removePrefix("drawable://")
        assertTrue("Missing drawable $resName in ${prog.name}", File("src/main/res/drawable-nodpi/$resName.webp").exists())
      }
    }

    // 100+ distinct exercises covering every muscle group
    val library = ExerciseLibraryCatalog.allExercises
    assertTrue("Expected 100+ library exercises, found ${library.size}", library.size >= 100)
    for (group in MuscleGroup.entries) {
      assertTrue("Missing exercises for $group", library.any { it.muscleGroup == group })
    }
    assertTrue(ExerciseLibraryCatalog.search("lateral").any { it.name.contains("Lateral", ignoreCase = true) })
    assertTrue(ExerciseLibraryCatalog.search("", MuscleGroup.LEGS).all { it.muscleGroup == MuscleGroup.LEGS })

    // Reminder hour formatter
    assertEquals("7:00 AM", ReminderScheduler.formatHour(7))
    assertEquals("12:00 PM", ReminderScheduler.formatHour(12))
    assertEquals("6:00 PM", ReminderScheduler.formatHour(18))
    assertEquals("9:00 PM", ReminderScheduler.formatHour(21))
  }

  @Test
  fun backupV3AndSupabaseCloudHelpers_workAndRemainV2Compatible() {
    val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    // v3 payload round-trip including paused program snapshots & custom templates
    val v3 = IronSetBackupPayload(
      schemaVersion = 3,
      exportedAt = 1_750_000_000_000L,
      days = emptyList(),
      activeProgramKey = "builtin:upper_lower_4d",
      activeProgramName = "4-Day Upper / Lower Hypertrophy",
      programSnapshots = listOf(
        BackupProgramSnapshot(
          programKey = "builtin:hypertrophy_6d_ppl",
          programName = "6-Day Science-Based Hypertrophy",
          payloadJson = "[]",
          updatedAt = 1_749_999_000_000L,
        ),
      ),
      programTemplates = listOf(
        BackupProgramTemplate(
          name = "Summer Cut PPL",
          subtitle = "6 training days · 30 exercises",
          daysPerWeek = 6,
          payloadJson = "[]",
          createdAt = 1_749_998_000_000L,
        ),
      ),
    )
    val encoded = json.encodeToString(v3)
    assertEquals(v3, json.decodeFromString<IronSetBackupPayload>(encoded))

    // Backwards compatibility with legacy v2 payload JSON
    val legacyV2Json = """{"schemaVersion":2,"exportedAt":1700000000000,"days":[]}"""
    val decodedLegacy = json.decodeFromString<IronSetBackupPayload>(legacyV2Json)
    assertEquals(2, decodedLegacy.schemaVersion)
    assertTrue(decodedLegacy.programSnapshots.isEmpty())
    assertTrue(decodedLegacy.programTemplates.isEmpty())
    assertNull(decodedLegacy.activeProgramKey)

    // CloudSyncConfig URL normalization & validation
    assertEquals("https://abc.supabase.co", CloudSyncConfig.normalizeBaseUrl("  https://abc.supabase.co/rest/v1/ "))
    assertEquals("https://abc.supabase.co", CloudSyncConfig.normalizeBaseUrl("https://abc.supabase.co/"))
    assertTrue(CloudSyncConfig.isValidConfig("https://abc.supabase.co", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"))
    assertFalse(CloudSyncConfig.isValidConfig("abc.supabase.co", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"))
    assertFalse(CloudSyncConfig.isValidConfig("https://abc.supabase.co", "short"))

    // SupabaseClient upsert body & remote response parsing
    val client = SupabaseClient()
    val upsertBody = client.buildSnapshotUpsertBody("uid-123", encoded, "2026-12-19T18:00:00Z")
    assertTrue(upsertBody.contains("\"user_id\":\"uid-123\""))
    assertTrue(upsertBody.contains("\"schemaVersion\":3"))

    val parsed = client.parseRemoteSnapshotResponse(
      """[{"payload":$encoded,"updated_at":"2026-12-19T18:00:00Z"}]""",
    )
    assertNotNull(parsed)
    assertEquals("2026-12-19T18:00:00Z", parsed?.updatedAtIso)
    assertTrue((parsed?.updatedAtEpochMs ?: 0L) > 0L)
    assertEquals(v3, json.decodeFromString<IronSetBackupPayload>(parsed!!.payloadJson))
    assertNull(client.parseRemoteSnapshotResponse("[]"))

    // CloudCredentials offline pending & auth state derivation
    val unconfigured = CloudCredentials(projectUrl = "", anonKey = "")
    assertFalse(unconfigured.isProjectConfigured)
    assertFalse(unconfigured.isSignedIn)

    val configuredSignedIn = CloudCredentials(
      projectUrl = "https://abc.supabase.co",
      anonKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9",
      accessToken = "tok_123",
      cloudUserId = "uid_123",
      pendingSync = true,
      localModifiedAtMs = 1_750_000_005_000L,
    )
    assertTrue(configuredSignedIn.isProjectConfigured)
    assertTrue(configuredSignedIn.isSignedIn)
    assertTrue(configuredSignedIn.pendingSync)
  }

  @Test
  fun rollingScheduleResolver_skipsSingleDateAndConvertsRestDayCleanly() {
    val sixDayRest = setOf(6) // Sunday is base Rest day
    val wedDec16 = LocalDate.of(2026, 12, 16)
    val sunDec20 = LocalDate.of(2026, 12, 20)
    val wedDec23 = LocalDate.of(2026, 12, 23)
    val thuDec24 = LocalDate.of(2026, 12, 24)
    val sunDec27 = LocalDate.of(2026, 12, 27)
    val monDec28 = LocalDate.of(2026, 12, 28)
    val tueDec29 = LocalDate.of(2026, 12, 29)

    // 1. Skip Wed Dec 23 -> ONLY Dec 23 becomes rest; earlier Wednesdays remain training days
    val afterSkip = RollingScheduleResolver.skipWorkoutDate(wedDec23, RollingScheduleState())
    val dec16Plan = RollingScheduleResolver.resolve(wedDec16, sixDayRest, afterSkip)
    assertFalse(dec16Plan.isEffectiveRest)
    assertEquals(2, dec16Plan.slotIndex)

    val dec23Plan = RollingScheduleResolver.resolve(wedDec23, sixDayRest, afterSkip)
    assertTrue(dec23Plan.isSkippedRest)
    assertTrue(dec23Plan.isEffectiveRest)

    // Dec 24..29 all shifted forward by +1 day
    assertEquals(2, RollingScheduleResolver.resolve(thuDec24, sixDayRest, afterSkip).slotIndex)
    assertFalse(RollingScheduleResolver.resolve(sunDec27, sixDayRest, afterSkip).isEffectiveRest)
    assertEquals(5, RollingScheduleResolver.resolve(sunDec27, sixDayRest, afterSkip).slotIndex)
    assertTrue(RollingScheduleResolver.resolve(monDec28, sixDayRest, afterSkip).isEffectiveRest)
    assertEquals(0, RollingScheduleResolver.resolve(tueDec29, sixDayRest, afterSkip).slotIndex)

    // 2. Converting the skipped date (Dec 23) back to a workout day restores everything cleanly
    val undoneSkip = RollingScheduleResolver.makeRestDayWorkout(wedDec23, sixDayRest, afterSkip)
    assertTrue(undoneSkip.isEmpty)
    assertEquals(2, RollingScheduleResolver.resolve(wedDec23, sixDayRest, undoneSkip).slotIndex)
    assertFalse(RollingScheduleResolver.resolve(wedDec23, sixDayRest, undoneSkip).isEffectiveRest)

    // 3. Converting a scheduled Rest day (Sun Dec 20) into a workout day shifts following days
    val trainedSun = RollingScheduleResolver.makeRestDayWorkout(sunDec20, sixDayRest, RollingScheduleState())
    val dec20Plan = RollingScheduleResolver.resolve(sunDec20, sixDayRest, trainedSun)
    assertFalse(dec20Plan.isEffectiveRest)
    assertEquals(0, dec20Plan.slotIndex) // Pulls Monday Push A onto Sunday
    assertEquals(1, RollingScheduleResolver.resolve(LocalDate.of(2026, 12, 21), sixDayRest, trainedSun).slotIndex)
    assertTrue(RollingScheduleResolver.resolve(LocalDate.of(2026, 12, 26), sixDayRest, trainedSun).isEffectiveRest) // Rest shifts to Sat Dec 26

    // 4. Multi-rest split (4-Day Upper/Lower: Wed=2, Sat=5, Sun=6 are rest) -> making Sat a workout jumps past Sun to slot 0
    val upperLowerRest = setOf(2, 5, 6)
    val satDec19 = LocalDate.of(2026, 12, 19)
    val trainedSat = RollingScheduleResolver.makeRestDayWorkout(satDec19, upperLowerRest, RollingScheduleState())
    val satPlan = RollingScheduleResolver.resolve(satDec19, upperLowerRest, trainedSat)
    assertFalse(satPlan.isEffectiveRest)
    assertEquals(0, satPlan.slotIndex)
    assertEquals(1, RollingScheduleResolver.resolve(sunDec20, upperLowerRest, trainedSat).slotIndex)
    assertTrue(RollingScheduleResolver.resolve(LocalDate.of(2026, 12, 21), upperLowerRest, trainedSat).isEffectiveRest)

    // 5. Persistence encode/decode round-trip
    val encodedSkips = RollingScheduleResolver.encodeSkippedDates(afterSkip.skippedDatesIso)
    assertEquals(afterSkip.skippedDatesIso, RollingScheduleResolver.decodeSkippedDates(encodedSkips))
    val encodedSteps = RollingScheduleResolver.encodeRestSkipSteps(trainedSat.restSkipSteps)
    assertEquals(trainedSat.restSkipSteps, RollingScheduleResolver.decodeRestSkipSteps(encodedSteps))
  }

  @Test
  fun weeklyCycleLogic_detectsRolloverAcrossWeeksLegacyUpgradeAndSnapshotStaleness() {
    val monDec21 = LocalDate.of(2026, 12, 21) // Monday Week 52
    val sunDec27 = LocalDate.of(2026, 12, 27) // Sunday Week 52
    val sunDec20 = LocalDate.of(2026, 12, 20) // Sunday Week 51
    val monDec28 = LocalDate.of(2026, 12, 28) // Monday Week 53

    // 1. ISO week boundaries & date scope classification
    assertEquals("2026-12-21", WeeklyCycleLogic.weekStartIso(monDec21))
    assertEquals("2026-12-21", WeeklyCycleLogic.weekStartIso(sunDec27))
    assertEquals(CalendarDateScope.PAST_WEEK, WeeklyCycleLogic.classifyDate(sunDec20, monDec21))
    assertEquals(CalendarDateScope.CURRENT_WEEK, WeeklyCycleLogic.classifyDate(monDec21, monDec21))
    assertEquals(CalendarDateScope.CURRENT_WEEK, WeeklyCycleLogic.classifyDate(sunDec27, monDec21))
    assertEquals(CalendarDateScope.FUTURE_WEEK, WeeklyCycleLogic.classifyDate(monDec28, monDec21))

    val cleanWeekDays = (0..6).map { idx ->
      DayWithExercises(
        day = WorkoutDayEntity(id = idx.toLong() + 1, userId = 1, dayIndex = idx, shortName = "D$idx", fullName = "Day$idx"),
        exercises = emptyList(),
      )
    }

    // 2. Stored active week rollover: Week 51 -> Week 52 triggers rollover; same week does not
    assertTrue(WeeklyCycleLogic.needsWeeklyRollover("2026-12-14", monDec21, cleanWeekDays))
    assertFalse(WeeklyCycleLogic.needsWeeklyRollover("2026-12-21", monDec21, cleanWeekDays))

    // 3. Legacy upgrade path (storedWeekStartIso == null):
    //    If completedAt is from last week (Sun Dec 20), MUST trigger rollover on Mon Dec 21!
    val lastWeekCompletedMs = sunDec20.atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    val staleCompletedDays = cleanWeekDays.mapIndexed { idx, d ->
      if (idx == 0) d.copy(day = d.day.copy(isCompleted = true, completedAt = lastWeekCompletedMs)) else d
    }
    assertTrue(WeeklyCycleLogic.needsWeeklyRollover(null, monDec21, staleCompletedDays, ZoneOffset.UTC))

    //    Even if completedAt is null (partial workout), a later weekday (Wednesday) having a checked set
    //    when today is Monday MUST trigger rollover!
    val partialWedFromLastWeek = cleanWeekDays.mapIndexed { idx, d ->
      if (idx == 2) {
        d.copy(
          exercises = listOf(
            ExerciseWithSets(
              exercise = ExerciseEntity(10, d.day.id, "Squat", "Legs", 3, 8, 120, isCompleted = false),
              sets = listOf(ExerciseSetEntity(100, 10, 1, 100.0, 8, isCompleted = true)),
            ),
          ),
        )
      } else {
        d
      }
    }
    assertTrue(WeeklyCycleLogic.needsWeeklyRollover(null, monDec21, partialWedFromLastWeek, ZoneOffset.UTC))

    //    Fresh Monday with only today's work (no storedWeekStartIso yet) should NOT wipe today's work
    val todayCompletedMs = monDec21.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    val todayFreshDays = cleanWeekDays.mapIndexed { idx, d ->
      if (idx == 0) d.copy(day = d.day.copy(isCompleted = true, completedAt = todayCompletedMs)) else d
    }
    assertFalse(WeeklyCycleLogic.needsWeeklyRollover(null, monDec21, todayFreshDays, ZoneOffset.UTC))

    // 4. Program snapshot staleness check
    assertFalse(WeeklyCycleLogic.isSnapshotFromCurrentWeek(lastWeekCompletedMs, monDec21, ZoneOffset.UTC))
    assertTrue(WeeklyCycleLogic.isSnapshotFromCurrentWeek(todayCompletedMs, monDec21, ZoneOffset.UTC))

    // 5. Historical date inference for unarchived previous-week workouts (including rolling shifts!)
    val wedDec16 = LocalDate.of(2026, 12, 16)
    val skippedWed = RollingScheduleResolver.skipWorkoutDate(wedDec16, RollingScheduleState())
    val slot2Day = WorkoutDayEntity(id = 3, userId = 1, dayIndex = 2, shortName = "WED", fullName = "Wednesday", isCompleted = true)
    // Because Wed Dec 16 was skipped, slot 2 actually ran on Thu Dec 17!
    val inferred = WeeklyCycleLogic.inferPreviousWeekDateForDay(
      day = slot2Day,
      storedWeekStartIso = "2026-12-14",
      today = monDec21,
      restSlotIndices = setOf(6),
      rollingSchedule = skippedWed,
      zoneId = ZoneOffset.UTC,
    )
    assertEquals(LocalDate.of(2026, 12, 17), inferred)

    // Explicit sessionDateIso always wins when valid and before current week
    val stampedDay = slot2Day.copy(sessionDateIso = "2026-12-18")
    assertEquals(
      LocalDate.of(2026, 12, 18),
      WeeklyCycleLogic.inferPreviousWeekDateForDay(
        day = stampedDay,
        storedWeekStartIso = "2026-12-14",
        today = monDec21,
        restSlotIndices = setOf(6),
        rollingSchedule = RollingScheduleState(),
        zoneId = ZoneOffset.UTC,
      ),
    )

    // 6. Backup schema v4 round-trip & v3 backwards compatibility
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val v4 = IronSetBackupPayload(
      schemaVersion = 4,
      exportedAt = todayCompletedMs,
      activeWeekStartIso = "2026-12-21",
      days = listOf(
        BackupDay(
          dayIndex = 0,
          customLabel = "Push A",
          isRestDay = false,
          isCompleted = true,
          sessionDateIso = "2026-12-21",
          exercises = emptyList(),
        ),
      ),
    )
    val encoded = json.encodeToString(v4)
    val decoded = json.decodeFromString<IronSetBackupPayload>(encoded)
    assertEquals(v4, decoded)
    assertEquals("2026-12-21", decoded.activeWeekStartIso)
    assertEquals("2026-12-21", decoded.days.first().sessionDateIso)
  }

  @Test
  fun dateSessionCodec_roundTripsSyntheticIdsProjectionAndBackupV5() {
    // 1. Deterministic negative synthetic ID encoding & decoding (never 0, never collides with Room IDs)
    for (exIdx in 0..20) {
      val exId = DateSessionCodec.encodeExerciseId(exIdx)
      assertTrue(exId < 0L)
      assertEquals(exIdx, DateSessionCodec.decodeExerciseIndex(exId))
      for (setIdx in 0..10) {
        val setId = DateSessionCodec.encodeSetId(exIdx, setIdx)
        assertTrue(setId < -1000L)
        assertEquals(exIdx to setIdx, DateSessionCodec.decodeSetIndices(setId))
      }
    }
    assertNull(DateSessionCodec.decodeExerciseIndex(0L))
    assertNull(DateSessionCodec.decodeExerciseIndex(5L))
    assertNull(DateSessionCodec.decodeSetIndices(10L))

    // 2. Projecting a DateSessionEntity to DayWithExercises preserves weights, checkmarks, and calculates completion
    val sampleEx = BackupExercise(
      name = "Incline Dumbbell Press (30°)",
      muscleGroup = "Chest",
      targetSets = 2,
      targetReps = 10,
      restSeconds = 150,
      isCompleted = true,
      sets = listOf(
        BackupSet(1, 30.0, 10, isCompleted = true),
        BackupSet(2, 30.0, 10, isCompleted = true),
      ),
    )
    val (recalc, allDone) = DateSessionCodec.recalculateCompletion(listOf(sampleEx))
    assertTrue(allDone)
    assertTrue(recalc.first().isCompleted)

    val dec16 = LocalDate.of(2026, 12, 16)
    val session = DateSessionEntity(
      id = 7,
      userId = 1,
      dateIso = "2026-12-16",
      customLabel = "Push A",
      isRestDay = false,
      isCompleted = true,
      exercisesJson = DateSessionCodec.encodeExercises(recalc),
    )
    val projected = DateSessionCodec.toDayWithExercises(dec16, session)
    assertEquals("Wednesday", projected.day.fullName)
    assertEquals("2026-12-16", projected.day.sessionDateIso)
    assertTrue(projected.day.isCompleted)
    assertEquals(1, projected.exercises.size)
    assertEquals(DateSessionCodec.encodeExerciseId(0), projected.exercises.first().exercise.id)
    assertEquals(DateSessionCodec.encodeSetId(0, 1), projected.exercises.first().sortedSets[1].id)

    // 3. Unchecked template projection clears all checkmarks while keeping weights/notes
    val uncheckedPreview = DateSessionCodec.projectTemplateUnchecked(
      date = LocalDate.of(2026, 12, 30),
      templateDay = projected,
      isEffectiveRest = false,
    )
    assertFalse(uncheckedPreview.day.isCompleted)
    assertFalse(uncheckedPreview.exercises.first().exercise.isCompleted)
    assertTrue(uncheckedPreview.exercises.first().sets.all { !it.isCompleted })
    assertEquals(30.0, uncheckedPreview.exercises.first().sortedSets.first().weightKg ?: 0.0, 0.01)

    // 4. Backup schema v5 round-trip including dateSessions
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val v5 = IronSetBackupPayload(
      schemaVersion = 5,
      exportedAt = 1_797_792_000_000L,
      days = emptyList(),
      dateSessions = listOf(
        BackupDateSession(
          dateIso = "2026-12-16",
          customLabel = "Push A",
          isRestDay = false,
          isCompleted = true,
          exercisesJson = session.exercisesJson,
          updatedAt = 1_797_792_000_000L,
        ),
      ),
    )
    val encodedV5 = json.encodeToString(v5)
    assertEquals(v5, json.decodeFromString<IronSetBackupPayload>(encodedV5))
  }

  @Test
  fun prDetectionSupersetSetTagsSessionClockAndBackupV6_workAccurately() {
    // 1. Set tag cycle: WORKING -> WARMUP -> DROPSET -> FAILURE -> WORKING
    assertEquals(SetTagType.WARMUP, SetTagType.WORKING.next())
    assertEquals(SetTagType.DROPSET, SetTagType.WARMUP.next())
    assertEquals(SetTagType.FAILURE, SetTagType.DROPSET.next())
    assertEquals(SetTagType.WORKING, SetTagType.FAILURE.next())
    assertEquals(SetTagType.WARMUP, SetTagType.from(null, isWarmupFallback = true))
    assertEquals(SetTagType.DROPSET, SetTagType.from("DROPSET"))

    // 2. Real-time PR detection & Trophy Wall aggregation
    val history = listOf(
      ExerciseProgressLogEntity(1, 1, "Bench Press", "Chest", "2026-12-01", 80.0, 8, WorkoutLogic.estimate1RmKg(80.0, 8), 3, false, 1L),
      ExerciseProgressLogEntity(2, 1, "Bench Press", "Chest", "2026-12-08", 85.0, 6, WorkoutLogic.estimate1RmKg(85.0, 6), 3, false, 2L),
      ExerciseProgressLogEntity(3, 1, "Romanian Deadlift", "Legs", "2026-12-08", 110.0, 8, WorkoutLogic.estimate1RmKg(110.0, 8), 3, true, 3L),
    )

    // Warm-up sets NEVER trigger PRs
    assertNull(PersonalRecordLogic.detectNewPr("Bench Press", 95.0, 5, isWarmup = true, "2026-12-21", history))
    // Heaviest weight triggers Weight PR
    val weightPr = PersonalRecordLogic.detectNewPr("Bench Press", 90.0, 5, isWarmup = false, "2026-12-21", history)
    assertEquals(PrKind.WEIGHT, weightPr?.kind)
    // Same weight with more reps & higher 1RM triggers 1RM PR
    val oneRmPr = PersonalRecordLogic.detectNewPr("Bench Press", 85.0, 10, isWarmup = false, "2026-12-21", history)
    assertEquals(PrKind.EST_1RM, oneRmPr?.kind)
    // Lower performance does NOT trigger a PR
    assertNull(PersonalRecordLogic.detectNewPr("Bench Press", 75.0, 8, isWarmup = false, "2026-12-21", history))

    val wall = PersonalRecordLogic.buildTrophyWall(history)
    assertEquals(2, wall.size)
    assertEquals("Romanian Deadlift", wall.first().exerciseName) // highest est 1RM first
    assertEquals(85.0, wall[1].bestWeightKg, 0.01)

    // 3. Smart Superset rest-timer handoff
    val curl = ExerciseWithSets(
      exercise = ExerciseEntity(1, 1, "EZ-Bar Curl", "Arms", 3, 10, 90, sortOrder = 0, supersetGroupId = "A"),
      sets = listOf(
        ExerciseSetEntity(1, 1, 1, 25.0, 10, isCompleted = true),
        ExerciseSetEntity(2, 1, 2, 25.0, 10, isCompleted = false),
      ),
    )
    val pushdown = ExerciseWithSets(
      exercise = ExerciseEntity(2, 1, "Cable Tricep Pushdown", "Arms", 3, 12, 90, sortOrder = 1, supersetGroupId = "A"),
      sets = listOf(
        ExerciseSetEntity(3, 2, 1, 30.0, 12, isCompleted = false),
        ExerciseSetEntity(4, 2, 2, 30.0, 12, isCompleted = false),
      ),
    )
    // Curl finished set 1, Pushdown has 0 sets done -> hand off to Pushdown (no rest timer yet!)
    assertEquals("Cable Tricep Pushdown", SupersetLogic.nextSupersetPartnerForRound(curl, listOf(curl, pushdown)))
    // Once Pushdown also finishes set 1 -> round complete -> return null (trigger rest timer!)
    val pushdownDone1 = pushdown.copy(sets = listOf(ExerciseSetEntity(3, 2, 1, 30.0, 12, isCompleted = true), ExerciseSetEntity(4, 2, 2, 30.0, 12, isCompleted = false)))
    assertNull(SupersetLogic.nextSupersetPartnerForRound(pushdownDone1, listOf(curl, pushdownDone1)))

    // 4. Session elapsed formatter
    assertEquals("00:45", WorkoutSessionController.formatElapsed(45))
    assertEquals("24:09", WorkoutSessionController.formatElapsed(24 * 60 + 9))
    assertEquals("1:05:03", WorkoutSessionController.formatElapsed(3600 + 303))

    // 5. Backup schema v6 round-trip (measurements, photos, supersets, set types, session duration/PRs)
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val v6 = IronSetBackupPayload(
      schemaVersion = 6,
      exportedAt = 1_797_800_000_000L,
      days = listOf(
        BackupDay(
          dayIndex = 0,
          customLabel = "Push A",
          isRestDay = false,
          isCompleted = true,
          exercises = listOf(
            BackupExercise(
              name = "Cable Lateral Raise",
              muscleGroup = "Shoulders",
              targetSets = 3,
              targetReps = 15,
              restSeconds = 90,
              supersetGroupId = "A",
              sets = listOf(BackupSet(1, 10.0, 15, true, setType = "DROPSET")),
            ),
          ),
        ),
      ),
      workoutLogs = listOf(
        BackupWorkoutLog("2026-12-21", "Monday", "Push A", 5, 15, 4200.0, 1_797_800_000_000L, durationSeconds = 2700, prsCount = 2),
      ),
      bodyMeasurements = listOf(
        BackupBodyMeasurement("2026-12-21", weightKg = 78.5, chestCm = 104.0, waistCm = 81.0, armsCm = 38.5),
      ),
      progressPhotos = listOf(
        BackupProgressPhoto("2026-12-21", poseTag = "Front", imagePath = "/data/user/0/com.ironset.app/files/p1.jpg", weightKg = 78.5),
      ),
    )
    val encodedV6 = json.encodeToString(v6)
    assertEquals(v6, json.decodeFromString<IronSetBackupPayload>(encodedV6))
  }

  @Test
  fun workoutSessionController_usesMonotonicClockAcrossSleepAndPause() {
    var fakeNowMs = 10_000L
    val controller = WorkoutSessionController(clockMs = { fakeNowMs })
    controller.start(dateIso = "2026-12-27", splitLabel = "Push A")

    // Simulate 5 minutes passing while screen is off (Doze) without ticks firing
    fakeNowMs += 300_000L
    controller.togglePause()
    assertEquals(300, controller.state.value.elapsedSeconds)

    // Advance 2 minutes while paused — elapsed time must NOT increase
    fakeNowMs += 120_000L
    controller.togglePause() // resume
    fakeNowMs += 45_000L

    val finished = controller.finish()
    assertEquals("2026-12-27", finished.dateIso)
    assertEquals("Push A", finished.splitLabel)
    assertEquals(345, finished.elapsedSeconds)
    assertFalse(controller.state.value.isActive)
  }

  @Test
  fun resolveDayActionMode_coversAllFourDayStatesAndRest() {
    val today = LocalDate.of(2026, 12, 28) // Monday
    val yesterday = today.minusDays(1)
    val lastWeek = today.minusWeeks(1)
    val tomorrow = today.plusDays(1)
    val nextWeek = today.plusWeeks(1)

    // Rest always wins regardless of date
    assertEquals(WorkoutDayActionMode.REST, WeeklyCycleLogic.resolveDayActionMode(today, today, isEffectiveRest = true, isCompleted = false))
    assertEquals(WorkoutDayActionMode.REST, WeeklyCycleLogic.resolveDayActionMode(lastWeek, today, isEffectiveRest = true, isCompleted = true))

    // Today: Ready vs Completed
    assertEquals(WorkoutDayActionMode.TODAY_READY, WeeklyCycleLogic.resolveDayActionMode(today, today, isEffectiveRest = false, isCompleted = false))
    assertEquals(WorkoutDayActionMode.TODAY_COMPLETED, WeeklyCycleLogic.resolveDayActionMode(today, today, isEffectiveRest = false, isCompleted = true))

    // Past (yesterday & previous week): Completed vs Missed/Log Past
    assertEquals(WorkoutDayActionMode.PAST_COMPLETED, WeeklyCycleLogic.resolveDayActionMode(yesterday, today, isEffectiveRest = false, isCompleted = true))
    assertEquals(WorkoutDayActionMode.PAST_LOG_MISSED, WeeklyCycleLogic.resolveDayActionMode(lastWeek, today, isEffectiveRest = false, isCompleted = false))

    // Future (tomorrow & next week): Planned (never startable)
    assertEquals(WorkoutDayActionMode.FUTURE_PLANNED, WeeklyCycleLogic.resolveDayActionMode(tomorrow, today, isEffectiveRest = false, isCompleted = false))
    assertEquals(WorkoutDayActionMode.FUTURE_PLANNED, WeeklyCycleLogic.resolveDayActionMode(nextWeek, today, isEffectiveRest = false, isCompleted = false))
  }
}
