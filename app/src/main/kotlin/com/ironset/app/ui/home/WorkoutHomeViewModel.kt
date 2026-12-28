package com.ironset.app.ui.home

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ironset.app.data.backup.BackupManager
import com.ironset.app.data.cloud.CloudSyncConfig
import com.ironset.app.data.cloud.CloudSyncManager
import com.ironset.app.data.cloud.CloudSyncStatus
import com.ironset.app.data.local.entity.DateSessionEntity
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.local.entity.ExerciseProgressLogEntity
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ProgramTemplateEntity
import com.ironset.app.data.local.entity.UserEntity
import com.ironset.app.data.local.entity.WorkoutLogEntity
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.data.preferences.UserProfileDetails
import com.ironset.app.data.repository.AuthRepository
import com.ironset.app.data.repository.DateSessionCodec
import com.ironset.app.data.repository.DateSessionRepository
import com.ironset.app.data.repository.LibraryExercise
import com.ironset.app.data.repository.ProgramRepository
import com.ironset.app.data.repository.ProgressRepository
import com.ironset.app.data.repository.WorkoutRepository
import com.ironset.app.data.util.ImageStorageHelper
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.model.RestTimerState
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.CalendarDateScope
import com.ironset.app.domain.util.DetectedPr
import com.ironset.app.domain.util.PersonalRecordLogic
import com.ironset.app.domain.util.PrCelebrationEvent
import com.ironset.app.domain.util.ResolvedDatePlan
import com.ironset.app.domain.util.RollingScheduleResolver
import com.ironset.app.domain.util.RollingScheduleState
import com.ironset.app.domain.util.SupersetLogic
import com.ironset.app.domain.util.WeeklyCycleLogic
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.system.CompletedSessionSummary
import com.ironset.app.system.LiveWorkoutSessionState
import com.ironset.app.system.ReminderScheduler
import com.ironset.app.system.RestTimerController
import com.ironset.app.system.WorkoutSessionController
import com.ironset.app.widget.IronSetTodayWidgetProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class DeckCalendarMode {
  DAY,
  MONTH,
  YEAR,
}

data class ResolvedDisplayDay(
  val date: LocalDate,
  val dayWithExercises: DayWithExercises,
  val plan: ResolvedDatePlan,
  val usesDateSession: Boolean,
)

