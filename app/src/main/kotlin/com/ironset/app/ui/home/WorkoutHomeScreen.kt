package com.ironset.app.ui.home

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.ExerciseEntity
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ExerciseWithSets
import com.ironset.app.data.local.entity.UserEntity
import com.ironset.app.data.local.entity.WorkoutDayEntity
import com.ironset.app.data.repository.LibraryExercise
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.model.RestTimerState
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.CalendarDateScope
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.system.LiveWorkoutSessionState
import com.ironset.app.system.RestTimerNotificationHelper
import com.ironset.app.system.WorkoutSessionController
import com.ironset.app.ui.components.ExerciseCard
import com.ironset.app.ui.components.ExerciseLibrarySheet
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.RestTimerDock
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.spatialGlassCard
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.theme.IronMotion
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetTheme
import com.ironset.app.ui.theme.IronSetThemeTokens
import com.ironset.app.ui.theme.pressScale
import com.ironset.app.ui.theme.tick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.absoluteValue

@Composable
fun DayDeckScreen(
  viewModel: WorkoutHomeViewModel,
  onOpenDay: (dayIndex: Int) -> Unit,
  onOpenCalendarDate: (date: LocalDate) -> Unit,
  onOpenProgress: () -> Unit,
  onSyncCloudNow: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val completedSummary by viewModel.completedSessionSummary.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { /* handled gracefully regardless of grant */ }

  fun ensureNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !RestTimerNotificationHelper.hasNotificationPermission(context)
    ) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val exportBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        try {
          val json = viewModel.buildBackupJson()
          withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(json.toByteArray(Charsets.UTF_8))
            }
          }
          viewModel.notifyMessage("Backup exported to JSON")
        } catch (_: Exception) {
          viewModel.notifyMessage("Could not save backup file")
        }
      }
    }
  }

  val importBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        try {
          val raw = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
          }
          if (!raw.isNullOrBlank()) {
            viewModel.importBackupJson(raw)
          } else {
            viewModel.notifyMessage("Selected backup file is empty")
          }
        } catch (_: Exception) {
          viewModel.notifyMessage("Could not read backup file")
        }
      }
    }
  }

  LaunchedEffect(uiState.statusMessage) {
    val message = uiState.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(message)
    viewModel.clearMessage()
  }

  DayDeckContent(
    uiState = uiState,
    restTimerFlow = viewModel.restTimerState,
    snackbarHostState = snackbarHostState,
    onPageChanged = viewModel::selectDay,
    onOpenDay = onOpenDay,
    onOpenCalendarDate = onOpenCalendarDate,
    onPreviousWeek = { viewModel.goToPreviousWeek(landOnSunday = true) },
    onNextWeek = { viewModel.goToNextWeek(landOnMonday = true) },
    onCycleCalendarMode = viewModel::cycleCalendarMode,
    onSetCalendarMode = viewModel::setCalendarMode,
    onStepMonth = viewModel::stepDisplayedMonth,
    onStepYear = viewModel::stepDisplayedYear,
    onSelectMonthFromYear = viewModel::selectMonthAndOpen,
    onJumpToToday = viewModel::selectToday,
    onOpenProgress = onOpenProgress,
    onSyncCloudNow = onSyncCloudNow,
    onSaveDayMeta = { dayId, label, isRest, date -> viewModel.updateDayMeta(dayId, label, isRest, date) },
    onCopyDayTo = viewModel::copyDayTo,
    onSkipWorkoutDate = viewModel::skipWorkoutDate,
    onMakeRestDayWorkout = viewModel::makeRestDayWorkout,
    onResetDay = { dayId, date -> viewModel.resetDayForNextWeek(dayId, date) },
    onLoadSampleSplit = viewModel::loadSampleSplit,
    onSelectWeightUnit = viewModel::setWeightUnit,
    onSelectThemeMode = viewModel::setThemeMode,
    onToggleDeloadWeek = viewModel::setDeloadWeek,
    onToggleRestChime = viewModel::setRestChimeEnabled,
    onToggleWorkoutReminder = { enabled, hr ->
      if (enabled) ensureNotificationPermissionIfNeeded()
      viewModel.setWorkoutReminder(enabled, hr)
    },
    onToggleFuelReminder = { enabled, hr ->
      if (enabled) ensureNotificationPermissionIfNeeded()
      viewModel.setFuelReminder(enabled, hr)
    },
    onSaveCurrentSplit = viewModel::saveCurrentSplitAsTemplate,
    onSelectBuiltInProgram = viewModel::applyBuiltInProgram,
    onSelectCustomTemplate = viewModel::applyCustomTemplate,
    onDeleteCustomTemplate = viewModel::deleteCustomTemplate,
    onExportBackup = {
      val dateStamp = LocalDate.now().toString()
      exportBackupLauncher.launch("ironset-backup-$dateStamp.json")
    },
    onImportBackup = {
      importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    },
    onAdjustRestTimer = viewModel::adjustRestTimer,
    onTogglePauseRestTimer = viewModel::togglePauseRestTimer,
    onSkipRestTimer = viewModel::skipRestTimer,
    onSignOut = viewModel::signOut,
  )
}

