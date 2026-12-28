package com.ironset.app.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ironset.app.data.cloud.CloudSyncConfig
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.RollingScheduleResolver
import com.ironset.app.domain.util.RollingScheduleState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ironSetDataStore by preferencesDataStore(name = "ironset_session")

data class UserProfileDetails(
  val avatarPath: String = "",
  val bio: String = "Hypertrophy & strength training",
  val weightDisplay: String = "",
  val weightKg: Double? = null,
  val heightCm: String = "",
  val birthday: String = "",
  val gender: String = "Male",
  val trainingLevel: String = "Intermediate",
)

data class CloudCredentials(
  val projectUrl: String = CloudSyncConfig.DEFAULT_SUPABASE_URL,
  val anonKey: String = CloudSyncConfig.DEFAULT_SUPABASE_ANON_KEY,
  val accessToken: String = "",
  val refreshToken: String = "",
  val cloudUserId: String = "",
  val email: String = "",
  val lastSyncedAtMs: Long = 0L,
  val pendingSync: Boolean = false,
  val localModifiedAtMs: Long = 0L,
  val autoSyncEnabled: Boolean = true,
) {
  val isProjectConfigured: Boolean get() = CloudSyncConfig.isValidConfig(projectUrl, anonKey)
  val isSignedIn: Boolean get() = isProjectConfigured && accessToken.isNotBlank() && cloudUserId.isNotBlank()
}

class SessionManager(private val context: Context) {
  private object Keys {
    val USER_ID = longPreferencesKey("active_user_id")
    val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DELOAD_WEEK = booleanPreferencesKey("deload_week_enabled")
    val REST_CHIME_ENABLED = booleanPreferencesKey("rest_chime_enabled")
    val WORKOUT_REMINDER_ENABLED = booleanPreferencesKey("workout_reminder_enabled")
    val WORKOUT_REMINDER_HOUR = intPreferencesKey("workout_reminder_hour")
    val FUEL_REMINDER_ENABLED = booleanPreferencesKey("fuel_reminder_enabled")
    val FUEL_REMINDER_HOUR = intPreferencesKey("fuel_reminder_hour")
    val ACTIVE_PROGRAM_KEY = stringPreferencesKey("active_program_key")
    val ACTIVE_PROGRAM_NAME = stringPreferencesKey("active_program_name")
    val SCHEDULE_SKIPPED_DATES = stringPreferencesKey("schedule_skipped_dates")
    val SCHEDULE_REST_SKIPS = stringPreferencesKey("schedule_rest_skips")
    val ACTIVE_WEEK_START_ISO = stringPreferencesKey("active_week_start_iso")

    // Supabase Cloud Sync
    val SUPABASE_URL = stringPreferencesKey("supabase_url")
    val SUPABASE_ANON_KEY = stringPreferencesKey("supabase_anon_key")
    val CLOUD_ACCESS_TOKEN = stringPreferencesKey("cloud_access_token")
    val CLOUD_REFRESH_TOKEN = stringPreferencesKey("cloud_refresh_token")
    val CLOUD_USER_ID = stringPreferencesKey("cloud_user_id")
    val CLOUD_EMAIL = stringPreferencesKey("cloud_email")
    val CLOUD_LAST_SYNCED_MS = longPreferencesKey("cloud_last_synced_ms")
    val CLOUD_PENDING_SYNC = booleanPreferencesKey("cloud_pending_sync")
    val CLOUD_LOCAL_MODIFIED_MS = longPreferencesKey("cloud_local_modified_ms")
    val CLOUD_AUTO_SYNC = booleanPreferencesKey("cloud_auto_sync")