data class WorkoutHomeUiState(
  val user: UserEntity? = null,
  val days: List<DayWithExercises> = emptyList(),
  val todayDate: LocalDate = LocalDate.now(),
  val displayedWeekStart: LocalDate = WeeklyCycleLogic.weekStartDate(LocalDate.now()),
  val displayedWeekSessions: Map<String, DateSessionEntity> = emptyMap(),
  val todayDayIndex: Int = (LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6),
  val selectedDayIndex: Int = (LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6),
  val pagerSyncToken: Int = 0,
  val calendarMode: DeckCalendarMode = DeckCalendarMode.DAY,
  val displayedYearMonth: YearMonth = YearMonth.now(),
  val rollingSchedule: RollingScheduleState = RollingScheduleState(),
  val loggedDatesIso: Set<String> = emptySet(),
  val selectedDateWorkoutLog: WorkoutLogEntity? = null,
  val selectedDateExerciseLogs: List<ExerciseProgressLogEntity> = emptyList(),
  val currentStreakDays: Int = 0,
  val expandedExerciseIds: Set<Long> = emptySet(),
  val weightUnit: WeightUnit = WeightUnit.KG,
  val themeMode: AppThemeMode = AppThemeMode.DARK,
  val isDeloadWeek: Boolean = false,
  val restChimeEnabled: Boolean = true,
  val workoutReminderEnabled: Boolean = false,
  val workoutReminderHour: Int = 18,
  val fuelReminderEnabled: Boolean = false,
  val fuelReminderHour: Int = 21,
  val activeProgramName: String = "6-Day Science-Based Hypertrophy",
  val savedTemplates: List<ProgramTemplateEntity> = emptyList(),
  val isCloudConfigured: Boolean = CloudSyncConfig.isBuildConfigured,
  val isCloudSynced: Boolean = false,
  val isCloudSyncing: Boolean = false,
  val cloudSyncSummary: String = "Saved offline on this device",
  val statusMessage: String? = null,
) {
  val selectedDay: DayWithExercises? get() = days.getOrNull(selectedDayIndex)
  val baseRestSlotIndices: Set<Int> get() = days.filter { it.day.isRestDay }.map { it.day.dayIndex }.toSet()
  val currentWeekStart: LocalDate get() = WeeklyCycleLogic.weekStartDate(todayDate)
  val isViewingCurrentWeek: Boolean get() = displayedWeekStart == currentWeekStart
  val currentWeekDates: List<LocalDate> get() = WeeklyCycleLogic.currentWeekDates(todayDate)
  val displayedWeekDates: List<LocalDate> get() = List(7) { displayedWeekStart.plusDays(it.toLong()) }
  val activeDate: LocalDate
    get() = displayedWeekDates.getOrElse(selectedDayIndex) { todayDate }
  val activeDateScope: CalendarDateScope
    get() = WeeklyCycleLogic.classifyDate(activeDate, todayDate)
  val activeDatePlan: ResolvedDatePlan
    get() = resolveDate(activeDate)
  val activeDisplayDay: ResolvedDisplayDay?
    get() = resolveDisplayDayForDate(activeDate)
  val activeResolvedDay: DayWithExercises?
    get() = activeDisplayDay?.dayWithExercises ?: selectedDay

  fun resolveDate(date: LocalDate): ResolvedDatePlan =
    RollingScheduleResolver.resolve(date, baseRestSlotIndices, rollingSchedule)

  /**
   * True when [resolvedDay]'s live Room checkmarks belong to [date] (either fresh/unstamped,
   * or stamped with [date] itself). False when a rolling-schedule pull-forward caused two
   * dates in the same week to share a slot and the live checkmarks belong to the other date.
   */
  fun isLiveSlotMatchingDate(date: LocalDate, resolvedDay: DayWithExercises): Boolean {
    if (WeeklyCycleLogic.classifyDate(date, todayDate) != CalendarDateScope.CURRENT_WEEK) return false
    val stamped = resolvedDay.day.sessionDateIso
    return stamped.isNullOrBlank() || stamped == date.toString()
  }

  /**
   * Resolves the exact editable [DayWithExercises] & [ResolvedDatePlan] for ANY calendar date
   * across past, current, or future weeks:
   * - Current week matching live slot -> uses live Room `workout_days`/`exercises`/`exercise_sets`.
   * - Any date with a saved `DateSessionEntity` (past week, future week, or reused current-week slot)
   *   -> uses its exact saved exercises, weights, reps & checkmarks.
   * - Non-current week date with no saved session yet -> projects the base split cleanly unchecked
   *   with synthetic IDs so first edit materializes an independent per-date session without leaking.
   */
  fun resolveDisplayDayForDate(date: LocalDate): ResolvedDisplayDay? {
    if (days.isEmpty()) return null
    val plan = resolveDate(date)
    val templateDay = days.firstOrNull { it.day.dayIndex == plan.slotIndex }
      ?: days.getOrNull((date.dayOfWeek.value - 1).coerceIn(0, 6))
      ?: return null
    val dateIso = date.toString()
    val savedSession = displayedWeekSessions[dateIso]
    val scope = WeeklyCycleLogic.classifyDate(date, todayDate)

    if (scope == CalendarDateScope.CURRENT_WEEK) {
      if (isLiveSlotMatchingDate(date, templateDay)) {
        return ResolvedDisplayDay(
          date = date,
          dayWithExercises = templateDay,
          plan = plan,
          usesDateSession = false,
        )
      }
      if (savedSession != null) {
        val effectivePlan = plan.copy(isEffectiveRest = plan.isSkippedRest || savedSession.isRestDay)
        return ResolvedDisplayDay(
          date = date,
          dayWithExercises = DateSessionCodec.toDayWithExercises(date, savedSession),
          plan = effectivePlan,
          usesDateSession = true,
        )
      }
      // Same-week reused slot for today/later date before first tap: start clean & switch live slot on first tap
      return ResolvedDisplayDay(
        date = date,
        dayWithExercises = templateDay.copy(
          day = templateDay.day.copy(isCompleted = false, completedAt = null, sessionDateIso = null),
          exercises = templateDay.exercises.map { ex ->
            ex.copy(
              exercise = ex.exercise.copy(isCompleted = false),
              sets = ex.sets.map { s -> s.copy(isCompleted = false) },
            )
          },
        ),
        plan = plan,
        usesDateSession = false,
      )
    }

    // Past or future week: always isolated in DateSessionEntity so edits never leak into other weeks!
    if (savedSession != null) {
      val effectivePlan = plan.copy(isEffectiveRest = plan.isSkippedRest || savedSession.isRestDay)
      return ResolvedDisplayDay(
        date = date,
        dayWithExercises = DateSessionCodec.toDayWithExercises(date, savedSession),
        plan = effectivePlan,
        usesDateSession = true,
      )
    }

    return ResolvedDisplayDay(
      date = date,
      dayWithExercises = DateSessionCodec.projectTemplateUnchecked(date, templateDay, plan.isEffectiveRest),
      plan = plan,
      usesDateSession = true,
    )
  }

  fun isDateCompletedForDisplay(display: ResolvedDisplayDay): Boolean {
    if (display.plan.isEffectiveRest) return false
    return display.dayWithExercises.day.isCompleted ||
      (!display.usesDateSession && display.date.isBefore(todayDate) && display.date.toString() in loggedDatesIso)
  }

  val completedDaysCount: Int
    get() {
      if (days.isEmpty()) return 0
      return displayedWeekDates.count { date ->
        val display = resolveDisplayDayForDate(date) ?: return@count false
        isDateCompletedForDisplay(display)
      }
    }

  val activeTrainingDaysCount: Int
    get() {
      if (days.isEmpty()) return 0
      return displayedWeekDates.count { date ->
        val display = resolveDisplayDayForDate(date) ?: return@count false
        !display.plan.isEffectiveRest && display.dayWithExercises.exercises.isNotEmpty()
      }
    }

  val hasAnyExercisesInWeek: Boolean get() = days.any { it.exercises.isNotEmpty() }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutHomeViewModel(
  private val appContext: Context,
  private val userId: Long,
  private val authRepository: AuthRepository,
  private val workoutRepository: WorkoutRepository,
  private val progressRepository: ProgressRepository,
  private val dateSessionRepository: DateSessionRepository,
  private val programRepository: ProgramRepository,
  private val backupManager: BackupManager,
  private val cloudSyncManager: CloudSyncManager,
  private val sessionManager: SessionManager,
  private val imageStorageHelper: ImageStorageHelper,
  private val restTimerController: RestTimerController,
  private val workoutSessionController: WorkoutSessionController,
) : ViewModel() {

  private val todayDate = MutableStateFlow(LocalDate.now())
  private val displayedWeekStart = MutableStateFlow(WeeklyCycleLogic.weekStartDate(LocalDate.now()))
  private val selectedDayIndex = MutableStateFlow((LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6))
  private val pagerSyncToken = MutableStateFlow(0)
  private val calendarMode = MutableStateFlow(DeckCalendarMode.DAY)
  private val displayedYearMonth = MutableStateFlow(YearMonth.now())
  private val expandedExerciseIds = MutableStateFlow<Set<Long>>(emptySet())
  private val statusMessage = MutableStateFlow<String?>(null)
  private val _completedSummary = MutableStateFlow<CompletedSessionSummary?>(null)
  private val _prCelebration = MutableStateFlow<PrCelebrationEvent?>(null)
  private var prCelebrationCounter = 0L
  private val sessionPrsByDate = mutableMapOf<String, List<DetectedPr>>()

  init {
    onForegroundResume()
  }

  val restTimerState: StateFlow<RestTimerState> = restTimerController.state
  val liveSessionState: StateFlow<LiveWorkoutSessionState> = workoutSessionController.state
  val completedSessionSummary: StateFlow<CompletedSessionSummary?> = _completedSummary

  /** Latest per-set PR awaiting its celebration overlay; latest wins, never queued. */
  val prCelebration: StateFlow<PrCelebrationEvent?> = _prCelebration

  /** Clears the celebration only if [id] is still the current one. */
  fun dismissPrCelebration(id: Long) {
    if (_prCelebration.value?.id == id) _prCelebration.value = null
  }

  val profileDetails: StateFlow<UserProfileDetails> = sessionManager.userProfileDetails.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = UserProfileDetails(),
  )

  private data class CoreUi(
    val today: LocalDate,
    val weekStart: LocalDate,
    val selectedIndex: Int,
    val syncToken: Int,
    val calMode: DeckCalendarMode,
    val yearMonth: YearMonth,
    val expandedIds: Set<Long>,
    val message: String?,
  )

  private data class PrefsUi(
    val unit: WeightUnit,
    val theme: AppThemeMode,
    val isDeload: Boolean,
    val restChime: Boolean,
    val rollingSchedule: RollingScheduleState,
  )

  private data class CloudUi(
    val configured: Boolean,
    val synced: Boolean,
    val syncing: Boolean,
    val summary: String,
  )

  private data class HistoryUi(
    val loggedDatesIso: Set<String>,
    val currentStreakDays: Int,
    val selectedDateLog: WorkoutLogEntity?,
    val selectedDateExercises: List<ExerciseProgressLogEntity>,
    val weekSessions: Map<String, DateSessionEntity>,
  )

  private data class SystemUi(
    val workoutRemOn: Boolean,
    val workoutRemHour: Int,
    val fuelRemOn: Boolean,
    val fuelRemHour: Int,
    val activeProgram: String,
    val templates: List<ProgramTemplateEntity>,
    val cloud: CloudUi,
    val history: HistoryUi,
  )

  private val activeDateIsoFlow = combine(
    displayedWeekStart,
    selectedDayIndex,
  ) { weekStart, idx ->
    weekStart.plusDays(idx.coerceIn(0, 6).toLong()).toString()
  }.distinctUntilChanged()

  private val weekSessionsFlow = displayedWeekStart.flatMapLatest { weekStart ->
    dateSessionRepository.observeWeekSessions(userId, weekStart)
  }

  private val selectedDateHistoryFlow = activeDateIsoFlow.flatMapLatest { dateIso ->
    combine(
      progressRepository.observeWorkoutLogByDate(userId, dateIso),
      progressRepository.observeExerciseProgressByDate(userId, dateIso),
    ) { wLog, exLogs -> wLog to exLogs }
  }

  private val historyFlow = combine(
    progressRepository.observeWorkoutLogs(userId),
    todayDate,
    selectedDateHistoryFlow,
    weekSessionsFlow,
  ) { logs, today, (selLog, selExLogs), weekSessions ->
    val loggedDates = logs.map { it.dateIso }.toSet()
    HistoryUi(
      loggedDatesIso = loggedDates,
      currentStreakDays = WorkoutLogic.computeCurrentStreakDays(loggedDates, today),
      selectedDateLog = selLog,
      selectedDateExercises = selExLogs,
      weekSessions = weekSessions.associateBy { it.dateIso },
    )
  }

  private val calendarStateFlow = combine(
    todayDate,
    displayedWeekStart,
    calendarMode,
    displayedYearMonth,
    pagerSyncToken,
  ) { today, weekStart, mode, ym, token -> listOf(today, weekStart, mode, ym, token) }

  private val coreFlow = combine(
    selectedDayIndex,
    calendarStateFlow,
    expandedExerciseIds,
    statusMessage,
  ) { idx, cal, expanded, msg ->
    CoreUi(
      today = cal[0] as LocalDate,
      weekStart = cal[1] as LocalDate,
      selectedIndex = idx,
      calMode = cal[2] as DeckCalendarMode,
      yearMonth = cal[3] as YearMonth,
      syncToken = cal[4] as Int,
      expandedIds = expanded,
      message = msg,
    )
  }

  private val prefsFlow = combine(
    sessionManager.weightUnit,
    sessionManager.themeMode,
    sessionManager.isDeloadWeek,
    sessionManager.restChimeEnabled,
    sessionManager.rollingSchedule,
  ) { unit, theme, deload, chime, rolling -> PrefsUi(unit, theme, deload, chime, rolling) }

  private val reminderFlow = combine(
    sessionManager.workoutReminderEnabled,
    sessionManager.workoutReminderHour,
    sessionManager.fuelReminderEnabled,
    sessionManager.fuelReminderHour,
  ) { wOn, wH, fOn, fH -> listOf(wOn, wH, fOn, fH) }

  private val cloudSummaryFlow = combine(
    cloudSyncManager.syncStatus,
    sessionManager.cloudCredentials,
  ) { status, creds ->
    val configured = creds.isProjectConfigured
    when (status) {
      CloudSyncStatus.NotConfigured -> CloudUi(
        configured = false,
        synced = false,
        syncing = false,
        summary = "Saved offline on this device",
      )
      CloudSyncStatus.SignedOut -> CloudUi(
        configured = configured,
        synced = false,
        syncing = false,
        summary = if (configured) "Offline · Sign in online to sync" else "Saved offline on this device",
      )
      CloudSyncStatus.Syncing -> CloudUi(
        configured = configured,
        synced = false,
        syncing = true,
        summary = "Syncing account...",
      )
      is CloudSyncStatus.Synced -> CloudUi(
        configured = configured,
        synced = true,
        syncing = false,
        summary = "Synced · ${formatSyncAge(status.lastSyncedAtMs)}",
      )
      is CloudSyncStatus.OfflinePending -> CloudUi(
        configured = configured,
        synced = false,
        syncing = false,
        summary = "Offline · Will auto-sync when online",
      )
      is CloudSyncStatus.Error -> CloudUi(
        configured = configured,
        synced = false,
        syncing = false,
        summary = "Sync paused · Tap Sync to retry",
      )
    }
  }

  private val systemFlow = combine(
    reminderFlow,
    sessionManager.activeProgramName,
    programRepository.observeSavedTemplates(userId),
    cloudSummaryFlow,
    historyFlow,
  ) { rem, activeProg, templates, cloud, history ->
    SystemUi(
      workoutRemOn = rem[0] as Boolean,
      workoutRemHour = rem[1] as Int,
      fuelRemOn = rem[2] as Boolean,
      fuelRemHour = rem[3] as Int,
      activeProgram = activeProg,
      templates = templates,
      cloud = cloud,
      history = history,
    )
  }

  val uiState: StateFlow<WorkoutHomeUiState> = combine(
    authRepository.observeUser(userId),
    workoutRepository.observeDays(userId),
    coreFlow,
    prefsFlow,
    systemFlow,
  ) { user, days, core, prefs, sys ->
    val safeIndex = core.selectedIndex.coerceIn(0, (days.size - 1).coerceAtLeast(0))
    val currentTodayIdx = (core.today.dayOfWeek.value - 1).coerceIn(0, 6)
    WorkoutHomeUiState(
      user = user,
      days = days,
      todayDate = core.today,
      displayedWeekStart = core.weekStart,
      displayedWeekSessions = sys.history.weekSessions,
      todayDayIndex = currentTodayIdx,
      selectedDayIndex = safeIndex,
      pagerSyncToken = core.syncToken,
      calendarMode = core.calMode,
      displayedYearMonth = core.yearMonth,
      rollingSchedule = prefs.rollingSchedule,
      loggedDatesIso = sys.history.loggedDatesIso,
      selectedDateWorkoutLog = sys.history.selectedDateLog,
      selectedDateExerciseLogs = sys.history.selectedDateExercises,
      currentStreakDays = sys.history.currentStreakDays,
      expandedExerciseIds = core.expandedIds,
      weightUnit = prefs.unit,
      themeMode = prefs.theme,
      isDeloadWeek = prefs.isDeload,
      restChimeEnabled = prefs.restChime,
      workoutReminderEnabled = sys.workoutRemOn,
      workoutReminderHour = sys.workoutRemHour,
      fuelReminderEnabled = sys.fuelRemOn,
      fuelReminderHour = sys.fuelRemHour,
      activeProgramName = sys.activeProgram,
      savedTemplates = sys.templates,
      isCloudConfigured = sys.cloud.configured,
      isCloudSynced = sys.cloud.synced,
      isCloudSyncing = sys.cloud.syncing,
      cloudSyncSummary = sys.cloud.summary,
      statusMessage = core.message,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = WorkoutHomeUiState(),
  )

  fun onForegroundResume() {
    viewModelScope.launch {
      val now = LocalDate.now()
      val previousToday = todayDate.value
      if (now != previousToday) {
        val prevWeekStart = WeeklyCycleLogic.weekStartDate(previousToday)
        val newWeekStart = WeeklyCycleLogic.weekStartDate(now)
        val prevTodayIdx = (previousToday.dayOfWeek.value - 1).coerceIn(0, 6)
        todayDate.value = now
        if (displayedYearMonth.value == YearMonth.from(previousToday)) {
          displayedYearMonth.value = YearMonth.from(now)
        }
        if (displayedWeekStart.value == prevWeekStart) {
          displayedWeekStart.value = newWeekStart
          if (selectedDayIndex.value == prevTodayIdx || newWeekStart != prevWeekStart) {
            selectedDayIndex.value = (now.dayOfWeek.value - 1).coerceIn(0, 6)
            pagerSyncToken.update { it + 1 }
          }
        }
      }

      val rolledOver = workoutRepository.ensureCurrentWeekFresh(
        userId = userId,
        sessionManager = sessionManager,
        progressRepository = progressRepository,
        today = now,
      )
      if (rolledOver) {
        expandedExerciseIds.value = emptySet()
        refreshWidget()
        scheduleCloudPush()
      }
    }
  }

  fun selectDay(index: Int) {
    val next = index.coerceIn(0, 6)
    if (selectedDayIndex.value != next) {
      expandedExerciseIds.value = emptySet()
    }
    selectedDayIndex.value = next
  }

  /**
   * Opens the tapped calendar date inside its full 7-day week deck centered on that day.
   */
  fun openDateInWeekDeck(date: LocalDate) {
    displayedWeekStart.value = WeeklyCycleLogic.weekStartDate(date)
    displayedYearMonth.value = YearMonth.from(date)
    selectedDayIndex.value = (date.dayOfWeek.value - 1).coerceIn(0, 6)
    calendarMode.value = DeckCalendarMode.DAY
    expandedExerciseIds.value = emptySet()
    pagerSyncToken.update { it + 1 }
  }

  /**
   * Steps back one ISO week (from Monday -> lands on Sunday of the previous week for continuous scrolling).
   */
  fun goToPreviousWeek(landOnSunday: Boolean = true) {
    val nextWeekStart = displayedWeekStart.value.minusWeeks(1)
    displayedWeekStart.value = nextWeekStart
    displayedYearMonth.value = YearMonth.from(nextWeekStart.plusDays(if (landOnSunday) 6 else 0))
    selectedDayIndex.value = if (landOnSunday) 6 else 0
    expandedExerciseIds.value = emptySet()
    pagerSyncToken.update { it + 1 }
  }

  /**
   * Steps forward one ISO week (from Sunday -> lands on Monday of the next week for continuous scrolling).
   */
  fun goToNextWeek(landOnMonday: Boolean = true) {
    val nextWeekStart = displayedWeekStart.value.plusWeeks(1)
    displayedWeekStart.value = nextWeekStart
    displayedYearMonth.value = YearMonth.from(nextWeekStart.plusDays(if (landOnMonday) 0 else 6))
    selectedDayIndex.value = if (landOnMonday) 0 else 6
    expandedExerciseIds.value = emptySet()
    pagerSyncToken.update { it + 1 }
  }

  fun selectToday() {
    val now = LocalDate.now()
    todayDate.value = now
    displayedWeekStart.value = WeeklyCycleLogic.weekStartDate(now)
    calendarMode.value = DeckCalendarMode.DAY
    displayedYearMonth.value = YearMonth.from(now)
    selectedDayIndex.value = (now.dayOfWeek.value - 1).coerceIn(0, 6)
    expandedExerciseIds.value = emptySet()
    pagerSyncToken.update { it + 1 }
  }

  fun toggleExerciseExpanded(exerciseId: Long) {
    expandedExerciseIds.update { current ->
      if (exerciseId in current) current - exerciseId else current + exerciseId
    }
  }

  fun toggleExerciseCompleted(exerciseId: Long, completed: Boolean) {
    val state = uiState.value
    val targetDate = state.activeDate
    val targetDateIso = targetDate.toString()
    if (targetDate.isAfter(state.todayDate)) {
      val fmt = targetDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
      showMessage("Upcoming workout · Checkmarks unlock on $fmt")
      return
    }

    viewModelScope.launch {
      if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        val (dayDone, ex) = dateSessionRepository.toggleExerciseCompleted(
          userId = userId,
          date = targetDate,
          syntheticExerciseId = exerciseId,
          completed = completed,
          rollingSchedule = state.rollingSchedule,
        )
        if (completed) {
          expandedExerciseIds.update { it - exerciseId }
          if (dayDone) {
            skipRestTimer()
            showMessage("Day complete — saved to history")
          } else if (ex != null && targetDate == state.todayDate) {
            startRestTimer(exerciseName = ex.name, seconds = ex.restSeconds.takeIf { it > 0 } ?: 90)
          }
        } else {
          skipRestTimer()
        }
        refreshWidget()
        scheduleCloudPush()
        return@launch
      }

      val owningDayId = workoutRepository.getDayIdForExercise(exerciseId)
      if (owningDayId != null) {
        workoutRepository.prepareSlotForDateIfReused(userId, owningDayId, targetDate, progressRepository)
      }
      val exercise = if (completed) workoutRepository.getExerciseWithSets(exerciseId)?.exercise else null
      val dayId = workoutRepository.toggleExerciseCompleted(exerciseId, completed, sessionDateIso = targetDateIso)
      if (dayId != null) {
        progressRepository.syncDaySessionLog(userId, dayId, targetDate)
        dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
      }
      if (completed) {
        expandedExerciseIds.update { it - exerciseId }
        val dayFinished = dayId != null && workoutRepository.isDayCompleted(dayId)
        if (dayFinished) {
          skipRestTimer()
          showMessage("Day complete — saved to history")
        } else if (exercise != null && targetDate == state.todayDate) {
          val restSecs = exercise.restSeconds.takeIf { it > 0 } ?: 90
          startRestTimer(exerciseName = exercise.name, seconds = restSecs)
        }
      } else {
        skipRestTimer()
      }
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun toggleSetCompleted(exerciseName: String, restSeconds: Int, set: ExerciseSetEntity, completed: Boolean) {
    val state = uiState.value
    val targetDate = state.activeDate
    val targetDateIso = targetDate.toString()
    if (targetDate.isAfter(state.todayDate)) {
      val fmt = targetDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
      showMessage("Upcoming workout · Checkmarks unlock on $fmt")
      return
    }

    viewModelScope.launch {
      // Check for real-time Personal Record before syncing today's log
      val detectedPr = if (completed && !set.isWarmup) {
        val history = progressRepository.getExerciseProgressOnce(userId)
        PersonalRecordLogic.detectNewPr(
          exerciseName = exerciseName,
          weightKg = set.weightKg,
          reps = set.reps,
          isWarmup = set.isWarmup,
          currentDateIso = targetDateIso,
          historicalLogs = history,
        )
      } else {
        null
      }

      val dayFinished: Boolean
      val liveDayId: Long?
      if (set.id < 0L || state.activeDisplayDay?.usesDateSession == true) {
        liveDayId = null
        dayFinished = dateSessionRepository.toggleSetCompleted(
          userId = userId,
          date = targetDate,
          syntheticSetId = set.id,
          completed = completed,
          rollingSchedule = state.rollingSchedule,
        )
      } else {
        val owningDayId = workoutRepository.getDayIdForSet(set.id)
        if (owningDayId != null) {
          workoutRepository.prepareSlotForDateIfReused(userId, owningDayId, targetDate, progressRepository)
        }
        val dayId = workoutRepository.toggleSetCompleted(set.id, completed, sessionDateIso = targetDateIso)
        liveDayId = dayId
        if (dayId != null) {
          progressRepository.syncDaySessionLog(userId, dayId, targetDate)
          dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
        }
        dayFinished = completed && dayId != null && workoutRepository.isDayCompleted(dayId)
      }

      if (detectedPr != null) {
        workoutSessionController.recordPr(detectedPr)
        val existing = sessionPrsByDate[targetDateIso].orEmpty().filterNot {
          it.exerciseName.equals(detectedPr.exerciseName, ignoreCase = true) && it.kind == detectedPr.kind
        }
        sessionPrsByDate[targetDateIso] = existing + detectedPr
        // Non-modal celebration overlay replaces the old snackbar; a newer PR
        // simply overwrites a still-showing one (latest wins, no stacking).
        _prCelebration.value = PrCelebrationEvent(id = ++prCelebrationCounter, pr = detectedPr)
      }

      if (!completed) {
        // Unmarking a set immediately hides & resets any running rest timer
        skipRestTimer()
      } else if (dayFinished) {
        skipRestTimer()
        if (workoutSessionController.state.value.isActive) {
          finishLiveSession()
        } else if (detectedPr == null) {
          showMessage("Day complete — saved to history")
        }
      } else if (!set.isWarmup && targetDate == state.todayDate) {
        // Read fresh post-toggle exercises straight from DB so SupersetLogic sees the updated set count!
        val dayExercises = if (liveDayId != null) {
          workoutRepository.getExercisesWithSetsForDay(liveDayId)
        } else {
          dateSessionRepository.getSession(userId, targetDateIso)
            ?.let { DateSessionCodec.toDayWithExercises(targetDate, it).sortedExercises }
            ?: uiState.value.activeDisplayDay?.dayWithExercises?.sortedExercises.orEmpty()
        }
        val currentEx = dayExercises.firstOrNull { ex -> ex.sets.any { it.id == set.id } }
        val nextPartner = currentEx?.let { SupersetLogic.nextSupersetPartnerForRound(it, dayExercises) }
        if (nextPartner != null) {
          if (detectedPr == null) {
            showMessage("Superset → Move to $nextPartner")
          }
        } else {
          val restSecs = restSeconds.takeIf { it > 0 } ?: 90
          startRestTimer(exerciseName = exerciseName, seconds = restSecs)
        }
      }
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun cycleExerciseSupersetGroup(exerciseId: Long) {
    val state = uiState.value
    val targetDate = state.activeDate
    val exercises = state.activeDisplayDay?.dayWithExercises?.sortedExercises.orEmpty()
    val current = exercises.firstOrNull { it.exercise.id == exerciseId }?.exercise ?: return
    val groups = listOf<String?>(null, "A", "B", "C")
    val nextIdx = (groups.indexOf(current.supersetGroupId).coerceAtLeast(0) + 1) % groups.size
    val nextGroup = groups[nextIdx]

    viewModelScope.launch {
      if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.updateSupersetGroup(userId, targetDate, exerciseId, nextGroup, state.rollingSchedule)
      } else {
        workoutRepository.updateExerciseSupersetGroup(exerciseId, nextGroup)
        val dayId = workoutRepository.getDayIdForExercise(exerciseId)
        if (dayId != null) {
          dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
        }
      }
      showMessage(if (nextGroup != null) "Linked to Superset $nextGroup" else "Removed from superset")
      scheduleCloudPush()
    }
  }

  fun startLiveSession() {
    val state = uiState.value
    val activeDate = state.activeDate
    if (activeDate != state.todayDate) {
      showMessage(
        if (activeDate.isBefore(state.todayDate)) {
          "Log past sets directly below — live timer is for today's workout"
        } else {
          "Upcoming workout — plan exercises now and start on that day"
        },
      )
      return
    }
    val label = state.activeDisplayDay?.dayWithExercises?.day?.customLabel
      ?.ifBlank { activeDate.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() } }
      ?: "Workout"
    workoutSessionController.start(dateIso = activeDate.toString(), splitLabel = label)
    showMessage("Live session started")
  }

  fun openSummaryForActiveDate() {
    val state = uiState.value
    val targetDate = state.activeDate
    val targetDateIso = targetDate.toString()
    val display = state.activeDisplayDay
    val day = display?.dayWithExercises
    val log = state.selectedDateWorkoutLog
    val dayTitle = targetDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    val splitLabel = day?.day?.customLabel?.ifBlank { null }
      ?: log?.splitLabel?.ifBlank { null }
      ?: dayTitle
    val exercisesDone = day?.completedExercisesCount?.takeIf { it > 0 } ?: log?.exercisesCompleted ?: 0
    val totalEx = day?.exercises?.size?.takeIf { it > 0 } ?: exercisesDone
    val setsDone = day?.totalSetsCompleted?.takeIf { it > 0 } ?: log?.workingSetsCompleted ?: 0
    val totalVol = day?.totalVolumeKg?.takeIf { it > 0.0 } ?: log?.totalVolumeKg ?: 0.0
    val durationSec = log?.durationSeconds ?: 0
    val prs = sessionPrsByDate[targetDateIso].orEmpty()

    _completedSummary.value = CompletedSessionSummary(
      dateIso = targetDateIso,
      dayTitle = dayTitle,
      splitLabel = splitLabel,
      durationSeconds = durationSec,
      exercisesCompleted = exercisesDone,
      totalExercises = totalEx,
      workingSetsCompleted = setsDone,
      totalVolumeKg = totalVol,
      streakDays = state.currentStreakDays,
      prsHit = prs,
    )
  }

  fun togglePauseLiveSession() {
    workoutSessionController.togglePause()
  }

  fun finishLiveSession() {
    val state = uiState.value
    val finished = workoutSessionController.finish()
    skipRestTimer()

    val sessionDate = finished.dateIso
      .takeIf { it.isNotBlank() }
      ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
      ?: state.activeDate
    val sessionDateIso = sessionDate.toString()
    val dayTitle = sessionDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())

    viewModelScope.launch {
      // Resolve the exercises belonging to the date the session was STARTED on
      // (even if the user peeked at another day on the 7-day strip before tapping Finish).
      val resolvedDay = if (WeeklyCycleLogic.weekStartDate(sessionDate) == state.displayedWeekStart) {
        state.resolveDisplayDayForDate(sessionDate)?.dayWithExercises
      } else {
        dateSessionRepository.getSession(userId, sessionDateIso)
          ?.let { DateSessionCodec.toDayWithExercises(sessionDate, it) }
          ?: state.resolveDisplayDayForDate(sessionDate)?.dayWithExercises
      }
      val splitLabel = resolvedDay?.day?.customLabel?.ifBlank { finished.splitLabel }
        .orEmpty()
        .ifBlank { finished.splitLabel.ifBlank { "Workout" } }
      val exercisesDone = resolvedDay?.completedExercisesCount ?: 0
      val totalEx = resolvedDay?.exercises?.size ?: 0
      val setsDone = resolvedDay?.totalSetsCompleted ?: 0
      val totalVol = resolvedDay?.totalVolumeKg ?: 0.0

      if (setsDone > 0 || exercisesDone > 0 || finished.elapsedSeconds >= 30) {
        progressRepository.recordSessionCompletionMeta(
          userId = userId,
          date = sessionDate,
          splitLabel = splitLabel,
          exercisesCompleted = exercisesDone,
          workingSetsCompleted = setsDone,
          totalVolumeKg = totalVol,
          durationSeconds = finished.elapsedSeconds,
          prsCount = finished.sessionPrs.size,
        )
        scheduleCloudPush()
      }
      val updatedDates = if (setsDone > 0 || exercisesDone > 0 || finished.elapsedSeconds >= 30) {
        state.loggedDatesIso + sessionDateIso
      } else {
        state.loggedDatesIso
      }
      val streak = WorkoutLogic.computeCurrentStreakDays(updatedDates, state.todayDate)
      val mergedPrs = (sessionPrsByDate[sessionDateIso].orEmpty() + finished.sessionPrs)
        .distinctBy { "${it.exerciseName.lowercase()}:${it.kind}" }
      if (mergedPrs.isNotEmpty()) {
        sessionPrsByDate[sessionDateIso] = mergedPrs
      }
      _completedSummary.value = CompletedSessionSummary(
        dateIso = sessionDateIso,
        dayTitle = dayTitle,
        splitLabel = splitLabel,
        durationSeconds = finished.elapsedSeconds,
        exercisesCompleted = exercisesDone,
        totalExercises = totalEx,
        workingSetsCompleted = setsDone,
        totalVolumeKg = totalVol,
        streakDays = streak,
        prsHit = mergedPrs,
      )
      refreshWidget()
    }
  }

  fun dismissSessionSummary() {
    _completedSummary.value = null
  }

  fun toggleSetWarmup(setId: Long) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      if (setId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.toggleSetWarmup(userId, targetDate, setId, state.rollingSchedule)
        scheduleCloudPush()
        return@launch
      }
      val dayId = workoutRepository.getDayIdForSet(setId)
      workoutRepository.toggleSetWarmup(setId)
      if (dayId != null) {
        progressRepository.syncDaySessionLog(userId, dayId, targetDate)
        dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
      }
      scheduleCloudPush()
    }
  }

  fun addWarmupSet(exerciseId: Long) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.addWarmupSet(userId, targetDate, exerciseId, state.rollingSchedule)
        expandedExerciseIds.update { it + exerciseId }
        scheduleCloudPush()
        return@launch
      }
      workoutRepository.addWarmupSet(exerciseId)
      val dayId = workoutRepository.getDayIdForExercise(exerciseId)
      if (dayId != null) {
        dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
      }
      expandedExerciseIds.update { it + exerciseId }
      scheduleCloudPush()
    }
  }

  fun swapExerciseAlternative(exerciseId: Long) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        val swapped = dateSessionRepository.swapAlternative(userId, targetDate, exerciseId, state.rollingSchedule)
        if (swapped) {
          showMessage("Swapped to alternative movement")
          scheduleCloudPush()
        }
        return@launch
      }
      val swapped = workoutRepository.swapExerciseAlternative(exerciseId)
      if (swapped) {
        val dayId = workoutRepository.getDayIdForExercise(exerciseId)
        if (dayId != null) {
          progressRepository.syncDaySessionLog(userId, dayId, targetDate, preserveExistingIfEmpty = true)
          dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
        }
        showMessage("Swapped to alternative movement")
        scheduleCloudPush()
      }
    }
  }

  fun updateExerciseRir(exerciseId: Long, rir: Int) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.updateRir(userId, targetDate, exerciseId, rir, state.rollingSchedule)
        scheduleCloudPush()
        return@launch
      }
      workoutRepository.updateExerciseRir(exerciseId, rir)
      val dayId = workoutRepository.getDayIdForExercise(exerciseId)
      if (dayId != null) {
        dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
      }
      scheduleCloudPush()
    }
  }

  fun updateSetMetrics(setId: Long, weightKg: Double?, reps: Int?) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      if (setId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.updateSetMetrics(userId, targetDate, setId, weightKg, reps, state.rollingSchedule)
        scheduleCloudPush()
        return@launch
      }
      val dayId = workoutRepository.updateSetMetrics(setId, weightKg, reps)
      if (dayId != null) {
        val day = state.days.firstOrNull { it.day.id == dayId }
        if (day != null && state.isLiveSlotMatchingDate(targetDate, day)) {
          progressRepository.syncDaySessionLog(userId, dayId, targetDate, preserveExistingIfEmpty = true)
          dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
        }
      }
      scheduleCloudPush()
    }
  }

  fun addSet(exerciseId: Long) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.addSet(userId, targetDate, exerciseId, state.rollingSchedule)
        expandedExerciseIds.update { it + exerciseId }
        scheduleCloudPush()
        return@launch
      }
      workoutRepository.addSet(exerciseId)
      val dayId = workoutRepository.getDayIdForExercise(exerciseId)
      if (dayId != null) {
        dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
      }
      expandedExerciseIds.update { it + exerciseId }
      scheduleCloudPush()
    }
  }

  fun removeSet(exerciseId: Long, setId: Long) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      if (exerciseId < 0L || setId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.removeSet(userId, targetDate, exerciseId, setId, state.rollingSchedule)
        scheduleCloudPush()
        return@launch
      }
      val dayId = workoutRepository.getDayIdForExercise(exerciseId)
      workoutRepository.removeSet(exerciseId, setId)
      if (dayId != null) {
        progressRepository.syncDaySessionLog(userId, dayId, targetDate)
        dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
      }
      scheduleCloudPush()
    }
  }

  fun quickAddFromLibrary(dayId: Long, item: LibraryExercise) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      val entity = ExerciseEntity(
        id = 0L,
        dayId = dayId,
        name = item.name,
        muscleGroup = item.muscleGroup.label,
        targetSets = item.defaultSets,
        targetReps = item.repRangeMax,
        restSeconds = item.restSeconds,
        imagePath = item.imagePath,
        videoUrl = item.videoUrl,
        notes = item.notes,
        sortOrder = 0,
        isCompleted = false,
        repRangeMin = item.repRangeMin,
        repRangeMax = item.repRangeMax,
        altName = item.altName,
        altVideoUrl = item.altVideoUrl,
        targetRir = item.targetRir,
      )
      if (state.activeDatePlan.isSkippedRest) {
        val updatedSchedule = RollingScheduleResolver.makeRestDayWorkout(
          date = targetDate,
          restSlotIndices = state.baseRestSlotIndices,
          state = state.rollingSchedule,
        )
        sessionManager.setRollingSchedule(updatedSchedule)
      }
      val newId = if (dayId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.saveExercise(userId, targetDate, entity, null, state.rollingSchedule)
      } else {
        workoutRepository.saveExercise(entity, defaultWeightKg = null).also {
          dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
        }
      }
      expandedExerciseIds.update { it + newId }
      showMessage("Added ${item.name}")
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun updateExerciseImage(exerciseId: Long, uri: Uri) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      val path = imageStorageHelper.persistImage(uri)
      if (path != null) {
        if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
          dateSessionRepository.updateImage(userId, targetDate, exerciseId, path, state.rollingSchedule)
        } else {
          workoutRepository.updateExerciseImage(exerciseId, path)
          val dayId = workoutRepository.getDayIdForExercise(exerciseId)
          if (dayId != null) {
            dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
          }
        }
        showMessage("Exercise photo saved")
        scheduleCloudPush()
      }
    }
  }

  fun reorderExercises(dayId: Long, orderedIds: List<Long>) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      if (dayId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.reorderExercises(userId, targetDate, orderedIds, state.rollingSchedule)
        scheduleCloudPush()
        return@launch
      }
      workoutRepository.reorderExercises(dayId, orderedIds)
      dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
      scheduleCloudPush()
    }
  }

  fun deleteExercise(exerciseId: Long) {
    val state = uiState.value
    val targetDate = state.activeDate
    viewModelScope.launch {
      expandedExerciseIds.update { it - exerciseId }
      if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.deleteExercise(userId, targetDate, exerciseId, state.rollingSchedule)
      } else {
        val dayId = workoutRepository.getDayIdForExercise(exerciseId)
        workoutRepository.deleteExercise(exerciseId)
        if (dayId != null) {
          progressRepository.syncDaySessionLog(userId, dayId, targetDate)
          dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
        }
      }
      showMessage("Exercise deleted")
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun replaceExerciseFromLibrary(exerciseId: Long, item: LibraryExercise) {
    val state = uiState.value
    val targetDate = state.activeDate
    val existingItem = state.activeDisplayDay?.dayWithExercises?.exercises
      ?.firstOrNull { it.exercise.id == exerciseId }
      ?: return
    val old = existingItem.exercise

    viewModelScope.launch {
      val updated = old.copy(
        name = item.name,
        muscleGroup = item.muscleGroup.label,
        targetSets = item.defaultSets,
        targetReps = item.repRangeMax,
        restSeconds = item.restSeconds,
        imagePath = item.imagePath,
        videoUrl = item.videoUrl,
        notes = item.notes,
        repRangeMin = item.repRangeMin,
        repRangeMax = item.repRangeMax,
        altName = item.altName,
        altVideoUrl = item.altVideoUrl,
        targetRir = item.targetRir,
      )
      if (exerciseId < 0L || state.activeDisplayDay?.usesDateSession == true) {
        dateSessionRepository.saveExercise(userId, targetDate, updated, null, state.rollingSchedule)
      } else {
        workoutRepository.saveExercise(updated, defaultWeightKg = null)
        val dayId = workoutRepository.getDayIdForExercise(exerciseId) ?: old.dayId
        progressRepository.syncDaySessionLog(userId, dayId, targetDate, preserveExistingIfEmpty = true)
        dateSessionRepository.snapshotLiveDayForDate(userId, dayId, targetDate)
      }
      showMessage("Changed to ${item.name}")
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun updateDayMeta(dayId: Long, customLabel: String, isRestDay: Boolean, targetDate: LocalDate? = null) {
    val state = uiState.value
    val effectiveDate = targetDate ?: state.activeDate
    val display = state.resolveDisplayDayForDate(effectiveDate)
    viewModelScope.launch {
      if (dayId < 0L || display?.usesDateSession == true) {
        dateSessionRepository.updateDayMeta(userId, effectiveDate, customLabel, isRestDay, state.rollingSchedule)
      } else {
        workoutRepository.updateDayMeta(dayId, customLabel, isRestDay)
        dateSessionRepository.snapshotLiveDayForDate(userId, dayId, effectiveDate)
      }
      showMessage(if (isRestDay) "Marked as rest day" else "Day updated")
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun copyDayTo(sourceDayId: Long, targetDayId: Long, targetDayName: String) {
    viewModelScope.launch {
      if (sourceDayId < 0L) {
        showMessage("Open this week's live split to copy routines between weekdays")
        return@launch
      }
      workoutRepository.copyDayExercises(sourceDayId, targetDayId)
      showMessage("Copied routine to $targetDayName")
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun skipWorkoutDate(date: LocalDate) {
    viewModelScope.launch {
      val current = sessionManager.rollingSchedule.first()
      val updated = RollingScheduleResolver.skipWorkoutDate(date, current)
      sessionManager.setRollingSchedule(updated)
      val fmt = date.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
      showMessage("Skipped $fmt · Workouts shifted +1 day forward")
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun makeRestDayWorkout(date: LocalDate) {
    viewModelScope.launch {
      val current = sessionManager.rollingSchedule.first()
      val restSlots = uiState.value.baseRestSlotIndices
      val existingSnapshot = dateSessionRepository.getSession(userId, date.toString())
      if (existingSnapshot != null && existingSnapshot.isRestDay) {
        dateSessionRepository.updateDayMeta(userId, date, existingSnapshot.customLabel, isRestDay = false, rollingSchedule = current)
      }
      val updated = RollingScheduleResolver.makeRestDayWorkout(date, restSlots, current)
      sessionManager.setRollingSchedule(updated)
      val fmt = date.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
      showMessage("$fmt set as workout day · Schedule adjusted")
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun resetDayForNextWeek(dayId: Long, targetDate: LocalDate? = null) {
    val state = uiState.value
    val effectiveDate = targetDate ?: state.activeDate
    val display = state.resolveDisplayDayForDate(effectiveDate)
    viewModelScope.launch {
      if (dayId < 0L || display?.usesDateSession == true) {
        dateSessionRepository.resetDateSession(userId, effectiveDate, state.rollingSchedule)
        showMessage("Checkmarks cleared for ${effectiveDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))}")
        refreshWidget()
        scheduleCloudPush()
        return@launch
      }
      progressRepository.archiveDaySession(userId, dayId, effectiveDate)
      dateSessionRepository.snapshotLiveDayForDate(userId, dayId, effectiveDate)
      workoutRepository.resetDayForNextWeek(dayId)
      showMessage("Archived to history — checkmarks reset for next week")
      refreshWidget()
      scheduleCloudPush()
    }
  }

  fun loadSampleSplit() {
    applyBuiltInProgram("hypertrophy_6d_ppl", resetToDefaults = true)
  }

  fun saveCurrentSplitAsTemplate(name: String) {
    viewModelScope.launch {
      programRepository.saveCurrentSplitAsTemplate(userId, name).fold(
        onSuccess = {
          showMessage("Saved \"$name\" template")
          scheduleCloudPush()
        },
        onFailure = { showMessage("Could not save template") },
      )
    }
  }

  fun applyBuiltInProgram(programId: String, resetToDefaults: Boolean = false) {
    viewModelScope.launch {
      val ok = programRepository.applyBuiltInProgram(userId, programId, resetToDefaults = resetToDefaults)
      if (ok) {
        sessionManager.clearRollingSchedule()
        sessionManager.setActiveWeekStartIso(WeeklyCycleLogic.weekStartIso(LocalDate.now()))
        expandedExerciseIds.value = emptySet()
        showMessage(
          if (resetToDefaults) "Reset to default 6-Day Hypertrophy Split" else "Switched split — previous progress saved",
        )
        refreshWidget()
        scheduleCloudPush()
      }
    }
  }

  fun applyCustomTemplate(templateId: Long) {
    viewModelScope.launch {
      val ok = programRepository.applyCustomTemplate(userId, templateId)
      if (ok) {
        sessionManager.clearRollingSchedule()
        sessionManager.setActiveWeekStartIso(WeeklyCycleLogic.weekStartIso(LocalDate.now()))
        expandedExerciseIds.value = emptySet()
        showMessage("Loaded template — previous progress saved")
        refreshWidget()
        scheduleCloudPush()
      }
    }
  }

  fun deleteCustomTemplate(templateId: Long) {
    viewModelScope.launch {
      programRepository.deleteTemplate(userId, templateId)
      showMessage("Deleted template")
      scheduleCloudPush()
    }
  }

  suspend fun buildBackupJson(): String = backupManager.exportUserJson(userId)

  fun importBackupJson(rawJson: String) {
    viewModelScope.launch {
      val result = backupManager.importUserJson(userId, rawJson)
      result.fold(
        onSuccess = { count ->
          showMessage("Restored backup ($count exercises & history)")
          refreshWidget()
          scheduleCloudPush()
        },
        onFailure = { showMessage("Invalid backup file — could not import") },
      )
    }
  }

  fun syncCloudNow() {
    viewModelScope.launch {
      val result = cloudSyncManager.syncNow(userId)
      result.fold(
        onSuccess = { msg -> showMessage(msg) },
        onFailure = { err -> showMessage(err.message ?: "Saved offline — will auto-sync when online") },
      )
    }
  }

  fun setWeightUnit(unit: WeightUnit) {
    viewModelScope.launch { sessionManager.setWeightUnit(unit) }
  }

  fun setThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { sessionManager.setThemeMode(mode) }
  }

  fun setDeloadWeek(enabled: Boolean) {
    viewModelScope.launch {
      sessionManager.setDeloadWeek(enabled)
      showMessage(if (enabled) "Deload Week on: half working sets · −15% load" else "Deload Week off: full volume restored")
      refreshWidget()
    }
  }

  fun setRestChimeEnabled(enabled: Boolean) {
    viewModelScope.launch {
      sessionManager.setRestChimeEnabled(enabled)
    }
  }

  fun setWorkoutReminder(enabled: Boolean, hour: Int? = null) {
    viewModelScope.launch {
      val effectiveHour = hour ?: uiState.value.workoutReminderHour
      sessionManager.setWorkoutReminder(enabled, effectiveHour)
      ReminderScheduler.scheduleWorkoutReminder(appContext, enabled, effectiveHour)
      if (enabled) {
        showMessage("Workout reminder set for ${ReminderScheduler.formatHour(effectiveHour)}")
      }
    }
  }

  fun setFuelReminder(enabled: Boolean, hour: Int? = null) {
    viewModelScope.launch {
      val effectiveHour = hour ?: uiState.value.fuelReminderHour
      sessionManager.setFuelReminder(enabled, effectiveHour)
      ReminderScheduler.scheduleFuelReminder(appContext, enabled, effectiveHour)
      if (enabled) {
        showMessage("Evening fuel check-in set for ${ReminderScheduler.formatHour(effectiveHour)}")
      }
    }
  }

  fun signOut() {
    skipRestTimer()
    workoutSessionController.cancel()
    viewModelScope.launch {
      authRepository.signOut()
      refreshWidget()
    }
  }

  fun saveUserProfile(
    displayName: String,
    details: UserProfileDetails,
  ) {
    viewModelScope.launch {
      if (displayName.isNotBlank()) {
        authRepository.updateDisplayName(userId, displayName)
      }
      sessionManager.saveUserProfileDetails(details)
      val weightKg = details.weightKg
      if (weightKg != null && weightKg > 0.0) {
        progressRepository.updateBodyweight(userId, weightKg, LocalDate.now().toString())
        scheduleCloudPush()
      }
      showMessage("Profile saved")
    }
  }

  fun saveProfileAvatarUri(uri: Uri) {
    viewModelScope.launch {
      val savedPath = imageStorageHelper.persistImage(uri)
      if (savedPath != null) {
        val current = profileDetails.value
        sessionManager.saveUserProfileDetails(current.copy(avatarPath = savedPath))
        showMessage("Profile photo updated")
      } else {
        showMessage("Could not save profile photo")
      }
    }
  }

  fun notifyMessage(text: String) {
    showMessage(text)
  }

  fun clearMessage() {
    statusMessage.value = null
  }

  fun startRestTimer(exerciseName: String, seconds: Int) {
    restTimerController.start(exerciseName, seconds)
  }

  fun adjustRestTimer(deltaSeconds: Int) {
    restTimerController.adjust(deltaSeconds)
  }

  fun togglePauseRestTimer() {
    restTimerController.togglePause()
  }

  fun skipRestTimer() {
    restTimerController.skip()
  }

  private fun refreshWidget() {
    IronSetTodayWidgetProvider.requestUpdate(appContext)
  }

  private fun scheduleCloudPush() {
    cloudSyncManager.markDirtyAndSchedulePush(userId)
  }

  private fun formatSyncAge(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Up to date"
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1_000L).coerceAtLeast(0L)
    return when {
      diffSec < 60L -> "Just now"
      diffSec < 3_600L -> "${diffSec / 60L}m ago"
      diffSec < 86_400L -> "${diffSec / 3_600L}h ago"
      else -> "${diffSec / 86_400L}d ago"
    }
  }

  private fun showMessage(text: String) {
    statusMessage.value = text
  }

  class Factory(
    private val appContext: Context,
    private val userId: Long,
    private val authRepository: AuthRepository,
    private val workoutRepository: WorkoutRepository,
    private val progressRepository: ProgressRepository,
    private val dateSessionRepository: DateSessionRepository,
    private val programRepository: ProgramRepository,
    private val backupManager: BackupManager,
    private val cloudSyncManager: CloudSyncManager,
    private val sessionManager: SessionManager,
    private val imageStorageHelper: ImageStorageHelper,
    private val restTimerController: RestTimerController,
    private val workoutSessionController: WorkoutSessionController,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      WorkoutHomeViewModel(
        appContext = appContext,
        userId = userId,
        authRepository = authRepository,
        workoutRepository = workoutRepository,
        progressRepository = progressRepository,
        dateSessionRepository = dateSessionRepository,
        programRepository = programRepository,
        backupManager = backupManager,
        cloudSyncManager = cloudSyncManager,
        sessionManager = sessionManager,
        imageStorageHelper = imageStorageHelper,
        restTimerController = restTimerController,
        workoutSessionController = workoutSessionController,
      ) as T
  }
}