@Composable
fun DayDeckContent(
  uiState: WorkoutHomeUiState,
  restTimerFlow: StateFlow<RestTimerState>,
  snackbarHostState: SnackbarHostState,
  onPageChanged: (Int) -> Unit,
  onOpenDay: (Int) -> Unit,
  onOpenCalendarDate: (LocalDate) -> Unit,
  onPreviousWeek: () -> Unit,
  onNextWeek: () -> Unit,
  onCycleCalendarMode: () -> Unit,
  onSetCalendarMode: (DeckCalendarMode) -> Unit,
  onStepMonth: (Long) -> Unit,
  onStepYear: (Long) -> Unit,
  onSelectMonthFromYear: (YearMonth) -> Unit,
  onJumpToToday: () -> Unit,
  onOpenProgress: () -> Unit,
  onSyncCloudNow: () -> Unit,
  onSaveDayMeta: (dayId: Long, label: String, isRest: Boolean, targetDate: LocalDate) -> Unit,
  onCopyDayTo: (sourceDayId: Long, targetDayId: Long, targetDayName: String) -> Unit,
  onSkipWorkoutDate: (LocalDate) -> Unit,
  onMakeRestDayWorkout: (LocalDate) -> Unit,
  onResetDay: (dayId: Long, targetDate: LocalDate) -> Unit,
  onLoadSampleSplit: () -> Unit,
  onSelectWeightUnit: (WeightUnit) -> Unit,
  onSelectThemeMode: (AppThemeMode) -> Unit,
  onToggleDeloadWeek: (Boolean) -> Unit,
  onToggleRestChime: (Boolean) -> Unit,
  onToggleWorkoutReminder: (Boolean, Int?) -> Unit,
  onToggleFuelReminder: (Boolean, Int?) -> Unit,
  onSaveCurrentSplit: (String) -> Unit,
  onSelectBuiltInProgram: (String) -> Unit,
  onSelectCustomTemplate: (Long) -> Unit,
  onDeleteCustomTemplate: (Long) -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  onAdjustRestTimer: (Int) -> Unit,
  onTogglePauseRestTimer: () -> Unit,
  onSkipRestTimer: () -> Unit,
  onSignOut: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current
  val todayChipInteractionSource = remember { MutableInteractionSource() }
  val programsInteractionSource = remember { MutableInteractionSource() }
  val progressInteractionSource = remember { MutableInteractionSource() }
  val profileInteractionSource = remember { MutableInteractionSource() }
  val sampleSplitInteractionSource = remember { MutableInteractionSource() }
  var optionsTarget by remember { mutableStateOf<Triple<LocalDate, DayWithExercises, Boolean>?>(null) }
  var optionsIsSkipped by remember { mutableStateOf(false) }
  var showProfileSheet by remember { mutableStateOf(false) }
  var showProgramsSheet by remember { mutableStateOf(false) }

  val deckWeekHeader = remember(uiState.todayDate, uiState.displayedWeekStart, uiState.isViewingCurrentWeek) {
    val weekNum = uiState.displayedWeekStart.get(WeekFields.ISO.weekOfWeekBasedYear())
    if (uiState.isViewingCurrentWeek) {
      val dateStr = uiState.todayDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
      "$dateStr · Week $weekNum"
    } else {
      val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
      val startStr = uiState.displayedWeekStart.format(fmt)
      val endStr = uiState.displayedWeekStart.plusDays(6).format(fmt)
      "$startStr – $endStr · Week $weekNum"
    }
  }

  val pageCount = uiState.days.size.coerceAtLeast(1)
  val pagerState = rememberPagerState(
    initialPage = uiState.selectedDayIndex.coerceIn(0, pageCount - 1),
    pageCount = { uiState.days.size },
  )

  // Keep ViewModel synced when user swipes between square day cards
  LaunchedEffect(pagerState, uiState.days.size) {
    if (uiState.days.isNotEmpty()) {
      snapshotFlow { pagerState.currentPage }.collect { page ->
        onPageChanged(page)
      }
    }
  }

  // Ensure initial auto-scroll to Today AND deterministic snap whenever week/month selection jumps
  var didInitialSync by remember { mutableStateOf(false) }
  LaunchedEffect(uiState.days.size, uiState.pagerSyncToken) {
    if (uiState.days.isNotEmpty()) {
      didInitialSync = true
      val target = uiState.selectedDayIndex.coerceIn(0, uiState.days.lastIndex)
      if (pagerState.currentPage != target) {
        pagerState.scrollToPage(target)
      }
    }
  }

  // System back button gracefully zooms back in: YEAR -> MONTH -> DAY
  BackHandler(enabled = uiState.calendarMode != DeckCalendarMode.DAY) {
    when (uiState.calendarMode) {
      DeckCalendarMode.YEAR -> onSetCalendarMode(DeckCalendarMode.MONTH)
      DeckCalendarMode.MONTH -> onSetCalendarMode(DeckCalendarMode.DAY)
      DeckCalendarMode.DAY -> Unit
    }
  }

  val headerSubtitle = remember(uiState.calendarMode, uiState.displayedYearMonth, deckWeekHeader) {
    when (uiState.calendarMode) {
      DeckCalendarMode.DAY -> deckWeekHeader
      DeckCalendarMode.MONTH -> {
        val m = uiState.displayedYearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        "$m ${uiState.displayedYearMonth.year} · Calendar"
      }
      DeckCalendarMode.YEAR -> "${uiState.displayedYearMonth.year} · Year overview"
    }
  }

  val showTodayChip = uiState.calendarMode != DeckCalendarMode.DAY ||
    !uiState.isViewingCurrentWeek ||
    (uiState.days.isNotEmpty() && pagerState.currentPage != uiState.todayDayIndex)

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState, modifier = Modifier.navigationBarsPadding()) },
  ) { _ ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize()) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
      ) {
        // Clean Top Header: IronSet + Date on left; Programs, Progress & Profile M buttons neatly grouped on right
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "IronSet",
                style = MaterialTheme.typography.headlineMedium.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 22.sp,
                  letterSpacing = (-0.5).sp,
                ),
                color = colors.inkPrimary,
              )
              if (uiState.isDeloadWeek) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.successSoft)
                    .border(1.dp, colors.success.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                  Text(
                    text = "Deload",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.success,
                  )
                }
              }
            }
            Text(
              text = headerSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = colors.inkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AnimatedVisibility(
              visible = showTodayChip,
              enter = fadeIn(IronMotion.standardTween()) + scaleIn(initialScale = 0.9f),
              exit = fadeOut(IronMotion.fastTween()) + scaleOut(targetScale = 0.9f),
            ) {
              Row(
                modifier = Modifier
                  .height(40.dp)
                  .pressScale(todayChipInteractionSource, pressedScale = 0.94f)
                  .spatialGlassPill(shape = CircleShape)
                  .clickable(interactionSource = todayChipInteractionSource, indication = null) {
                    haptic.tick()
                    onJumpToToday()
                    scope.launch {
                      if (uiState.days.isNotEmpty()) {
                        pagerState.animateScrollToPage(uiState.todayDayIndex.coerceIn(0, uiState.days.lastIndex))
                      }
                    }
                  }
                  .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(colors.success),
                )
                Text(
                  text = "Today",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = colors.inkPrimary,
                )
              }
            }

            // Programs button beside Profile
            Box(
              modifier = Modifier
                .size(40.dp)
                .pressScale(programsInteractionSource, pressedScale = 0.9f)
                .spatialGlassPill(shape = CircleShape)
                .clickable(interactionSource = programsInteractionSource, indication = null) {
                  showProgramsSheet = true
                },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = IronIcons.Layers,
                contentDescription = "Programs & splits",
                tint = colors.inkSecondary,
                modifier = Modifier.size(17.dp),
              )
            }

            // Progress button beside Profile (with tiny Nothing Red streak dot when active)
            Box(modifier = Modifier.size(40.dp)) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .pressScale(progressInteractionSource, pressedScale = 0.9f)
                  .spatialGlassPill(shape = CircleShape)
                  .clickable(interactionSource = progressInteractionSource, indication = null) {
                    onOpenProgress()
                  },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = IronIcons.Chart,
                  contentDescription = "Progress & habits",
                  tint = colors.inkSecondary,
                  modifier = Modifier.size(17.dp),
                )
              }
              if (uiState.currentStreakDays > 0) {
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.canvas)
                    .padding(1.dp)
                    .clip(CircleShape)
                    .background(colors.success),
                )
              }
            }

            // Profile Avatar with signature Nothing Red sync dot
            Box(modifier = Modifier.size(40.dp)) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .pressScale(profileInteractionSource, pressedScale = 0.9f)
                  .spatialGlassPill(shape = CircleShape)
                  .clickable(interactionSource = profileInteractionSource, indication = null) {
                    showProfileSheet = true
                  },
                contentAlignment = Alignment.Center,
              ) {
                val initial = (uiState.user?.displayName?.firstOrNull() ?: uiState.user?.email?.firstOrNull() ?: 'M').uppercaseChar()
                Text(
                  text = initial.toString(),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = colors.inkPrimary,
                )
              }
              if (uiState.isCloudSynced) {
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.canvas)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(colors.success),
                )
              }
            }
          }
        }

        // Single Clean Calendar Tab (Day | Month | Year) directly above the Day Card
        CalendarModeTabBar(
          calendarMode = uiState.calendarMode,
          onSelectCalendarMode = onSetCalendarMode,
          modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
        )

        // Center Hero: Layered 3D Spatial Frosted Glass Cards (Day Carousel <-> Month <-> Year)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentAlignment = Alignment.Center,
        ) {
          AnimatedContent(
            targetState = uiState.calendarMode,
            transitionSpec = {
              val zoomingOut = targetState.ordinal > initialState.ordinal
              if (zoomingOut) {
                (fadeIn(IronMotion.standardTween()) + scaleIn(
                  initialScale = 1.09f,
                  animationSpec = spring(stiffness = 380f, dampingRatio = 0.86f),
                )) togetherWith (fadeOut(IronMotion.fastTween()) + scaleOut(
                  targetScale = 0.87f,
                  animationSpec = IronMotion.standardTween(),
                ))
              } else {
                (fadeIn(IronMotion.standardTween()) + scaleIn(
                  initialScale = 0.88f,
                  animationSpec = spring(stiffness = 380f, dampingRatio = 0.86f),
                )) togetherWith (fadeOut(IronMotion.fastTween()) + scaleOut(
                  targetScale = 1.08f,
                  animationSpec = IronMotion.standardTween(),
                ))
              }
            },
            modifier = Modifier.fillMaxSize(),
            label = "calendarZoomStage",
          ) { mode ->
            Box(
              modifier = Modifier.fillMaxSize(),
              contentAlignment = Alignment.Center,
            ) {
              when (mode) {
                DeckCalendarMode.DAY -> {
                  if (uiState.days.isNotEmpty()) {
                    HorizontalPager(
                      state = pagerState,
                      contentPadding = PaddingValues(horizontal = 28.dp),
                      pageSpacing = 10.dp,
                      beyondViewportPageCount = 1,
                      modifier = Modifier.fillMaxSize(),
                    ) { page ->
                      val cardDate = uiState.displayedWeekDates.getOrElse(page) { uiState.todayDate }
                      val displayDay = uiState.resolveDisplayDayForDate(cardDate)
                      val datePlan = displayDay?.plan ?: uiState.resolveDate(cardDate)
                      val resolvedDay = displayDay?.dayWithExercises ?: uiState.days[page]
                      val cardTitle = cardDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                      val cardCompleted = displayDay?.let { uiState.isDateCompletedForDisplay(it) } ?: false

                      Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                      ) {
                        DaySquareCard(
                          displayDayName = cardTitle,
                          cardDate = cardDate,
                          dayWithExercises = resolvedDay,
                          isToday = cardDate == uiState.todayDate,
                          isEffectiveRest = datePlan.isEffectiveRest,
                          isSkippedRest = datePlan.isSkippedRest,
                          isDateCompletedOverride = cardCompleted,
                          onOpen = {
                            onPageChanged(page)
                            onOpenDay(page)
                          },
                          onOpenOptions = {
                            optionsTarget = Triple(cardDate, resolvedDay, datePlan.isEffectiveRest)
                            optionsIsSkipped = datePlan.isSkippedRest
                          },
                          modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.97f)
                            .graphicsLayer {
                              val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                .absoluteValue
                                .coerceIn(0f, 1f)
                              val cardScale = 1f - (0.06f * pageOffset)
                              scaleX = cardScale
                              scaleY = cardScale
                              alpha = 1f - (0.44f * pageOffset)
                            },
                        )
                      }
                    }
                  }
                }

                DeckCalendarMode.MONTH -> {
                  MonthCalendarCard(
                    yearMonth = uiState.displayedYearMonth,
                    days = uiState.days,
                    today = uiState.todayDate,
                    rollingSchedule = uiState.rollingSchedule,
                    loggedDatesIso = uiState.loggedDatesIso,
                    onPreviousMonth = { onStepMonth(-1L) },
                    onNextMonth = { onStepMonth(1L) },
                    onOpenYearView = { onSetCalendarMode(DeckCalendarMode.YEAR) },
                    onSelectDate = onOpenCalendarDate,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 24.dp)
                      .fillMaxHeight(0.97f),
                  )
                }

                DeckCalendarMode.YEAR -> {
                  YearCalendarCard(
                    year = uiState.displayedYearMonth.year,
                    loggedDatesIso = uiState.loggedDatesIso,
                    today = uiState.todayDate,
                    onPreviousYear = { onStepYear(-1L) },
                    onNextYear = { onStepYear(1L) },
                    onSelectMonth = onSelectMonthFromYear,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 24.dp)
                      .fillMaxHeight(0.97f),
                  )
                }
              }
            }
          }
        }

        // Bottom Spatial Floating 7-Day Week Capsule Dock (M T W T F S S) + Prev/Next Week Pills on Mon/Sun
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!uiState.hasAnyExercisesInWeek && uiState.days.isNotEmpty() && uiState.calendarMode == DeckCalendarMode.DAY) {
            // Empty program: one obvious primary action instead of a quiet pill
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(54.dp)
                  .pressScale(sampleSplitInteractionSource, pressedScale = 0.98f)
                  .clip(CircleShape)
                  .background(colors.success)
                  .clickable(interactionSource = sampleSplitInteractionSource, indication = null) {
                    onLoadSampleSplit()
                  },
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Load sample Push / Pull / Legs split",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = colors.onSuccess,
                )
              }
              Text(
                text = "No program loaded yet — start from a proven split, then make it yours",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
              )
            }
          }

          val isOnMonday = uiState.calendarMode == DeckCalendarMode.DAY && uiState.days.isNotEmpty() && pagerState.currentPage == 0
          val isOnSunday = uiState.calendarMode == DeckCalendarMode.DAY && uiState.days.isNotEmpty() && pagerState.currentPage == 6

          AnimatedVisibility(
            visible = isOnMonday || isOnSunday,
            enter = fadeIn(IronMotion.standardTween()) + expandVertically(),
            exit = fadeOut(IronMotion.fastTween()) + shrinkVertically(),
          ) {
            val fmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = if (isOnMonday) Arrangement.Start else Arrangement.End,
            ) {
              if (isOnMonday) {
                val prevStart = uiState.displayedWeekStart.minusWeeks(1)
                val rangeLabel = "${prevStart.format(fmt)} – ${prevStart.plusDays(6).format(fmt)}"
                Row(
                  modifier = Modifier
                    .spatialGlassPill(shape = CircleShape)
                    .clickable { onPreviousWeek() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = IronIcons.ChevronLeft,
                    contentDescription = "Previous week",
                    tint = colors.success,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = "Prev week · $rangeLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary,
                  )
                }
              } else if (isOnSunday) {
                val nextStart = uiState.displayedWeekStart.plusWeeks(1)
                val rangeLabel = "${nextStart.format(fmt)} – ${nextStart.plusDays(6).format(fmt)}"
                Row(
                  modifier = Modifier
                    .spatialGlassPill(shape = CircleShape)
                    .clickable { onNextWeek() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = "Next week · $rangeLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary,
                  )
                  Icon(
                    imageVector = IronIcons.ChevronRight,
                    contentDescription = "Next week",
                    tint = colors.success,
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            }
          }

          AnimatedVisibility(
            visible = uiState.calendarMode == DeckCalendarMode.DAY && uiState.days.isNotEmpty(),
            enter = fadeIn(IronMotion.standardTween()) + expandVertically(),
            exit = fadeOut(IronMotion.fastTween()) + shrinkVertically(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .spatialGlassPill(shape = CircleShape)
                .padding(horizontal = 8.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              uiState.days.forEachIndexed { idx, dayItem ->
                val isSelected = idx == pagerState.currentPage
                val stripDate = uiState.displayedWeekDates.getOrElse(idx) { uiState.todayDate }
                val stripDisplay = uiState.resolveDisplayDayForDate(stripDate)
                val isDone = stripDisplay?.let { uiState.isDateCompletedForDisplay(it) } ?: false
                val hasWorkouts = stripDisplay != null && !stripDisplay.plan.isEffectiveRest && stripDisplay.dayWithExercises.exercises.isNotEmpty()
                val letter = dayItem.day.shortName.first().toString()
                val isTodayCell = stripDate == uiState.todayDate

                val letterColor by animateColorAsState(
                  targetValue = when {
                    isSelected -> colors.success
                    isTodayCell -> colors.inkPrimary
                    isDone -> colors.inkPrimary
                    else -> colors.inkMuted
                  },
                  animationSpec = IronMotion.standardTween(),
                  label = "stripLetterColor",
                )
                val dateColor by animateColorAsState(
                  targetValue = when {
                    isSelected -> colors.inkPrimary
                    isTodayCell -> colors.success
                    else -> colors.inkSecondary
                  },
                  animationSpec = IronMotion.standardTween(),
                  label = "stripDateColor",
                )
                val haloColor by animateColorAsState(
                  targetValue = if (isSelected) colors.successSoft else Color.Transparent,
                  animationSpec = IronMotion.standardTween(),
                  label = "stripHaloColor",
                )
                val dotScaleState = animateFloatAsState(
                  targetValue = if (isSelected) 1.3f else 1f,
                  animationSpec = IronMotion.snappySpring(),
                  label = "stripDotScale",
                )

                Column(
                  modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .clickable {
                      if (!isSelected) haptic.tick()
                      scope.launch { pagerState.animateScrollToPage(idx) }
                    }
                    .padding(vertical = 6.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = letter,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 11.sp,
                      fontWeight = if (isSelected || isTodayCell) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = letterColor,
                  )
                  Text(
                    text = stripDate.dayOfMonth.toString(),
                    style = IronSetTextStyles.TabularSmall.copy(
                      fontSize = 13.sp,
                      fontWeight = if (isSelected || isTodayCell) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = dateColor,
                  )
                  // Signature Nothing OS dot-matrix week indicator: White/Black for done, Red halo dot ONLY for active day
                  Box(
                    modifier = Modifier
                      .size(14.dp)
                      .clip(CircleShape)
                      .background(haloColor),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer {
                          scaleX = dotScaleState.value
                          scaleY = dotScaleState.value
                        }
                        .clip(CircleShape)
                        .then(
                          when {
                            isSelected -> Modifier.background(colors.success)
                            isDone -> Modifier.background(colors.inkPrimary)
                            hasWorkouts -> Modifier.border(1.dp, colors.borderStrong, CircleShape)
                            else -> Modifier.border(1.dp, colors.borderSubtle, CircleShape)
                          },
                        ),
                    )
                  }
                }
              }
            }
          }
        }
      }

      RestTimerOverlay(
        restTimerFlow = restTimerFlow,
        onAdjustSeconds = onAdjustRestTimer,
        onTogglePause = onTogglePauseRestTimer,
        onSkip = onSkipRestTimer,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = 66.dp),
      )
    }
  }

  optionsTarget?.let { (targetDate, targetDay, effectiveRest) ->
    DayOptionsSheet(
      targetDate = targetDate,
      selectedDay = targetDay,
      isEffectiveRest = effectiveRest,
      isSkippedRest = optionsIsSkipped,
      allDays = uiState.days,
      onDismiss = { optionsTarget = null },
      onSaveDayMeta = { label, isRest -> onSaveDayMeta(targetDay.day.id, label, isRest, targetDate) },
      onCopyToDay = { targetId, targetName -> onCopyDayTo(targetDay.day.id, targetId, targetName) },
      onSkipWorkoutDate = { onSkipWorkoutDate(targetDate) },
      onMakeRestDayWorkout = { onMakeRestDayWorkout(targetDate) },
      onResetDay = { onResetDay(targetDay.day.id, targetDate) },
    )
  }

  if (showProfileSheet) {
    ProfileSheet(
      user = uiState.user,
      weightUnit = uiState.weightUnit,
      themeMode = uiState.themeMode,
      isDeloadWeek = uiState.isDeloadWeek,
      restChimeEnabled = uiState.restChimeEnabled,
      workoutReminderEnabled = uiState.workoutReminderEnabled,
      workoutReminderHour = uiState.workoutReminderHour,
      fuelReminderEnabled = uiState.fuelReminderEnabled,
      fuelReminderHour = uiState.fuelReminderHour,
      activeProgramName = uiState.activeProgramName,
      isCloudConfigured = uiState.isCloudConfigured,
      isCloudSynced = uiState.isCloudSynced,
      isCloudSyncing = uiState.isCloudSyncing,
      cloudSyncSummary = uiState.cloudSyncSummary,
      completedDaysCount = uiState.completedDaysCount,
      activeDaysCount = uiState.activeTrainingDaysCount,
      onSelectWeightUnit = onSelectWeightUnit,
      onSelectThemeMode = onSelectThemeMode,
      onToggleDeloadWeek = onToggleDeloadWeek,
      onToggleRestChime = onToggleRestChime,
      onToggleWorkoutReminder = onToggleWorkoutReminder,
      onToggleFuelReminder = onToggleFuelReminder,
      onOpenPrograms = { showProgramsSheet = true },
      onSyncCloudNow = onSyncCloudNow,
      onExportBackup = onExportBackup,
      onImportBackup = onImportBackup,
      onLoadSampleSplit = onLoadSampleSplit,
      onSignOut = onSignOut,
      onDismiss = { showProfileSheet = false },
    )
  }

  if (showProgramsSheet) {
    ProgramsSheet(
      activeProgramName = uiState.activeProgramName,
      savedTemplates = uiState.savedTemplates,
      onSaveCurrentSplit = onSaveCurrentSplit,
      onSelectBuiltInProgram = onSelectBuiltInProgram,
      onSelectCustomTemplate = onSelectCustomTemplate,
      onDeleteCustomTemplate = onDeleteCustomTemplate,
      onDismiss = { showProgramsSheet = false },
    )
  }
}