    // Extended User Profile Details
    val PROFILE_AVATAR_PATH = stringPreferencesKey("profile_avatar_path")
    val PROFILE_BIO = stringPreferencesKey("profile_bio")
    val PROFILE_WEIGHT = stringPreferencesKey("profile_weight")
    val PROFILE_WEIGHT_KG = doublePreferencesKey("profile_weight_kg")
    val PROFILE_HEIGHT_CM = stringPreferencesKey("profile_height_cm")
    val PROFILE_BIRTHDAY = stringPreferencesKey("profile_birthday")
    val PROFILE_GENDER = stringPreferencesKey("profile_gender")
    val PROFILE_TRAINING_LEVEL = stringPreferencesKey("profile_training_level")
  }

  val loggedInUserId: Flow<Long?> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.USER_ID]
  }

  val weightUnit: Flow<WeightUnit> = context.ironSetDataStore.data.map { prefs ->
    val raw = prefs[Keys.WEIGHT_UNIT]
    WeightUnit.entries.firstOrNull { it.name == raw } ?: WeightUnit.KG
  }

  val themeMode: Flow<AppThemeMode> = context.ironSetDataStore.data.map { prefs ->
    val raw = prefs[Keys.THEME_MODE]
    AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.DARK
  }

  val isDeloadWeek: Flow<Boolean> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.DELOAD_WEEK] ?: false
  }

  val restChimeEnabled: Flow<Boolean> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.REST_CHIME_ENABLED] ?: true
  }

  val workoutReminderEnabled: Flow<Boolean> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.WORKOUT_REMINDER_ENABLED] ?: false
  }

  val workoutReminderHour: Flow<Int> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.WORKOUT_REMINDER_HOUR] ?: 18
  }

  val fuelReminderEnabled: Flow<Boolean> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.FUEL_REMINDER_ENABLED] ?: false
  }

  val fuelReminderHour: Flow<Int> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.FUEL_REMINDER_HOUR] ?: 21
  }

  val activeProgramKey: Flow<String> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.ACTIVE_PROGRAM_KEY] ?: DEFAULT_PROGRAM_KEY
  }

  val activeProgramName: Flow<String> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.ACTIVE_PROGRAM_NAME] ?: DEFAULT_PROGRAM_NAME
  }

  val rollingSchedule: Flow<RollingScheduleState> = context.ironSetDataStore.data.map { prefs ->
    RollingScheduleState(
      skippedDatesIso = RollingScheduleResolver.decodeSkippedDates(prefs[Keys.SCHEDULE_SKIPPED_DATES]),
      restSkipSteps = RollingScheduleResolver.decodeRestSkipSteps(prefs[Keys.SCHEDULE_REST_SKIPS]),
    )
  }

  val activeWeekStartIso: Flow<String?> = context.ironSetDataStore.data.map { prefs ->
    prefs[Keys.ACTIVE_WEEK_START_ISO]
  }

  val cloudCredentials: Flow<CloudCredentials> = context.ironSetDataStore.data.map { prefs ->
    val savedUrl = prefs[Keys.SUPABASE_URL].orEmpty().ifBlank { CloudSyncConfig.DEFAULT_SUPABASE_URL }
    val savedKey = prefs[Keys.SUPABASE_ANON_KEY].orEmpty().ifBlank { CloudSyncConfig.DEFAULT_SUPABASE_ANON_KEY }
    CloudCredentials(
      projectUrl = savedUrl,
      anonKey = savedKey,
      accessToken = prefs[Keys.CLOUD_ACCESS_TOKEN].orEmpty(),
      refreshToken = prefs[Keys.CLOUD_REFRESH_TOKEN].orEmpty(),
      cloudUserId = prefs[Keys.CLOUD_USER_ID].orEmpty(),
      email = prefs[Keys.CLOUD_EMAIL].orEmpty(),
      lastSyncedAtMs = prefs[Keys.CLOUD_LAST_SYNCED_MS] ?: 0L,
      pendingSync = prefs[Keys.CLOUD_PENDING_SYNC] ?: false,
      localModifiedAtMs = prefs[Keys.CLOUD_LOCAL_MODIFIED_MS] ?: 0L,
      autoSyncEnabled = prefs[Keys.CLOUD_AUTO_SYNC] ?: true,
    )
  }

  suspend fun setLoggedInUser(userId: Long) {
    context.ironSetDataStore.edit { it[Keys.USER_ID] = userId }
  }

  suspend fun clearSession() {
    context.ironSetDataStore.edit { prefs ->
      prefs.remove(Keys.USER_ID)
      prefs.remove(Keys.ACTIVE_PROGRAM_KEY)
      prefs.remove(Keys.ACTIVE_PROGRAM_NAME)
      prefs.remove(Keys.SCHEDULE_SKIPPED_DATES)
      prefs.remove(Keys.SCHEDULE_REST_SKIPS)
      prefs.remove(Keys.ACTIVE_WEEK_START_ISO)
      prefs.remove(Keys.DELOAD_WEEK)
    }
  }

  suspend fun setWeightUnit(unit: WeightUnit) {
    context.ironSetDataStore.edit { it[Keys.WEIGHT_UNIT] = unit.name }
  }

  suspend fun setThemeMode(mode: AppThemeMode) {
    context.ironSetDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setDeloadWeek(enabled: Boolean) {
    context.ironSetDataStore.edit { it[Keys.DELOAD_WEEK] = enabled }
  }

  suspend fun setRestChimeEnabled(enabled: Boolean) {
    context.ironSetDataStore.edit { it[Keys.REST_CHIME_ENABLED] = enabled }
  }

  suspend fun setWorkoutReminder(enabled: Boolean, hour: Int? = null) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.WORKOUT_REMINDER_ENABLED] = enabled
      if (hour != null) prefs[Keys.WORKOUT_REMINDER_HOUR] = hour.coerceIn(5, 23)
    }
  }

  suspend fun setFuelReminder(enabled: Boolean, hour: Int? = null) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.FUEL_REMINDER_ENABLED] = enabled
      if (hour != null) prefs[Keys.FUEL_REMINDER_HOUR] = hour.coerceIn(17, 23)
    }
  }

  suspend fun setActiveProgram(key: String, name: String) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_PROGRAM_KEY] = key
      prefs[Keys.ACTIVE_PROGRAM_NAME] = name
    }
  }

  suspend fun setActiveProgramName(name: String) {
    context.ironSetDataStore.edit { it[Keys.ACTIVE_PROGRAM_NAME] = name }
  }

  suspend fun setRollingSchedule(state: RollingScheduleState) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.SCHEDULE_SKIPPED_DATES] = RollingScheduleResolver.encodeSkippedDates(state.skippedDatesIso)
      prefs[Keys.SCHEDULE_REST_SKIPS] = RollingScheduleResolver.encodeRestSkipSteps(state.restSkipSteps)
    }
  }

  suspend fun clearRollingSchedule() {
    context.ironSetDataStore.edit { prefs ->
      prefs.remove(Keys.SCHEDULE_SKIPPED_DATES)
      prefs.remove(Keys.SCHEDULE_REST_SKIPS)
    }
  }

  suspend fun setActiveWeekStartIso(weekStartIso: String) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_WEEK_START_ISO] = weekStartIso
    }
  }

  suspend fun clearActiveWeekStartIso() {
    context.ironSetDataStore.edit { prefs ->
      prefs.remove(Keys.ACTIVE_WEEK_START_ISO)
    }
  }

  suspend fun saveCloudConfig(url: String, anonKey: String) {
    val cleanUrl = CloudSyncConfig.normalizeBaseUrl(url)
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.SUPABASE_URL] = cleanUrl
      prefs[Keys.SUPABASE_ANON_KEY] = anonKey.trim()
    }
  }

  suspend fun saveCloudSession(
    accessToken: String,
    refreshToken: String,
    cloudUserId: String,
    email: String,
  ) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.CLOUD_ACCESS_TOKEN] = accessToken
      prefs[Keys.CLOUD_REFRESH_TOKEN] = refreshToken
      prefs[Keys.CLOUD_USER_ID] = cloudUserId
      prefs[Keys.CLOUD_EMAIL] = email
    }
  }

  suspend fun setLastSyncedAt(timestampMs: Long) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.CLOUD_LAST_SYNCED_MS] = timestampMs
    }
  }

  suspend fun markLocalPendingSync(timestampMs: Long = System.currentTimeMillis()) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.CLOUD_PENDING_SYNC] = true
      prefs[Keys.CLOUD_LOCAL_MODIFIED_MS] = timestampMs
    }
  }

  suspend fun clearPendingSync(syncedAtMs: Long) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.CLOUD_PENDING_SYNC] = false
      prefs[Keys.CLOUD_LAST_SYNCED_MS] = syncedAtMs
    }
  }

  suspend fun setAutoSyncEnabled(enabled: Boolean) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.CLOUD_AUTO_SYNC] = enabled
    }
  }

  val userProfileDetails: Flow<UserProfileDetails> = context.ironSetDataStore.data.map { prefs ->
    val legacyWeightStr = prefs[Keys.PROFILE_WEIGHT].orEmpty()
    val storedWeightKg = prefs[Keys.PROFILE_WEIGHT_KG] ?: legacyWeightStr.toDoubleOrNull()?.takeIf { it > 0.0 }
    UserProfileDetails(
      avatarPath = prefs[Keys.PROFILE_AVATAR_PATH].orEmpty(),
      bio = prefs[Keys.PROFILE_BIO].orEmpty().ifBlank { "Hypertrophy & strength training" },
      weightDisplay = legacyWeightStr,
      weightKg = storedWeightKg,
      heightCm = prefs[Keys.PROFILE_HEIGHT_CM].orEmpty(),
      birthday = prefs[Keys.PROFILE_BIRTHDAY].orEmpty(),
      gender = prefs[Keys.PROFILE_GENDER].orEmpty().ifBlank { "Male" },
      trainingLevel = prefs[Keys.PROFILE_TRAINING_LEVEL].orEmpty().ifBlank { "Intermediate" },
    )
  }

  suspend fun saveUserProfileDetails(details: UserProfileDetails) {
    context.ironSetDataStore.edit { prefs ->
      prefs[Keys.PROFILE_AVATAR_PATH] = details.avatarPath
      prefs[Keys.PROFILE_BIO] = details.bio.trim()
      prefs[Keys.PROFILE_WEIGHT] = details.weightDisplay.trim()
      val kg = details.weightKg
      if (kg != null && kg > 0.0) {
        prefs[Keys.PROFILE_WEIGHT_KG] = kg
      } else {
        prefs.remove(Keys.PROFILE_WEIGHT_KG)
      }
      prefs[Keys.PROFILE_HEIGHT_CM] = details.heightCm.trim()
      prefs[Keys.PROFILE_BIRTHDAY] = details.birthday.trim()
      prefs[Keys.PROFILE_GENDER] = details.gender.ifBlank { "Male" }
      prefs[Keys.PROFILE_TRAINING_LEVEL] = details.trainingLevel.ifBlank { "Intermediate" }
    }
  }

  suspend fun clearCloudSession() {
    context.ironSetDataStore.edit { prefs ->
      prefs.remove(Keys.CLOUD_ACCESS_TOKEN)
      prefs.remove(Keys.CLOUD_REFRESH_TOKEN)
      prefs.remove(Keys.CLOUD_USER_ID)
      prefs.remove(Keys.CLOUD_EMAIL)
      prefs.remove(Keys.CLOUD_LAST_SYNCED_MS)
      prefs.remove(Keys.CLOUD_PENDING_SYNC)
      prefs.remove(Keys.CLOUD_LOCAL_MODIFIED_MS)
    }
  }

  companion object {
    const val DEFAULT_PROGRAM_KEY = "builtin:hypertrophy_6d_ppl"
    const val DEFAULT_PROGRAM_NAME = "6-Day Science-Based Hypertrophy"
  }
}
