package com.ironset.app.data.repository

import com.ironset.app.data.cloud.CloudSyncConfig
import com.ironset.app.data.cloud.CloudSyncManager
import com.ironset.app.data.local.dao.UserDao
import com.ironset.app.data.local.dao.WorkoutDao
import com.ironset.app.data.local.entity.UserEntity
import com.ironset.app.data.local.entity.WorkoutDayEntity
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.domain.util.PasswordHasher
import com.ironset.app.domain.util.WeeklyCycleLogic
import com.ironset.app.domain.util.WorkoutLogic
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface AuthResult {
  data class Success(val user: UserEntity) : AuthResult
  data class Error(val message: String) : AuthResult
}

class AuthRepository(
  private val userDao: UserDao,
  private val workoutDao: WorkoutDao,
  private val sessionManager: SessionManager,
  private val cloudSyncManager: CloudSyncManager,
) {
  val activeUserId: Flow<Long?> = sessionManager.loggedInUserId

  fun observeUser(userId: Long): Flow<UserEntity?> = userDao.observeUser(userId)

  suspend fun updateDisplayName(userId: Long, displayName: String) = withContext(Dispatchers.IO) {
    val clean = displayName.trim()
    if (clean.isNotBlank()) {
      userDao.updateDisplayName(userId, clean)
    }
  }

  suspend fun signUp(name: String, email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
    val cleanEmail = email.trim().lowercase()
    val cleanName = name.trim().ifBlank { cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } }

    if (!WorkoutLogic.isValidEmail(cleanEmail)) {
      return@withContext AuthResult.Error("Enter a valid email address.")
    }
    if (password.length < 6) {
      return@withContext AuthResult.Error("Password must be at least 6 characters.")
    }

    if (CloudSyncConfig.isBuildConfigured) {
      if (!cloudSyncManager.isNetworkOnline()) {
        return@withContext AuthResult.Error("No internet connection. Connect once to create your account.")
      }
      val authRes = cloudSyncManager.authenticateAndHydrate(
        email = cleanEmail,
        password = password,
        isSignUp = true,
        ensureLocalUser = { resolvedEmail ->
          upsertLocalUserWithDays(resolvedEmail, cleanName, password)
        },
      )
      return@withContext authRes.fold(
        onSuccess = { localUserId ->
          sessionManager.setLoggedInUser(localUserId)
          val user = userDao.getUserById(localUserId)
            ?: UserEntity(id = localUserId, email = cleanEmail, displayName = cleanName, passwordHash = "", passwordSalt = "")
          AuthResult.Success(user)
        },
        onFailure = { err ->
          AuthResult.Error(friendlyAuthError(err, isSignUp = true))
        },
      )
    }

    // Local offline mode fallback (dev builds without Supabase keys in local.properties)
    if (userDao.findByEmail(cleanEmail) != null) {
      return@withContext AuthResult.Error("An account with this email already exists. Try signing in.")
    }

    val userId = upsertLocalUserWithDays(cleanEmail, cleanName, password)
    sessionManager.setLoggedInUser(userId)
    val user = userDao.getUserById(userId)
      ?: UserEntity(id = userId, email = cleanEmail, displayName = cleanName, passwordHash = "", passwordSalt = "")
    AuthResult.Success(user)
  }

  suspend fun signIn(email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
    val cleanEmail = email.trim().lowercase()
    if (!WorkoutLogic.isValidEmail(cleanEmail)) {
      return@withContext AuthResult.Error("Enter a valid email address.")
    }
    if (password.isBlank()) {
      return@withContext AuthResult.Error("Enter your password.")
    }

    if (CloudSyncConfig.isBuildConfigured) {
      val existingLocal = userDao.findByEmail(cleanEmail)
      if (!cloudSyncManager.isNetworkOnline()) {
        // Returning user on this phone can still sign in completely offline!
        if (existingLocal != null && PasswordHasher.verifyPassword(password, existingLocal.passwordSalt, existingLocal.passwordHash)) {
          ensureDefaultDays(existingLocal.id)
          sessionManager.setLoggedInUser(existingLocal.id)
          return@withContext AuthResult.Success(existingLocal)
        }
        return@withContext AuthResult.Error("No internet connection. Connect once to sign in and restore your workouts.")
      }

      val defaultName = cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
      val authRes = cloudSyncManager.authenticateAndHydrate(
        email = cleanEmail,
        password = password,
        isSignUp = false,
        ensureLocalUser = { resolvedEmail ->
          upsertLocalUserWithDays(resolvedEmail, defaultName, password)
        },
      )
      return@withContext authRes.fold(
        onSuccess = { localUserId ->
          sessionManager.setLoggedInUser(localUserId)
          val user = userDao.getUserById(localUserId)
            ?: UserEntity(id = localUserId, email = cleanEmail, displayName = defaultName, passwordHash = "", passwordSalt = "")
          AuthResult.Success(user)
        },
        onFailure = { err ->
          AuthResult.Error(friendlyAuthError(err, isSignUp = false))
        },
      )
    }

    // Local offline mode fallback (dev builds without Supabase keys)
    val existing = userDao.findByEmail(cleanEmail)
      ?: return@withContext AuthResult.Error("No account found for this email.")

    val valid = PasswordHasher.verifyPassword(password, existing.passwordSalt, existing.passwordHash)
    if (!valid) {
      return@withContext AuthResult.Error("Incorrect password. Please try again.")
    }
    ensureDefaultDays(existing.id)
    sessionManager.setLoggedInUser(existing.id)
    AuthResult.Success(existing)
  }

  suspend fun signOut() {
    val activeId = sessionManager.loggedInUserId.first()
    if (activeId != null) {
      cloudSyncManager.flushBeforeSignOut(activeId)
    }
    cloudSyncManager.disconnect()
    sessionManager.clearSession()
  }

  private suspend fun upsertLocalUserWithDays(email: String, displayName: String, password: String): Long {
    val salt = PasswordHasher.generateSaltHex()
    val hash = PasswordHasher.hashPassword(password, salt)
    val existing = userDao.findByEmail(email)
    val userId = if (existing != null) {
      userDao.updateCredentials(existing.id, hash, salt)
      existing.id
    } else {
      userDao.insertUser(
        UserEntity(
          email = email,
          displayName = displayName,
          passwordHash = hash,
          passwordSalt = salt,
        ),
      )
    }
    ensureDefaultDays(userId)
    return userId
  }

  private fun friendlyAuthError(err: Throwable, isSignUp: Boolean): String {
    if (err is IOException) {
      return if (isSignUp) {
        "No internet connection. Connect once to create your account."
      } else {
        "No internet connection. Connect once to sign in and restore your workouts."
      }
    }
    val raw = err.message.orEmpty()
    return when {
      raw.contains("Invalid login credentials", ignoreCase = true) ->
        "Incorrect email or password."
      raw.contains("User already registered", ignoreCase = true) ->
        "An account with this email already exists. Try signing in."
      raw.isNotBlank() -> raw
      else -> if (isSignUp) "Could not create account. Try again." else "Could not sign in. Try again."
    }
  }

  private suspend fun ensureDefaultDays(userId: Long) {
    val existingDays = workoutDao.getDaysForUser(userId)
    if (existingDays.isEmpty()) {
      val defaultWeek = listOf(
        "MON" to "Monday",
        "TUE" to "Tuesday",
        "WED" to "Wednesday",
        "THU" to "Thursday",
        "FRI" to "Friday",
        "SAT" to "Saturday",
        "SUN" to "Sunday",
      ).mapIndexed { index, (shortName, fullName) ->
        WorkoutDayEntity(
          userId = userId,
          dayIndex = index,
          shortName = shortName,
          fullName = fullName,
        )
      }
      workoutDao.insertDays(defaultWeek)
    }
    if (sessionManager.activeWeekStartIso.first().isNullOrBlank()) {
      sessionManager.setActiveWeekStartIso(WeeklyCycleLogic.weekStartIso(LocalDate.now()))
    }
    seedDefaultProgram(userId)
  }

  private suspend fun seedDefaultProgram(userId: Long) {
    val days = workoutDao.getDaysForUser(userId).sortedBy { it.dayIndex }
    if (days.size < 7) return
    val hasAny = days.any { workoutDao.getExercisesForDay(it.id).isNotEmpty() }
    if (hasAny) return

    for (spec in DefaultHypertrophyProgram.weeklyPlan) {
      val day = days.getOrNull(spec.dayIndex) ?: continue
      workoutDao.updateDayMeta(day.id, spec.customLabel, spec.isRestDay)
      if (!spec.isRestDay) {
        for (ex in spec.exercises) {
          workoutDao.saveExerciseWithTargetSets(
            exercise = com.ironset.app.data.local.entity.ExerciseEntity(
              dayId = day.id,
              name = ex.name,
              muscleGroup = ex.muscleGroup,
              targetSets = ex.targetSets,
              targetReps = ex.targetReps,
              restSeconds = ex.restSeconds,
              imagePath = ex.assetImageUri,
              videoUrl = ex.videoUrl,
              notes = ex.notes,
              repRangeMin = ex.repRangeMin,
              repRangeMax = ex.repRangeMax,
              altName = ex.altName,
              altVideoUrl = ex.altVideoUrl,
              targetRir = ex.targetRir,
            ),
            defaultWeightKg = null,
            initialWarmupSets = ex.warmupSets,
          )
        }
      }
    }
  }
}