@Composable
private fun DaySquareCard(
  displayDayName: String,
  cardDate: LocalDate,
  dayWithExercises: DayWithExercises,
  isToday: Boolean,
  isEffectiveRest: Boolean,
  isSkippedRest: Boolean,
  isDateCompletedOverride: Boolean = !isEffectiveRest && dayWithExercises.day.isCompleted,
  onOpen: () -> Unit,
  onOpenOptions: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val day = dayWithExercises.day
  val total = if (isEffectiveRest) 0 else dayWithExercises.exercises.size
  val isDayDone = !isEffectiveRest && isDateCompletedOverride
  val done = if (isEffectiveRest) 0 else dayWithExercises.completedExercisesCount
  val formattedDate = remember(cardDate) {
    cardDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())).uppercase(Locale.getDefault())
  }
  val progress by animateFloatAsState(
    targetValue = if (total > 0) done.toFloat() / total.toFloat() else 0f,
    animationSpec = IronMotion.smoothSpring(),
    label = "sqProg",
  )
  val cardInteractionSource = remember { MutableInteractionSource() }
  val optionsInteractionSource = remember { MutableInteractionSource() }

  Column(
    modifier = modifier
      .pressScale(cardInteractionSource, pressedScale = 0.98f)
      .spatialGlassCard(shape = RoundedCornerShape(32.dp))
      .clickable(interactionSource = cardInteractionSource, indication = null) { onOpen() }
      .padding(horizontal = 24.dp, vertical = 24.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    // Card Top Row: Nothing-Red Glowing "Today" Frosted Pill + Status + Frosted Options Button
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (isToday) {
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .background(colors.glassLiftDoneBg)
              .border(1.dp, colors.borderSubtle, CircleShape)
              .padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(colors.success),
            )
            Text(
              text = "Today",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = colors.inkPrimary,
            )
          }
        }
        if (isDayDone) {
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .background(colors.successSoft)
              .border(1.dp, colors.success.copy(alpha = 0.45f), CircleShape)
              .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(IronIcons.Check, contentDescription = null, tint = colors.success, modifier = Modifier.size(11.dp))
            Text("Completed", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.success)
          }
        } else if (isEffectiveRest) {
          Row(
            modifier = Modifier
              .spatialGlassPill(shape = CircleShape)
              .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(IronIcons.MoonRest, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(11.dp))
            Text(
              text = if (isSkippedRest) "Rest · Skipped" else "Rest day",
              style = MaterialTheme.typography.labelSmall,
              color = colors.inkSecondary,
            )
          }
        }
      }

      Box(
        modifier = Modifier
          .size(40.dp)
          .pressScale(optionsInteractionSource, pressedScale = 0.9f)
          .spatialGlassPill(shape = CircleShape)
          .clickable(interactionSource = optionsInteractionSource, indication = null) { onOpenOptions() },
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = IronIcons.MoreVert,
          contentDescription = "Configure $displayDayName",
          tint = colors.inkSecondary,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    // Date + Day Title (crisp tabular date paired with bold Day Name, faithful to Nothing OS restraint)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = formattedDate,
        style = IronSetTextStyles.TabularSmall.copy(
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 1.4.sp,
        ),
        color = if (isToday) colors.success else colors.inkSecondary,
        maxLines = 1,
      )
      Text(
        text = displayDayName,
        style = IronSetTextStyles.DayCardTitle.copy(
          fontSize = 44.sp,
          lineHeight = 46.sp,
          letterSpacing = (-1.6).sp,
        ),
        // Rest days recede; training days carry full ink so the week reads at a glance
        color = if (isEffectiveRest && !isToday) colors.inkSecondary else colors.inkPrimary,
        maxLines = 1,
      )
      Text(
        text = when {
          isSkippedRest -> "Workout shifted +1 day · Tap to train instead"
          isEffectiveRest -> day.customLabel.ifBlank { "Recovery & mobility" }
          day.customLabel.isNotBlank() -> day.customLabel
          total > 0 -> "$total exercises scheduled"
          else -> "Tap to add workouts"
        },
        style = MaterialTheme.typography.bodyLarge,
        color = colors.inkSecondary,
        maxLines = 2,
      )
    }

    // Spatial Frosted Glass Individual Lift Preview Pills
    if (!isEffectiveRest && total > 0) {
      val previewItems = remember(dayWithExercises.exercises) {
        dayWithExercises.sortedExercises.take(3)
      }
      val firstPendingId = remember(previewItems) {
        previewItems.firstOrNull { !it.exercise.isCompleted }?.exercise?.id
      }
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        previewItems.forEach { item ->
          val exDone = item.exercise.isCompleted
          val isNextActive = item.exercise.id == firstPendingId
          val pillShape = RoundedCornerShape(16.dp)

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(pillShape)
              .background(if (isNextActive) colors.glassLiftActiveBg else colors.glassLiftDoneBg)
              .border(
                width = 1.dp,
                color = if (isNextActive) colors.borderStrong else colors.borderSubtle,
                shape = pillShape,
              )
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (exDone) {
              Box(
                modifier = Modifier
                  .size(22.dp)
                  .clip(CircleShape)
                  .background(colors.successSoft)
                  .border(1.dp, colors.success.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = IronIcons.Check,
                  contentDescription = null,
                  tint = colors.success,
                  modifier = Modifier.size(12.dp),
                )
              }
            } else {
              Box(
                modifier = Modifier
                  .size(22.dp)
                  .border(
                    width = 1.4.dp,
                    color = if (colors.isDark) Color(0x75FFFFFF) else colors.borderStrong,
                    shape = CircleShape,
                  ),
              )
            }

            Text(
              text = item.exercise.name,
              style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isNextActive) FontWeight.SemiBold else FontWeight.Normal,
                textDecoration = if (exDone) TextDecoration.LineThrough else TextDecoration.None,
              ),
              color = if (exDone) colors.inkSecondary else colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )

            Text(
              text = "${item.workingSets.size.coerceAtLeast(item.exercise.targetSets)}×",
              style = IronSetTextStyles.TabularSmall.copy(
                fontSize = 13.sp,
                fontWeight = if (exDone || isNextActive) FontWeight.SemiBold else FontWeight.Medium,
              ),
              color = if (exDone) colors.success else colors.inkPrimary,
            )
          }
        }
        if (total > 3) {
          val remaining = total - 3
          Text(
            text = if (remaining == 1) "+1 more exercise" else "+$remaining more exercises",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary,
            modifier = Modifier.padding(start = 4.dp),
          )
        }
      }
    } else if (isEffectiveRest) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .spatialGlassPill(shape = RoundedCornerShape(16.dp))
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(IronIcons.MoonRest, contentDescription = null, tint = colors.success, modifier = Modifier.size(17.dp))
        Text(
          text = "Sleep · Protein · 10k steps",
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
          color = colors.inkPrimary,
        )
      }
    }

    // Card Footer: Hairline Glass Divider + Progress % + Luminous Nothing-Red Bar + High-Contrast "Open ->" Pill
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(1.dp)
          .background(colors.divider.copy(alpha = 0.75f)),
      )

      if (!isEffectiveRest && total > 0) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Bottom,
        ) {
          Text(
            text = if (isDayDone) "All $total exercises done" else "$done of $total exercises done",
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary,
            modifier = Modifier.padding(bottom = 3.dp),
          )
          Text(
            text = "${(progress * 100).toInt()}%",
            style = IronSetTextStyles.TabularTimer.copy(
              fontSize = 22.sp,
              fontWeight = FontWeight.Bold,
            ),
            color = colors.success,
          )
        }

        // 12-segment Nothing OS progress matrix: filled segments = White/Black, leading tip = Nothing Red
        val segmentCount = 12
        val filledSegments = (progress * segmentCount).toInt().coerceIn(0, segmentCount)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          for (seg in 0 until segmentCount) {
            val isLeadRed = filledSegments > 0 && seg == filledSegments - 1
            val isFilled = seg < filledSegments
            Box(
              modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(
                  when {
                    isLeadRed -> colors.success
                    isFilled -> colors.inkPrimary
                    else -> colors.borderSubtle
                  },
                ),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = when {
            isSkippedRest -> "Skipped rest day"
            isEffectiveRest -> "Rest day · Swipe to switch"
            total == 0 -> "No workouts yet"
            else -> "Swipe to switch day"
          },
          style = MaterialTheme.typography.labelSmall,
          color = colors.inkMuted,
        )

        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(colors.primary)
            .padding(horizontal = 20.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = if (!isEffectiveRest && total == 0) "Add exercises" else "Open",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.onPrimary,
          )
          Icon(
            imageVector = IronIcons.ChevronRight,
            contentDescription = null,
            tint = colors.onPrimary,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }
  }
}

@Composable
fun DayExercisesScreen(
  viewModel: WorkoutHomeViewModel,
  onNavigateBack: () -> Unit,
  onAddExercise: (dayId: Long, dayLabel: String, dateIso: String) -> Unit,
  onEditExercise: (dayId: Long, dayLabel: String, exerciseId: Long, dateIso: String) -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val completedSummary by viewModel.completedSessionSummary.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  var pendingPhotoExerciseId by remember { mutableStateOf<Long?>(null) }
  var askedNotifThisSession by remember { mutableStateOf(false) }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { /* handled gracefully */ }

  fun requestRestNotifOnceIfNeeded() {
    if (!askedNotifThisSession &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !RestTimerNotificationHelper.hasNotificationPermission(context)
    ) {
      askedNotifThisSession = true
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    val exId = pendingPhotoExerciseId
    pendingPhotoExerciseId = null
    if (uri != null && exId != null) {
      viewModel.updateExerciseImage(exId, uri)
    }
  }

  LaunchedEffect(uiState.statusMessage) {
    val message = uiState.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(message)
    viewModel.clearMessage()
  }

  DayExercisesContent(
    uiState = uiState,
    restTimerFlow = viewModel.restTimerState,
    liveSessionFlow = viewModel.liveSessionState,
    snackbarHostState = snackbarHostState,
    onNavigateBack = onNavigateBack,
    onStartLiveSession = viewModel::startLiveSession,
    onTogglePauseLiveSession = viewModel::togglePauseLiveSession,
    onFinishLiveSession = viewModel::finishLiveSession,
    onAddExercise = onAddExercise,
    onQuickAddFromLibrary = viewModel::quickAddFromLibrary,
    onEditExercise = onEditExercise,
    onToggleExpand = viewModel::toggleExerciseExpanded,
    onToggleExerciseComplete = { exerciseId, done ->
      if (done) requestRestNotifOnceIfNeeded()
      viewModel.toggleExerciseCompleted(exerciseId, done)
    },
    onToggleSetComplete = { name, restSec, set, done ->
      if (done && !set.isWarmup) requestRestNotifOnceIfNeeded()
      viewModel.toggleSetCompleted(name, restSec, set, done)
    },
    onToggleSetWarmup = viewModel::toggleSetWarmup,
    onAddWarmupSet = viewModel::addWarmupSet,
    onSwapAlternative = viewModel::swapExerciseAlternative,
    onUpdateRir = viewModel::updateExerciseRir,
    onCycleSupersetGroup = viewModel::cycleExerciseSupersetGroup,
    onUpdateSetMetrics = viewModel::updateSetMetrics,
    onAddSet = viewModel::addSet,
    onRemoveSet = viewModel::removeSet,
    onPickExerciseImage = { exerciseId ->
      pendingPhotoExerciseId = exerciseId
      photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    },
    onReorderExercises = viewModel::reorderExercises,
    onStartRestTimer = { name, sec ->
      requestRestNotifOnceIfNeeded()
      viewModel.startRestTimer(name, sec)
    },
    onAdjustRestTimer = viewModel::adjustRestTimer,
    onTogglePauseRestTimer = viewModel::togglePauseRestTimer,
    onSkipRestTimer = viewModel::skipRestTimer,
    onSaveDayMeta = { dayId, label, isRest -> viewModel.updateDayMeta(dayId, label, isRest) },
    onCopyDayTo = viewModel::copyDayTo,
    onSkipWorkoutDate = viewModel::skipWorkoutDate,
    onMakeRestDayWorkout = viewModel::makeRestDayWorkout,
    onResetDay = { dayId -> viewModel.resetDayForNextWeek(dayId) },
    onOpenVideoUrl = { url -> openTutorialUrl(context, url) },
  )

  completedSummary?.let { summary ->
    SessionSummarySheet(
      summary = summary,
      weightUnit = uiState.weightUnit,
      onDismiss = viewModel::dismissSessionSummary,
    )
  }
}

@Composable
fun DayExercisesContent(
  uiState: WorkoutHomeUiState,
  restTimerFlow: StateFlow<RestTimerState>,
  liveSessionFlow: StateFlow<LiveWorkoutSessionState> = remember { MutableStateFlow(LiveWorkoutSessionState()) },
  snackbarHostState: SnackbarHostState,
  onNavigateBack: () -> Unit,
  onStartLiveSession: () -> Unit = {},
  onTogglePauseLiveSession: () -> Unit = {},
  onFinishLiveSession: () -> Unit = {},
  onAddExercise: (dayId: Long, dayLabel: String, dateIso: String) -> Unit,
  onQuickAddFromLibrary: (dayId: Long, item: LibraryExercise) -> Unit,
  onEditExercise: (dayId: Long, dayLabel: String, exerciseId: Long, dateIso: String) -> Unit,
  onToggleExpand: (Long) -> Unit,
  onToggleExerciseComplete: (Long, Boolean) -> Unit,
  onToggleSetComplete: (exerciseName: String, restSeconds: Int, set: ExerciseSetEntity, completed: Boolean) -> Unit,
  onToggleSetWarmup: (setId: Long) -> Unit,
  onAddWarmupSet: (exerciseId: Long) -> Unit,
  onSwapAlternative: (exerciseId: Long) -> Unit,
  onUpdateRir: (exerciseId: Long, rir: Int) -> Unit,
  onCycleSupersetGroup: (exerciseId: Long) -> Unit = {},
  onUpdateSetMetrics: (setId: Long, weightKg: Double?, reps: Int?) -> Unit,
  onAddSet: (Long) -> Unit,
  onRemoveSet: (Long, Long) -> Unit,
  onPickExerciseImage: (Long) -> Unit,
  onReorderExercises: (dayId: Long, orderedIds: List<Long>) -> Unit,
  onStartRestTimer: (exerciseName: String, seconds: Int) -> Unit,
  onAdjustRestTimer: (Int) -> Unit,
  onTogglePauseRestTimer: () -> Unit,
  onSkipRestTimer: () -> Unit,
  onSaveDayMeta: (dayId: Long, label: String, isRest: Boolean) -> Unit,
  onCopyDayTo: (sourceDayId: Long, targetDayId: Long, targetDayName: String) -> Unit,
  onSkipWorkoutDate: (LocalDate) -> Unit,
  onMakeRestDayWorkout: (LocalDate) -> Unit,
  onResetDay: (dayId: Long) -> Unit,
  onOpenVideoUrl: (String) -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val activeDate = uiState.activeDate
  val activeDateIso = activeDate.toString()
  val activeScope = uiState.activeDateScope
  val activeDisplay = uiState.activeDisplayDay ?: return
  val activePlan = activeDisplay.plan
  val selectedDay = activeDisplay.dayWithExercises
  val day = selectedDay.day
  val isEffectiveRest = activePlan.isEffectiveRest
  val isSkippedRest = activePlan.isSkippedRest

  val calendarDayName = remember(activeDate) {
    activeDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
  }
  val activeDateFormatted = remember(activeDate) {
    activeDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
  }
  val displayDayLabel = day.customLabel.ifBlank { calendarDayName }

  var showDayOptions by remember { mutableStateOf(false) }
  var showLibrarySheet by remember { mutableStateOf(false) }

  val dbExercises = selectedDay.sortedExercises
  var localExercises by remember(activeDateIso, day.id, dbExercises) { mutableStateOf(dbExercises) }
  var draggingExerciseId by remember { mutableStateOf<Long?>(null) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }

  val isActiveDateCompleted = !isEffectiveRest && uiState.isDateCompletedForDisplay(activeDisplay)
  val totalExercises = localExercises.size
  val completedExercises = localExercises.count { it.exercise.isCompleted }
  val dayProgress by animateFloatAsState(
    targetValue = if (totalExercises > 0) completedExercises.toFloat() / totalExercises.toFloat() else 0f,
    animationSpec = IronMotion.smoothSpring(),
    label = "exScreenProg",
  )
  // First incomplete lift = the current exercise; its card gets the luminous border
  val firstIncompleteIndex = if (isEffectiveRest) {
    -1
  } else {
    localExercises.indexOfFirst { !it.exercise.isCompleted }
  }

  val listState = rememberLazyListState()

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
          .navigationBarsPadding()
          .padding(bottom = 84.dp),
      )
    },
  ) { _ ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize()) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Minimal Black Top Header
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .clickable { onNavigateBack() },
            contentAlignment = Alignment.Center,
          ) {
            Icon(IronIcons.ArrowBack, contentDescription = "Back to days", tint = colors.inkPrimary, modifier = Modifier.size(21.dp))
          }

          Spacer(modifier = Modifier.width(4.dp))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "$calendarDayName, $activeDateFormatted",
              style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                letterSpacing = (-0.4).sp,
              ),
              color = colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val subText = when {
              isSkippedRest -> "Skipped rest day · Workouts shifted +1d"
              isEffectiveRest -> "Rest day"
              isActiveDateCompleted -> "${day.customLabel.ifBlank { "Workout" }} · Completed"
              totalExercises > 0 -> "${day.customLabel.ifBlank { "Workout" }} · $completedExercises of $totalExercises done"
              else -> day.customLabel.ifBlank { "No exercises yet" }
            }
            Text(
              text = subText,
              style = MaterialTheme.typography.bodySmall,
              color = if (!isEffectiveRest && isActiveDateCompleted) colors.success else colors.inkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .clickable { showDayOptions = true },
            contentAlignment = Alignment.Center,
          ) {
            Icon(IronIcons.MoreVert, contentDescription = "Day options", tint = colors.inkSecondary, modifier = Modifier.size(20.dp))
          }

          if (!isEffectiveRest) {
            Spacer(modifier = Modifier.width(2.dp))
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceCard)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                .clickable { showLibrarySheet = true },
              contentAlignment = Alignment.Center,
            ) {
              Icon(IronIcons.BookOpen, contentDescription = "Exercise library", tint = colors.inkPrimary, modifier = Modifier.size(17.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
              modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primary)
                .clickable { onAddExercise(day.id, displayDayLabel, activeDateIso) }
                .padding(horizontal = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(IronIcons.Plus, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(15.dp))
              Text("Add", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.onPrimary)
            }
          }
        }

        // Thin 3dp edge progress line
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(colors.surfaceElevated),
        ) {
          if (!isEffectiveRest && totalExercises > 0) {
            Box(
              modifier = Modifier
                .fillMaxWidth(dayProgress)
                .height(3.dp)
                .background(if (isActiveDateCompleted) colors.success else colors.primary),
            )
          }
        }

        // Exercises Notion To-Do List
        LazyColumn(
          state = listState,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 104.dp,
          ),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Live Workout Session Strip (isolated StateFlow so 1s clock ticks never recompose exercise rows!)
          if (!isEffectiveRest && localExercises.isNotEmpty()) {
            item(key = "live_session_strip_$activeDateIso", contentType = "live_session") {
              LiveWorkoutSessionBar(
                liveSessionFlow = liveSessionFlow,
                onStart = onStartLiveSession,
                onTogglePause = onTogglePauseLiveSession,
                onFinish = onFinishLiveSession,
              )
            }
          }

          // Quiet Past/Upcoming Week Context Strip (edits stay isolated to this exact date)
          if (activeScope != CalendarDateScope.CURRENT_WEEK && !isEffectiveRest) {
            item(key = "week_scope_banner_$activeDateIso", contentType = "banner") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(colors.surfaceCard)
                  .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(IronIcons.Calendar, contentDescription = null, tint = colors.success, modifier = Modifier.size(16.dp))
                Text(
                  text = if (activeScope == CalendarDateScope.PAST_WEEK) {
                    "Past week ($activeDateFormatted) · Edits save independently to this date"
                  } else {
                    "Upcoming week ($activeDateFormatted) · Edits save independently to this date"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.inkSecondary,
                )
              }
            }
          }

          // Optional Deload Week Quiet Strip
          if (uiState.isDeloadWeek && !isEffectiveRest) {
            item(key = "deload_banner_${day.id}", contentType = "banner") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(colors.surfaceCard)
                  .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(IronIcons.MoonRest, contentDescription = null, tint = colors.success, modifier = Modifier.size(16.dp))
                Text(
                  text = "Deload week active · half working sets · −15% load",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.inkSecondary,
                )
              }
            }
          }

          // Day Complete Summary Card
          item(key = "complete_banner_${day.id}_$activeDateIso", contentType = "complete_banner") {
            AnimatedVisibility(
              visible = isActiveDateCompleted && !isEffectiveRest,
              enter = expandVertically() + fadeIn(),
              exit = shrinkVertically() + fadeOut(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(20.dp))
                  .background(colors.successSoft)
                  .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.success),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(IronIcons.Check, contentDescription = null, tint = colors.onSuccess, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text("$calendarDayName complete", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.inkPrimary)
                  val vol = if (selectedDay.totalVolumeKg > 0.0) {
                    " · ${WorkoutLogic.formatWeightWithUnit(selectedDay.totalVolumeKg, uiState.weightUnit)}"
                  } else ""
                  Text("${selectedDay.exercises.size} exercises · ${selectedDay.totalSetsCompleted} sets$vol", style = MaterialTheme.typography.bodySmall, color = colors.success)
                }
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceCard)
                    .clickable { onResetDay(day.id) }
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                ) {
                  Text(
                    text = if (activeScope == CalendarDateScope.CURRENT_WEEK) "Reset week" else "Clear checks",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary,
                  )
                }
              }
            }
          }

          when {
            isEffectiveRest -> {
              item(key = "rest_state_${activeDate}", contentType = "rest_state") {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(24.dp))
                    .padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Box(
                    modifier = Modifier
                      .size(60.dp)
                      .clip(CircleShape)
                      .background(colors.successSoft),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(IronIcons.MoonRest, contentDescription = null, tint = colors.success, modifier = Modifier.size(28.dp))
                  }
                  Spacer(modifier = Modifier.height(16.dp))
                  Text(
                    text = if (isSkippedRest) "Skipped · Rest day" else "Active recovery",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.inkPrimary,
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = if (isSkippedRest) {
                      "Only $activeDateFormatted was marked as rest. All following workouts shifted forward by 1 day."
                    } else {
                      "Aim for 7,000–10,000 light steps, 130–160g daily protein, 5g creatine, and 7.5–9h sleep. Muscle grows while you recover."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center,
                  )
                  Spacer(modifier = Modifier.height(24.dp))
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(52.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .background(colors.primary)
                      .clickable { onMakeRestDayWorkout(activeDate) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    Icon(IronIcons.Dumbbell, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = if (isSkippedRest) "Undo skip & train today" else "Make this a workout day",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = colors.onPrimary,
                    )
                  }
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = "Moves your next workout onto $activeDateFormatted and adjusts every following day",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }
            localExercises.isEmpty() -> {
              item(key = "empty_state_${day.id}", contentType = "empty_state") {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(24.dp))
                    .padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Box(
                    modifier = Modifier
                      .size(60.dp)
                      .clip(CircleShape)
                      .background(colors.successSoft),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(IronIcons.Dumbbell, contentDescription = null, tint = colors.success, modifier = Modifier.size(28.dp))
                  }
                  Spacer(modifier = Modifier.height(16.dp))
                  Text("No exercises for $calendarDayName", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = colors.inkPrimary, textAlign = TextAlign.Center)
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = "Add exercises with sets, reps, rest time, form photos, and tutorial links.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center,
                  )
                  Spacer(modifier = Modifier.height(24.dp))
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(52.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .background(colors.primary)
                      .clickable { onAddExercise(day.id, displayDayLabel, activeDateIso) },
                    contentAlignment = Alignment.Center,
                  ) {
                    Text("Add first exercise", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.onPrimary)
                  }
                }
              }
            }
            else -> {
              itemsIndexed(
                items = localExercises,
                key = { _, item -> item.exercise.id },
                contentType = { _, _ -> "exercise_card" },
              ) { index, exerciseItem ->
                val isDragging = draggingExerciseId == exerciseItem.exercise.id
                ExerciseCard(
                  item = exerciseItem,
                  weightUnit = uiState.weightUnit,
                  isDeloadWeek = uiState.isDeloadWeek,
                  isExpanded = exerciseItem.exercise.id in uiState.expandedExerciseIds,
                  isDragging = isDragging,
                  canMoveUp = index > 0,
                  canMoveDown = index < localExercises.lastIndex,
                  onToggleExpand = { onToggleExpand(exerciseItem.exercise.id) },
                  onToggleExerciseComplete = { done -> onToggleExerciseComplete(exerciseItem.exercise.id, done) },
                  onToggleSetComplete = { set, done ->
                    onToggleSetComplete(exerciseItem.exercise.name, exerciseItem.exercise.restSeconds, set, done)
                  },
                  onToggleSetWarmup = onToggleSetWarmup,
                  onAddWarmupSet = { onAddWarmupSet(exerciseItem.exercise.id) },
                  onSwapAlternative = { onSwapAlternative(exerciseItem.exercise.id) },
                  onUpdateRir = { rir -> onUpdateRir(exerciseItem.exercise.id, rir) },
                  onCycleSupersetGroup = { onCycleSupersetGroup(exerciseItem.exercise.id) },
                  onUpdateSetMetrics = onUpdateSetMetrics,
                  onAddSet = { onAddSet(exerciseItem.exercise.id) },
                  onRemoveSet = { setId -> onRemoveSet(exerciseItem.exercise.id, setId) },
                  onPickExerciseImage = { onPickExerciseImage(exerciseItem.exercise.id) },
                  onWatchTutorial = onOpenVideoUrl,
                  onEditExercise = { onEditExercise(day.id, displayDayLabel, exerciseItem.exercise.id, activeDateIso) },
                  onStartRestTimer = {
                    onStartRestTimer(
                      exerciseItem.exercise.name,
                      exerciseItem.exercise.restSeconds.coerceAtLeast(30),
                    )
                  },
                  onMoveUp = {
                    val reordered = WorkoutLogic.moveItem(localExercises, index, index - 1)
                    localExercises = reordered
                    onReorderExercises(day.id, reordered.map { it.exercise.id })
                  },
                  onMoveDown = {
                    val reordered = WorkoutLogic.moveItem(localExercises, index, index + 1)
                    localExercises = reordered
                    onReorderExercises(day.id, reordered.map { it.exercise.id })
                  },
                  onDragStart = {
                    draggingExerciseId = exerciseItem.exercise.id
                    dragOffsetY = 0f
                  },
                  onDragDelta = { deltaY ->
                    dragOffsetY += deltaY
                    val thresholdPx = 140f
                    val currentIdx = localExercises.indexOfFirst { it.exercise.id == exerciseItem.exercise.id }
                    if (currentIdx != -1) {
                      if (dragOffsetY > thresholdPx && currentIdx < localExercises.lastIndex) {
                        localExercises = WorkoutLogic.moveItem(localExercises, currentIdx, currentIdx + 1)
                        dragOffsetY -= thresholdPx
                      } else if (dragOffsetY < -thresholdPx && currentIdx > 0) {
                        localExercises = WorkoutLogic.moveItem(localExercises, currentIdx, currentIdx - 1)
                        dragOffsetY += thresholdPx
                      }
                    }
                  },
                  onDragEnd = {
                    if (draggingExerciseId != null) {
                      draggingExerciseId = null
                      dragOffsetY = 0f
                      onReorderExercises(day.id, localExercises.map { it.exercise.id })
                    }
                  },
                  isCurrentExercise = index == firstIncompleteIndex,
                  modifier = Modifier
                    .animateItem()
                    .zIndex(if (isDragging) 10f else 0f)
                    .graphicsLayer {
                      translationY = if (isDragging) dragOffsetY else 0f
                      scaleX = if (isDragging) 1.02f else 1f
                      scaleY = if (isDragging) 1.02f else 1f
                    },
                )
              }

              // Quiet bottom quick-add buttons (Library + Custom)
              item(key = "add_footer_${day.id}", contentType = "footer") {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Row(
                    modifier = Modifier
                      .weight(1f)
                      .height(52.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .background(colors.surfaceCard)
                      .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                      .clickable { showLibrarySheet = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    Icon(IronIcons.BookOpen, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Browse library", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.inkPrimary)
                  }
                  Row(
                    modifier = Modifier
                      .weight(1f)
                      .height(52.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .background(colors.surfaceCard)
                      .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                      .clickable { onAddExercise(day.id, displayDayLabel, activeDateIso) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    Icon(IronIcons.Plus, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Custom", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.inkPrimary)
                  }
                }
              }
            }
          }
        }
      }

      // Isolated Rest Timer Host: 1s ticks ONLY recompose RestTimerDock
      RestTimerOverlay(
        restTimerFlow = restTimerFlow,
        onAdjustSeconds = onAdjustRestTimer,
        onTogglePause = onTogglePauseRestTimer,
        onSkip = onSkipRestTimer,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding(),
      )
    }
  }

  if (showLibrarySheet) {
    ExerciseLibrarySheet(
      title = "Add to $calendarDayName, $activeDateFormatted",
      actionLabel = "+ Add",
      onSelect = { item -> onQuickAddFromLibrary(day.id, item) },
      onDismiss = { showLibrarySheet = false },
    )
  }

  if (showDayOptions) {
    DayOptionsSheet(
      targetDate = activeDate,
      selectedDay = selectedDay,
      isEffectiveRest = isEffectiveRest,
      isSkippedRest = isSkippedRest,
      allDays = uiState.days,
      onDismiss = { showDayOptions = false },
      onSaveDayMeta = { label, isRest -> onSaveDayMeta(day.id, label, isRest) },
      onCopyToDay = { targetId, targetName -> onCopyDayTo(day.id, targetId, targetName) },
      onSkipWorkoutDate = { onSkipWorkoutDate(activeDate) },
      onMakeRestDayWorkout = { onMakeRestDayWorkout(activeDate) },
      onResetDay = { onResetDay(day.id) },
    )
  }
}

@Composable
private fun LiveWorkoutSessionBar(
  liveSessionFlow: StateFlow<LiveWorkoutSessionState>,
  onStart: () -> Unit,
  onTogglePause: () -> Unit,
  onFinish: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val session by liveSessionFlow.collectAsStateWithLifecycle()

  if (!session.isActive) {
    val startInteractionSource = remember { MutableInteractionSource() }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .pressScale(startInteractionSource, pressedScale = 0.98f)
        .clip(RoundedCornerShape(18.dp))
        .background(colors.surfaceCard)
        .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
        .clickable(interactionSource = startInteractionSource, indication = null) { onStart() }
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(colors.success),
        )
        Column {
          Text(
            text = "Start live workout",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
          )
          Text(
            text = "Track duration, PRs & generate summary card",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted,
          )
        }
      }
      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(colors.success)
          .padding(horizontal = 16.dp, vertical = 9.dp),
      ) {
        Text(
          text = "Start",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = colors.onSuccess,
        )
      }
    }
  } else {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(colors.surfaceCard)
        .border(1.dp, colors.success.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(9.dp)
          .clip(CircleShape)
          .background(if (session.isPaused) colors.inkMuted else colors.success),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = WorkoutSessionController.formatElapsed(session.elapsedSeconds),
          style = IronSetTextStyles.TabularTimer.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
          color = colors.inkPrimary,
        )
        val prLabel = if (session.sessionPrs.isNotEmpty()) {
          " · ${session.sessionPrs.size} ${if (session.sessionPrs.size == 1) "PR" else "PRs"}"
        } else ""
        Text(
          text = (if (session.isPaused) "Paused" else "Live session") + prLabel,
          style = MaterialTheme.typography.labelSmall,
          color = if (session.sessionPrs.isNotEmpty()) colors.success else colors.inkSecondary,
        )
      }

      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(CircleShape)
          .background(colors.surfaceElevated)
          .clickable { onTogglePause() },
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (session.isPaused) IronIcons.Play else IronIcons.Pause,
          contentDescription = if (session.isPaused) "Resume session" else "Pause session",
          tint = colors.inkPrimary,
          modifier = Modifier.size(15.dp),
        )
      }

      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(colors.success)
          .clickable { onFinish() }
          .padding(horizontal = 18.dp, vertical = 12.dp),
      ) {
        Text(
          text = "Finish",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = colors.onSuccess,
        )
      }
    }
  }
}

@Composable
private fun RestTimerOverlay(
  restTimerFlow: StateFlow<RestTimerState>,
  onAdjustSeconds: (Int) -> Unit,
  onTogglePause: () -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val timerState by restTimerFlow.collectAsStateWithLifecycle()
  val context = LocalContext.current

  DisposableEffect(timerState.isRunning) {
    val window = (context as? Activity)?.window
    if (timerState.isRunning) {
      window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  RestTimerDock(
    timerState = timerState,
    onAdjustSeconds = onAdjustSeconds,
    onTogglePause = onTogglePause,
    onSkip = onSkip,
    modifier = modifier,
  )
}

private fun openTutorialUrl(context: Context, rawUrl: String) {
  try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)))
  } catch (_: Exception) {
    Toast.makeText(context, "Could not open tutorial link", Toast.LENGTH_SHORT).show()
  }
}

private fun sampleNoirState(): WorkoutHomeUiState {
  val done1 = ExerciseWithSets(
    exercise = ExerciseEntity(
      id = 1, dayId = 4, name = "Seated DB Overhead Press", muscleGroup = "Shoulders",
      targetSets = 3, targetReps = 10, restSeconds = 165,
      imagePath = "drawable://ex_push_b_1_seated_db_ohp",
      videoUrl = "https://www.youtube.com/watch?v=C0We_bEyxlM",
      notes = null, sortOrder = 0, isCompleted = true,
      repRangeMin = 6, repRangeMax = 10,
      altName = "Smith Overhead Press", altVideoUrl = "https://www.youtube.com/watch?v=C0We_bEyxlM", targetRir = 1,
    ),
    sets = listOf(
      ExerciseSetEntity(1, 1, 1, 22.5, 10, true, 20.0, 9, isWarmup = false),
      ExerciseSetEntity(2, 1, 2, 22.5, 10, true, 20.0, 9, isWarmup = false),
      ExerciseSetEntity(3, 1, 3, 22.5, 10, true, 20.0, 8, isWarmup = false),
    ),
  )
  val done2 = ExerciseWithSets(
    exercise = ExerciseEntity(
      id = 2, dayId = 4, name = "Incline Barbell Press (30°)", muscleGroup = "Chest",
      targetSets = 3, targetReps = 10, restSeconds = 150,
      imagePath = "drawable://ex_push_b_2_incline_barbell_press",
      videoUrl = "https://www.youtube.com/watch?v=JgP9JJnmsjc",
      notes = null, sortOrder = 1, isCompleted = true,
      repRangeMin = 8, repRangeMax = 12,
      altName = "Smith Incline Press", altVideoUrl = "https://www.youtube.com/watch?v=JgP9JJnmsjc", targetRir = 1,
    ),
    sets = listOf(ExerciseSetEntity(4, 2, 1, 65.0, 10, true, 60.0, 10)),
  )
  val active = ExerciseWithSets(
    exercise = ExerciseEntity(
      id = 3, dayId = 4, name = "Cable Lateral Raise", muscleGroup = "Shoulders",
      targetSets = 4, targetReps = 15, restSeconds = 90,
      imagePath = "drawable://ex_push_b_4_cable_lateral_raise",
      videoUrl = "https://www.youtube.com/shorts/f_OGBg2KxgY",
      notes = "Target: 12–15 reps\nMaintain smooth, strict tension on the side delts with zero torso swing.",
      sortOrder = 2, isCompleted = false,
      repRangeMin = 12, repRangeMax = 15,
      altName = "DB Lateral Raise", altVideoUrl = "https://www.youtube.com/watch?v=ou649_m0uE4", targetRir = 0,
    ),
    sets = listOf(
      ExerciseSetEntity(5, 3, 1, 5.0, 12, true, 5.0, 12, isWarmup = true),
      ExerciseSetEntity(6, 3, 2, 10.0, 15, true, 10.0, 14, isWarmup = false),
      ExerciseSetEntity(7, 3, 3, 10.0, 15, true, 10.0, 13, isWarmup = false),
      ExerciseSetEntity(8, 3, 4, 10.0, 14, false, 10.0, 12, isWarmup = false),
    ),
  )
  val upcoming = ExerciseWithSets(
    exercise = ExerciseEntity(
      id = 4, dayId = 4, name = "EZ-Bar Skullcrusher", muscleGroup = "Arms",
      targetSets = 2, targetReps = 10, restSeconds = 90,
      imagePath = "drawable://ex_push_b_5_ez_bar_skullcrusher",
      videoUrl = "https://www.youtube.com/watch?v=D47mYdoKllE",
      notes = null, sortOrder = 3, isCompleted = false,
      repRangeMin = 8, repRangeMax = 12,
      altName = "Cable Overhead Extension", altVideoUrl = "https://www.youtube.com/watch?v=D47mYdoKllE", targetRir = 1,
    ),
    sets = listOf(ExerciseSetEntity(9, 4, 1, 25.0, 10, false, 22.5, 10)),
  )
  val days = listOf(
    DayWithExercises(WorkoutDayEntity(1, 1, 0, "MON", "Monday", "Push A · Chest, Delts & Triceps", false, true), listOf(done1)),
    DayWithExercises(WorkoutDayEntity(2, 1, 1, "TUE", "Tuesday", "Pull A · Lats, Back & Biceps", false, true), listOf(done1)),
    DayWithExercises(WorkoutDayEntity(3, 1, 2, "WED", "Wednesday", "Legs A · Quads, Posterior & Abs", false, true), listOf(done1)),
    DayWithExercises(WorkoutDayEntity(4, 1, 3, "THU", "Thursday", "Push B · Shoulders, Chest & Triceps", false, false), listOf(done1, done2, active, upcoming)),
    DayWithExercises(WorkoutDayEntity(5, 1, 4, "FRI", "Friday", "Pull B · Upper Back, Lats & Biceps", false, false), listOf(active)),
    DayWithExercises(WorkoutDayEntity(6, 1, 5, "SAT", "Saturday", "Legs B · Glutes, Hamstrings & Abs", false, false), listOf(active)),
    DayWithExercises(WorkoutDayEntity(7, 1, 6, "SUN", "Sunday", "Active Recovery · Fuel & Sleep", true, false), emptyList()),
  )
  return WorkoutHomeUiState(
    user = UserEntity(1, "mayank@ironset.fit", "Mayank", "", ""),
    days = days,
    todayDayIndex = 3,
    selectedDayIndex = 3,
    loggedDatesIso = setOf("2026-12-02", "2026-12-04", "2026-12-07", "2026-12-10", "2026-12-14", "2026-12-17", "2026-12-18", "2026-12-19"),
    currentStreakDays = 4,
    isCloudSynced = true,
    expandedExerciseIds = setOf(3L),
  )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DayDeckPreview() {
  DayDeckPreviewHost(sampleNoirState(), themeMode = AppThemeMode.DARK)
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DayDeckLightPreview() {
  DayDeckPreviewHost(sampleNoirState(), themeMode = AppThemeMode.LIGHT)
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DayDeckMonthPreview() {
  DayDeckPreviewHost(
    sampleNoirState().copy(
      calendarMode = DeckCalendarMode.MONTH,
      displayedYearMonth = YearMonth.of(2026, 12),
    ),
    themeMode = AppThemeMode.DARK,
  )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DayDeckYearPreview() {
  DayDeckPreviewHost(
    sampleNoirState().copy(
      calendarMode = DeckCalendarMode.YEAR,
      displayedYearMonth = YearMonth.of(2026, 12),
    ),
    themeMode = AppThemeMode.DARK,
  )
}

@Composable
private fun DayDeckPreviewHost(
  state: WorkoutHomeUiState,
  themeMode: AppThemeMode = AppThemeMode.DARK,
) {
  IronSetTheme(themeMode = themeMode) {
    DayDeckContent(
      uiState = state,
      restTimerFlow = remember { MutableStateFlow(RestTimerState()) },
      snackbarHostState = remember { SnackbarHostState() },
      onPageChanged = {},
      onOpenDay = {},
      onOpenCalendarDate = {},
      onPreviousWeek = {},
      onNextWeek = {},
      onCycleCalendarMode = {},
      onSetCalendarMode = {},
      onStepMonth = {},
      onStepYear = {},
      onSelectMonthFromYear = {},
      onJumpToToday = {},
      onOpenProgress = {},
      onSyncCloudNow = {},
      onSaveDayMeta = { _, _, _, _ -> },
      onCopyDayTo = { _, _, _ -> },
      onSkipWorkoutDate = {},
      onMakeRestDayWorkout = {},
      onResetDay = { _, _ -> },
      onLoadSampleSplit = {},
      onSelectWeightUnit = {},
      onSelectThemeMode = {},
      onToggleDeloadWeek = {},
      onToggleRestChime = {},
      onToggleWorkoutReminder = { _, _ -> },
      onToggleFuelReminder = { _, _ -> },
      onSaveCurrentSplit = {},
      onSelectBuiltInProgram = {},
      onSelectCustomTemplate = {},
      onDeleteCustomTemplate = {},
      onExportBackup = {},
      onImportBackup = {},
      onAdjustRestTimer = {},
      onTogglePauseRestTimer = {},
      onSkipRestTimer = {},
      onSignOut = {},
    )
  }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DayExercisesPreview() {
  IronSetTheme(themeMode = AppThemeMode.DARK) {
    DayExercisesContent(
      uiState = sampleNoirState(),
      restTimerFlow = remember {
        MutableStateFlow(
          RestTimerState(isRunning = true, exerciseName = "Cable Lateral Raise", totalSeconds = 90, remainingSeconds = 64),
        )
      },
      snackbarHostState = remember { SnackbarHostState() },
      onNavigateBack = {},
      onAddExercise = { _, _, _ -> },
      onQuickAddFromLibrary = { _, _ -> },
      onEditExercise = { _, _, _, _ -> },
      onToggleExpand = {},
      onToggleExerciseComplete = { _, _ -> },
      onToggleSetComplete = { _, _, _, _ -> },
      onToggleSetWarmup = {},
      onAddWarmupSet = {},
      onSwapAlternative = {},
      onUpdateRir = { _, _ -> },
      onUpdateSetMetrics = { _, _, _ -> },
      onAddSet = {},
      onRemoveSet = { _, _ -> },
      onPickExerciseImage = {},
      onReorderExercises = { _, _ -> },
      onStartRestTimer = { _, _ -> },
      onAdjustRestTimer = {},
      onTogglePauseRestTimer = {},
      onSkipRestTimer = {},
      onSaveDayMeta = { _, _, _ -> },
      onCopyDayTo = { _, _, _ -> },
      onSkipWorkoutDate = {},
      onMakeRestDayWorkout = {},
      onResetDay = {},
      onOpenVideoUrl = {},
    )
  }
}
