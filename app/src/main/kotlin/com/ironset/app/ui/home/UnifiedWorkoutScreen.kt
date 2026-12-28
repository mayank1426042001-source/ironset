package com.ironset.app.ui.home

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ExerciseWithSets
import com.ironset.app.data.repository.LibraryExercise
import com.ironset.app.domain.model.RestTimerState
import com.ironset.app.domain.util.CalendarDateScope
import com.ironset.app.domain.util.WeeklyCycleLogic
import com.ironset.app.domain.util.WorkoutDayActionMode
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.system.LiveWorkoutSessionState
import com.ironset.app.system.RestTimerNotificationHelper
import com.ironset.app.system.WorkoutSessionController
import com.ironset.app.ui.components.ExerciseCard
import com.ironset.app.ui.components.ExerciseLibrarySheet
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.PrCelebrationOverlay
import com.ironset.app.ui.components.RestTimerDock
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.cardElevation
import com.ironset.app.ui.components.sheetElevation
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.theme.IronMotion
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import com.ironset.app.ui.theme.confirm
import com.ironset.app.ui.theme.pressScale
import com.ironset.app.ui.theme.tick
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private fun smoothstep(t: Float): Float {
  val x = t.coerceIn(0f, 1f)
  return x * x * (3f - 2f * x)
}

/**
 * Unified Workout Home + Active Workout Screen (Tab 1):
 * Uses a single full-screen Box + fixed-height top chrome + 1:1 GPU-interpolated overlay layer (Option A)
 * so the LazyColumn NEVER changes layout height while scrolling — eliminating all jitter and jumps!
 */
@Composable
fun UnifiedWorkoutScreen(
  viewModel: WorkoutHomeViewModel,
  scrollToWorkoutToken: Int = 0,
  onAddExercise: (dayId: Long, dayLabel: String, dateIso: String) -> Unit,
  onEditExercise: (dayId: Long, dayLabel: String, exerciseId: Long, dateIso: String) -> Unit,
  onOpenLibraryTab: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val completedSummary by viewModel.completedSessionSummary.collectAsStateWithLifecycle()
  val prCelebration by viewModel.prCelebration.collectAsStateWithLifecycle()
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

  UnifiedWorkoutContent(
    uiState = uiState,
    restTimerFlow = viewModel.restTimerState,
    liveSessionFlow = viewModel.liveSessionState,
    snackbarHostState = snackbarHostState,
    scrollToWorkoutToken = scrollToWorkoutToken,
    onSelectDay = viewModel::selectDay,
    onPreviousWeek = { viewModel.goToPreviousWeek(landOnSunday = false) },
    onNextWeek = { viewModel.goToNextWeek(landOnMonday = true) },
    onOpenCalendarDate = viewModel::openDateInWeekDeck,
    onJumpToToday = viewModel::selectToday,
    onStartLiveSession = viewModel::startLiveSession,
    onTogglePauseLiveSession = viewModel::togglePauseLiveSession,
    onFinishLiveSession = viewModel::finishLiveSession,
    onViewSummary = viewModel::openSummaryForActiveDate,
    onAddExercise = onAddExercise,
    onEditExercise = onEditExercise,
    onDeleteExercise = viewModel::deleteExercise,
    onReplaceExercise = viewModel::replaceExerciseFromLibrary,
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
    onLoadSampleSplit = viewModel::loadSampleSplit,
    onOpenVideoUrl = { url -> openTutorialUrlSafe(context, url) },
  )

  // Non-modal: only the celebration card consumes touches, logging continues under it.
  PrCelebrationOverlay(
    event = prCelebration,
    weightUnit = uiState.weightUnit,
    onDismiss = viewModel::dismissPrCelebration,
  )

  completedSummary?.let { summary ->
    SessionSummarySheet(
      summary = summary,
      weightUnit = uiState.weightUnit,
      onDismiss = viewModel::dismissSessionSummary,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedWorkoutContent(
  uiState: WorkoutHomeUiState,
  restTimerFlow: StateFlow<RestTimerState>,
  liveSessionFlow: StateFlow<LiveWorkoutSessionState>,
  snackbarHostState: SnackbarHostState,
  scrollToWorkoutToken: Int,
  onSelectDay: (Int) -> Unit,
  onPreviousWeek: () -> Unit,
  onNextWeek: () -> Unit,
  onOpenCalendarDate: (LocalDate) -> Unit,
  onJumpToToday: () -> Unit,
  onStartLiveSession: () -> Unit,
  onTogglePauseLiveSession: () -> Unit,
  onFinishLiveSession: () -> Unit,
  onViewSummary: () -> Unit,
  onAddExercise: (dayId: Long, dayLabel: String, dateIso: String) -> Unit,
  onEditExercise: (dayId: Long, dayLabel: String, exerciseId: Long, dateIso: String) -> Unit,
  onDeleteExercise: (exerciseId: Long) -> Unit,
  onReplaceExercise: (exerciseId: Long, item: LibraryExercise) -> Unit,
  onToggleExpand: (Long) -> Unit,
  onToggleExerciseComplete: (Long, Boolean) -> Unit,
  onToggleSetComplete: (exerciseName: String, restSeconds: Int, set: ExerciseSetEntity, completed: Boolean) -> Unit,
  onToggleSetWarmup: (setId: Long) -> Unit,
  onAddWarmupSet: (exerciseId: Long) -> Unit,
  onSwapAlternative: (exerciseId: Long) -> Unit,
  onUpdateRir: (exerciseId: Long, rir: Int) -> Unit,
  onCycleSupersetGroup: (exerciseId: Long) -> Unit,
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
  onLoadSampleSplit: () -> Unit,
  onOpenVideoUrl: (String) -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val backToTopInteractionSource = remember { MutableInteractionSource() }
  val todayPillInteractionSource = remember { MutableInteractionSource() }
  val calendarInteractionSource = remember { MutableInteractionSource() }
  val dayOptionsInteractionSource = remember { MutableInteractionSource() }
  val addExerciseInteractionSource = remember { MutableInteractionSource() }

  val activeDate = uiState.activeDate
  val activeDateIso = activeDate.toString()
  val activeScope = uiState.activeDateScope
  val activeDisplay = uiState.activeDisplayDay
  val activePlan = activeDisplay?.plan ?: uiState.activeDatePlan
  val selectedDay = activeDisplay?.dayWithExercises
  val day = selectedDay?.day
  val isEffectiveRest = activePlan.isEffectiveRest
  val isSkippedRest = activePlan.isSkippedRest

  var showCalendarSheet by remember { mutableStateOf(false) }
  var showDayOptions by remember { mutableStateOf(false) }
  var holdActionExercise by remember { mutableStateOf<ExerciseWithSets?>(null) }
  var replaceTargetExercise by remember { mutableStateOf<ExerciseWithSets?>(null) }
  var deleteConfirmExercise by remember { mutableStateOf<ExerciseWithSets?>(null) }

  val dbExercises = selectedDay?.sortedExercises.orEmpty()
  var localExercises by remember(activeDateIso, day?.id, dbExercises) { mutableStateOf(dbExercises) }
  var draggingExerciseId by remember { mutableStateOf<Long?>(null) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }

  // Measured geometry (pixels) for 1:1 scroll-linked overlay positioning — NEVER changes LazyColumn height!
  var topChromeHeightPx by remember { mutableIntStateOf(with(density) { 154.dp.roundToPx() }) }
  var heroSlotOffsetInsideItem0Px by remember { mutableFloatStateOf(with(density) { 326.dp.toPx() }) }
  val topListGapPx = remember(density) { with(density) { 22.dp.toPx() } }
  val dockTopPaddingPx = remember(density) { with(density) { 8.dp.toPx() } }

  // Live session state collected here for exact tab top positioning (active collapses "Start Workout" row)
  val liveSession by liveSessionFlow.collectAsStateWithLifecycle()

  // Exact clearance so Item 2 (first Exercise Card) lands 12dp cleanly below the pinned "Active Workout" pill tab!
  // Active dock bottom = topChrome + 8 + 60 = +68dp; Tab = +74..+101dp; +12dp gap = +113dp; minus 22dp list padding = 91dp (92 for margin).
  val exerciseLandingOffsetPx = remember(density) { with(density) { 92.dp.roundToPx() } }

  // Deep-link or widget jump straight down to the exercises with Active Workout tab aligned cleanly above
  LaunchedEffect(scrollToWorkoutToken) {
    if (scrollToWorkoutToken > 0) {
      listState.animateScrollToItem(index = 2, scrollOffset = -exerciseLandingOffsetPx)
    }
  }

  val topChromeHeightDp = with(density) { topChromeHeightPx.toDp() }
  val activeHeaderItemKey = "workout_section_header_$activeDateIso"

  // Current scroll offset from top of Item 0 (pixels)
  val item0ScrollPx by remember {
    derivedStateOf {
      if (listState.firstVisibleItemIndex == 0) {
        listState.firstVisibleItemScrollOffset.toFloat()
      } else {
        10_000f
      }
    }
  }

  // Exact rest Y (below circle ring) and pinned dock Y (directly below fixed 7-day strip)
  val heroRestY = topChromeHeightPx + topListGapPx + heroSlotOffsetInsideItem0Px
  val dockTargetY = topChromeHeightPx + dockTopPaddingPx
  val dockTravelDistance = (heroRestY - dockTargetY).coerceAtLeast(1f)

  // Single continuous button Y coordinate: follows scroll 1:1 until it reaches dockTargetY, then pins cleanly!
  val morphDockY by remember(heroRestY, dockTargetY) {
    derivedStateOf {
      (heroRestY - item0ScrollPx).coerceAtLeast(dockTargetY)
    }
  }

  // Option A morph progress (0 = centered pill below ring, 1 = "Start Workout" at top-left + Runner/Timer risen below!)
  val morphProgress by remember(dockTravelDistance) {
    derivedStateOf {
      val morphStart = dockTravelDistance * 0.42f
      val morphSpan = (dockTravelDistance - morphStart).coerceAtLeast(1f)
      smoothstep(((item0ScrollPx - morphStart) / morphSpan).coerceIn(0f, 1f))
    }
  }

  // Dock backdrop fades in smoothly just as the button locks beneath the 7-day strip
  val dockBackdropAlpha by remember(dockTravelDistance) {
    derivedStateOf {
      val start = dockTravelDistance * 0.72f
      val span = (dockTravelDistance - start).coerceAtLeast(1f)
      smoothstep(((item0ScrollPx - start) / span).coerceIn(0f, 1f))
    }
  }

  // Back-to-top `<` button smoothly fades in once the ring starts clearing
  val showBackToTop by remember(dockTravelDistance) {
    derivedStateOf {
      item0ScrollPx > dockTravelDistance * 0.55f
    }
  }

  // Continuous progress (0..1) as the inline "Active Workout" heading reaches the bottom of the docked timer!
  // Active dock = 44dp control row + 8dp top/bottom padding = 60dp; idle morph dock = 76dp.
  val dockContentHeightPx = remember(density, liveSession.isActive) {
    with(density) { (if (liveSession.isActive) 60.dp else 76.dp).toPx() }
  }
  val activeTabTransitionSpanPx = remember(density) { with(density) { 58.dp.toPx() } }

  val activeTabProgress by remember(activeHeaderItemKey, dockContentHeightPx, activeTabTransitionSpanPx) {
    derivedStateOf {
      val visibleInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeHeaderItemKey }
      when {
        visibleInfo != null -> {
          // Starts shrinking as inline "Active Workout" nears the timer, and finishes 100% locked
          // right as the first exercise card settles 12dp below the pinned "Active Workout" tab!
          val triggerOffset = dockContentHeightPx + with(density) { 35.dp.toPx() }
          smoothstep(((triggerOffset - visibleInfo.offset) / activeTabTransitionSpanPx).coerceIn(0f, 1f))
        }
        listState.firstVisibleItemIndex >= 2 -> 1f
        else -> 0f
      }
    }
  }

  val headerDateTitle = remember(activeDate, uiState.todayDate) {
    val dateFmt = activeDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
    if (activeDate == uiState.todayDate) {
      "Today, $dateFmt"
    } else {
      val dow = activeDate.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
      "$dow, $dateFmt"
    }
  }
  val calendarDayName = remember(activeDate) {
    activeDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
  }
  val activeDateShort = remember(activeDate) {
    activeDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
  }
  val displayDayLabel = day?.customLabel?.ifBlank { calendarDayName } ?: calendarDayName

  // Live workout metrics for Activity Ring & summary readouts
  val totalExercises = if (isEffectiveRest) 0 else localExercises.size
  val completedExercises = if (isEffectiveRest) 0 else localExercises.count { it.exercise.isCompleted }
  val totalWorkingSets = remember(localExercises, isEffectiveRest) {
    if (isEffectiveRest) 0 else localExercises.sumOf { ex -> ex.workingSets.size.coerceAtLeast(ex.exercise.targetSets) }
  }
  val completedWorkingSets = remember(localExercises, isEffectiveRest) {
    if (isEffectiveRest) 0 else localExercises.sumOf { ex ->
      if (ex.exercise.isCompleted) {
        ex.workingSets.size.coerceAtLeast(ex.exercise.targetSets)
      } else {
        ex.workingSets.count { it.isCompleted }
      }
    }
  }
  val dayVolumeKg = remember(localExercises, isEffectiveRest) {
    if (isEffectiveRest) 0.0 else localExercises.sumOf { ex ->
      ex.workingSets.filter { it.isCompleted }.sumOf { s -> (s.weightKg ?: 0.0) * (s.reps ?: 0) }
    }
  }
  val isActiveDateCompleted = activeDisplay != null && !isEffectiveRest && uiState.isDateCompletedForDisplay(activeDisplay)
  val dayActionMode = remember(activeDate, uiState.todayDate, isEffectiveRest, isActiveDateCompleted) {
    WeeklyCycleLogic.resolveDayActionMode(
      targetDate = activeDate,
      today = uiState.todayDate,
      isEffectiveRest = isEffectiveRest,
      isCompleted = isActiveDateCompleted,
    )
  }
  val isLiveSessionForThisDate = liveSession.isActive && liveSession.dateIso == activeDateIso
  val showLiveMorphDock = !isEffectiveRest &&
    (dayActionMode == WorkoutDayActionMode.TODAY_READY || isLiveSessionForThisDate)
  val isFutureDate = dayActionMode == WorkoutDayActionMode.FUTURE_PLANNED
  val isPastDate = dayActionMode == WorkoutDayActionMode.PAST_COMPLETED ||
    dayActionMode == WorkoutDayActionMode.PAST_LOG_MISSED
  // First incomplete lift = the current exercise on Today; future planned days don't glow as active
  val firstIncompleteIndex = if (dayActionMode != WorkoutDayActionMode.TODAY_READY) {
    -1
  } else {
    localExercises.indexOfFirst { !it.exercise.isCompleted }
  }
  val ringProgress = remember(isActiveDateCompleted, completedWorkingSets, totalWorkingSets, completedExercises, totalExercises) {
    when {
      isActiveDateCompleted -> 1f
      totalWorkingSets > 0 -> (completedWorkingSets.toFloat() / totalWorkingSets.toFloat()).coerceIn(0f, 1f)
      totalExercises > 0 -> (completedExercises.toFloat() / totalExercises.toFloat()).coerceIn(0f, 1f)
      else -> 0f
    }
  }

  val showTodayPill = activeDate != uiState.todayDate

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
  ) { innerPadding ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      // =========================================================================
      // LAYER 1: SINGLE FULL-SCREEN LAZYCOLUMN (Fixed Top Padding -> ZERO JITTER!)
      // =========================================================================
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          start = 18.dp,
          end = 18.dp,
          top = topChromeHeightDp + 22.dp,
          bottom = 128.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // ITEM 0: HERO ACTIVITY RING + RESERVED START-BUTTON SLOT + METRICS + PROGRESS BARS
        item(key = "ring_hero_$activeDateIso", contentType = "ring_hero") {
          WorkoutRingHeroSection(
            splitTitle = when {
              isSkippedRest -> "Skipped · Rest Day"
              isEffectiveRest -> day?.customLabel?.ifBlank { "Active Recovery" } ?: "Rest Day"
              else -> day?.customLabel?.ifBlank { "$calendarDayName Workout" } ?: calendarDayName
            },
            daySubtitle = when {
              isSkippedRest -> "Shifted +1 day · Tap below to train instead"
              isEffectiveRest -> "Sleep · Protein · 10k steps"
              isActiveDateCompleted -> "All $totalExercises exercises completed"
              totalExercises > 0 -> "$completedExercises of $totalExercises exercises · $completedWorkingSets / $totalWorkingSets sets"
              else -> "No exercises planned yet"
            },
            ringProgress = ringProgress,
            completedSets = completedWorkingSets,
            totalSets = totalWorkingSets,
            completedExercises = completedExercises,
            totalExercises = totalExercises,
            volumeLabel = if (dayVolumeKg > 0.0) {
              WorkoutLogic.formatWeightWithUnit(dayVolumeKg, uiState.weightUnit)
            } else {
              "0 ${uiState.weightUnit.label}"
            },
            streakDays = uiState.currentStreakDays,
            exercises = if (isEffectiveRest) emptyList() else localExercises,
            dayActionMode = dayActionMode,
            showLiveMorphDock = showLiveMorphDock,
            onHeroSlotMeasured = { offsetY -> heroSlotOffsetInsideItem0Px = offsetY },
            onTrainRestDay = { onMakeRestDayWorkout(activeDate) },
            onViewSummary = onViewSummary,
            onScrollToExercises = {
              scope.launch {
                listState.animateScrollToItem(index = 1, scrollOffset = 0)
              }
            },
          )
        }

        // ITEM 1: INLINE SECTION HEADING (smoothly shrinks & fades only when live morph dock is active)
        item(key = activeHeaderItemKey, contentType = "workout_header") {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val sectionTitle = when (dayActionMode) {
              WorkoutDayActionMode.REST -> "Recovery Plan"
              WorkoutDayActionMode.TODAY_READY -> "Active Workout"
              WorkoutDayActionMode.TODAY_COMPLETED,
              WorkoutDayActionMode.PAST_COMPLETED -> "Completed Workout"
              WorkoutDayActionMode.PAST_LOG_MISSED -> "Past Workout"
              WorkoutDayActionMode.FUTURE_PLANNED -> "Planned Workout"
            }
            Text(
              text = sectionTitle,
              style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = (-0.5).sp,
              ),
              color = colors.inkPrimary,
              modifier = Modifier
                .padding(top = 10.dp, bottom = 2.dp)
                .graphicsLayer {
                  if (showLiveMorphDock) {
                    alpha = 1f - activeTabProgress
                    val s = lerp(1f, 0.72f, activeTabProgress)
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0f, 0.5f)
                  }
                },
            )

            if ((isPastDate || isFutureDate) && !isEffectiveRest) {
              val bannerText = when {
                isFutureDate -> "Upcoming ($activeDateShort) · Plan routine now · Checkmarks unlock on this day"
                activeScope == CalendarDateScope.PAST_WEEK -> "Past week ($activeDateShort) · Log or edit sets independently"
                else -> "Past day ($activeDateShort) · Backfill or edit sets anytime"
              }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .cardElevation(shape = RoundedCornerShape(14.dp), elevation = 4.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(colors.surfaceCard)
                  .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
                  .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = IronIcons.Calendar,
                  contentDescription = null,
                  tint = colors.accent,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = bannerText,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.inkSecondary,
                )
              }
            }
          }
        }

        // EXERCISES LIST / REST DAY / EMPTY STATE
        when {
          isEffectiveRest -> {
            item(key = "rest_state_$activeDateIso", contentType = "rest_state") {
              val trainInteractionSource = remember { MutableInteractionSource() }
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .cardElevation(shape = RoundedCornerShape(24.dp))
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
                    .background(colors.accentSoft),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = IronIcons.MoonRest,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(28.dp),
                  )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                  text = if (isSkippedRest) "Workout shifted to tomorrow" else "Rest & Recovery Day",
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                  color = colors.inkPrimary,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = if (isSkippedRest) {
                    "Only $activeDateShort was marked as rest. All following workouts shifted forward by 1 day."
                  } else {
                    "Aim for 7,000–10,000 light steps, 130–160g daily protein, 5g creatine, and 7.5–9h sleep."
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = colors.inkSecondary,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .pressScale(trainInteractionSource, pressedScale = 0.98f)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .clickable(interactionSource = trainInteractionSource, indication = null) {
                      onMakeRestDayWorkout(activeDate)
                    },
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = IronIcons.Dumbbell,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = if (isSkippedRest) "Undo skip & train today" else "Make this a workout day",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.onAccent,
                  )
                }
              }
            }
          }

          localExercises.isEmpty() && day != null -> {
            item(key = "empty_state_${day.id}", contentType = "empty_state") {
              val addInteractionSource = remember { MutableInteractionSource() }
              val sampleInteractionSource = remember { MutableInteractionSource() }
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .cardElevation(shape = RoundedCornerShape(24.dp))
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
                    .background(colors.accentSoft),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = IronIcons.Dumbbell,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(28.dp),
                  )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                  text = "No exercises for $calendarDayName",
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                  color = colors.inkPrimary,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "Add exercises with sets, reps, rest timers, form photos, and tutorial links.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = colors.inkSecondary,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .pressScale(addInteractionSource, pressedScale = 0.98f)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .clickable(interactionSource = addInteractionSource, indication = null) {
                      onAddExercise(day.id, displayDayLabel, activeDateIso)
                    },
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "Add Exercise",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.onAccent,
                  )
                }
                if (!uiState.hasAnyExercisesInWeek) {
                  Spacer(modifier = Modifier.height(12.dp))
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(50.dp)
                      .pressScale(sampleInteractionSource, pressedScale = 0.98f)
                      .spatialGlassPill(shape = CircleShape)
                      .clickable(interactionSource = sampleInteractionSource, indication = null) {
                        onLoadSampleSplit()
                      },
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "Load 6-Day Hypertrophy Split",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = colors.inkPrimary,
                    )
                  }
                }
              }
            }
          }

          day != null -> {
            itemsIndexed(
              items = localExercises,
              key = { _, item -> "${activeDateIso}_${item.exercise.id}" },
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
                sessionKey = activeDateIso,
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
                onDeleteExercise = { deleteConfirmExercise = exerciseItem },
                onLongPressExercise = { holdActionExercise = exerciseItem },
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
                completionLocked = isFutureDate,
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

            // Single clean bottom "Add Exercise" pill
            item(key = "add_footer_${day.id}", contentType = "footer") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(top = 6.dp)
                  .height(54.dp)
                  .pressScale(addExerciseInteractionSource, pressedScale = 0.98f)
                  .spatialGlassPill(shape = CircleShape)
                  .clickable(interactionSource = addExerciseInteractionSource, indication = null) {
                    onAddExercise(day.id, displayDayLabel, activeDateIso)
                  },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = IronIcons.Plus,
                  contentDescription = null,
                  tint = colors.accent,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Add Exercise",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = colors.inkPrimary,
                )
              }
            }
          }
        }
      }

      // =========================================================================
      // LAYER 2: DOCK BACKDROP SCRIM (Smooth fade-in directly beneath fixed 7-day strip)
      // Only active for Today's live workout dock (hidden on Rest, Completed, Past & Future days)
      // =========================================================================
      if (showLiveMorphDock) {
        val backdropHeightDp = when {
          liveSession.isActive && activeTabProgress > 0.1f -> 114.dp
          liveSession.isActive -> 76.dp
          activeTabProgress > 0.1f -> 130.dp
          else -> 92.dp
        }
        val scrimColor = colors.sheetSurface
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = topChromeHeightDp)
            .height(backdropHeightDp)
            .graphicsLayer { alpha = dockBackdropAlpha }
            .background(
              Brush.verticalGradient(
                0.0f to scrimColor.copy(alpha = 0.99f),
                0.82f to scrimColor.copy(alpha = 0.96f),
                1.0f to scrimColor.copy(alpha = 0f),
              ),
            ),
        ) {
          HorizontalDivider(color = colors.divider, thickness = 1.dp)
        }
      }

      // =========================================================================
      // LAYER 3: FIXED TOP CHROME (Date + Calendar/Options + 7-Day Mini Rings)
      // Constant height — NEVER pushes or shifts the LazyColumn!
      // =========================================================================
      val topChromeBg by animateColorAsState(
        targetValue = if (showBackToTop) colors.sheetSurface.copy(alpha = 0.97f) else colors.canvas,
        animationSpec = IronMotion.standardTween(),
        label = "topChromeBg",
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .onSizeChanged { sz ->
            if (sz.height > 0) topChromeHeightPx = sz.height
          }
          .background(topChromeBg)
          .statusBarsPadding()
          .padding(top = 10.dp, bottom = 10.dp),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AnimatedVisibility(
            visible = showBackToTop,
            enter = fadeIn(IronMotion.standardTween()) + expandHorizontally(IronMotion.standardTween()),
            exit = fadeOut(IronMotion.fastTween()) + shrinkHorizontally(IronMotion.standardTween()),
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .pressScale(backToTopInteractionSource, pressedScale = 0.9f)
                .spatialGlassPill(shape = CircleShape)
                .clickable(interactionSource = backToTopInteractionSource, indication = null) {
                  scope.launch { listState.animateScrollToItem(0, 0) }
                },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = IronIcons.ChevronLeft,
                contentDescription = "Back to ring overview",
                tint = colors.inkPrimary,
                modifier = Modifier.size(19.dp),
              )
            }
          }

          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = headerDateTitle,
                style = MaterialTheme.typography.headlineMedium.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 22.sp,
                  letterSpacing = (-0.5).sp,
                ),
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (uiState.isDeloadWeek) {
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.warningSoft)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                  Text(
                    text = "Deload",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.warning,
                  )
                }
              }
            }
          }

          if (showTodayPill) {
            Row(
              modifier = Modifier
                .height(40.dp)
                .pressScale(todayPillInteractionSource, pressedScale = 0.94f)
                .spatialGlassPill(shape = CircleShape)
                .clickable(interactionSource = todayPillInteractionSource, indication = null) {
                  haptic.tick()
                  onJumpToToday()
                }
                .padding(horizontal = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(colors.accent),
              )
              Text(
                text = if (liveSession.isActive && liveSession.dateIso == uiState.todayDate.toString()) {
                  WorkoutSessionController.formatElapsed(liveSession.elapsedSeconds)
                } else {
                  "Today"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.inkPrimary,
              )
            }
          }

          Row(
            modifier = Modifier
              .height(44.dp)
              .spatialGlassPill(shape = CircleShape)
              .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .pressScale(calendarInteractionSource, pressedScale = 0.88f)
                .clip(CircleShape)
                .clickable(interactionSource = calendarInteractionSource, indication = null) {
                  showCalendarSheet = true
                },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = IronIcons.Calendar,
                contentDescription = "Open ring calendar",
                tint = colors.inkPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
            Box(
              modifier = Modifier
                .width(1.dp)
                .height(18.dp)
                .background(colors.divider),
            )
            Box(
              modifier = Modifier
                .size(38.dp)
                .pressScale(dayOptionsInteractionSource, pressedScale = 0.88f)
                .clip(CircleShape)
                .clickable(interactionSource = dayOptionsInteractionSource, indication = null) {
                  if (selectedDay != null) showDayOptions = true
                },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = IronIcons.MoreVert,
                contentDescription = "Day options",
                tint = colors.inkPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 7-Day Mini-Ring Strip (M T W T F S S)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(width = 32.dp, height = 48.dp)
              .clip(CircleShape)
              .clickable {
                haptic.tick()
                onPreviousWeek()
              },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = IronIcons.ChevronLeft,
              contentDescription = "Previous week",
              tint = colors.inkMuted,
              modifier = Modifier.size(16.dp),
            )
          }

          uiState.days.forEachIndexed { idx, dayItem ->
            val stripDate = uiState.displayedWeekDates.getOrElse(idx) { uiState.todayDate }
            val stripDisplay = uiState.resolveDisplayDayForDate(stripDate)
            val isSelected = idx == uiState.selectedDayIndex
            val isTodayCell = stripDate == uiState.todayDate
            val stripProgress = computeDayProgress(uiState, stripDate, stripDisplay)
            val letter = dayItem.day.shortName.first().toString()

            Column(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  if (!isSelected) haptic.tick()
                  onSelectDay(idx)
                }
                .padding(vertical = 4.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) colors.accent else Color.Transparent),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = letter,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontWeight = if (isSelected || isTodayCell) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = when {
                    isSelected -> colors.onAccent
                    isTodayCell -> colors.accent
                    else -> colors.inkSecondary
                  },
                )
              }

              Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center,
              ) {
                ActivityRingCanvas(
                  progress = stripProgress,
                  strokeWidth = 5.dp,
                  animate = false,
                  modifier = Modifier.size(30.dp),
                )
                if (stripDisplay?.plan?.isEffectiveRest == true) {
                  Box(
                    modifier = Modifier
                      .size(4.dp)
                      .clip(CircleShape)
                      .background(colors.inkMuted.copy(alpha = 0.6f)),
                  )
                }
              }
            }
          }

          Box(
            modifier = Modifier
              .size(width = 32.dp, height = 48.dp)
              .clip(CircleShape)
              .clickable {
                haptic.tick()
                onNextWeek()
              },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = IronIcons.ChevronRight,
              contentDescription = "Next week",
              tint = colors.inkMuted,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      // =========================================================================
      // LAYER 4: OPTION A — SINGLE CONTINUOUS 1:1 GPU-INTERPOLATED START WORKOUT / TIMER OVERLAY
      // Only active for Today's live workout (Rest, Completed, Past & Future use static hero CTAs)
      // =========================================================================
      if (showLiveMorphDock) {
        OptionAContinuousMorphDock(
          session = liveSession,
          morphProgress = morphProgress,
          onStart = {
            haptic.confirm()
            onStartLiveSession()
            // Smoothly scroll straight down to the first exercise so "Active Workout" tab fits cleanly above it!
            if (listState.firstVisibleItemIndex < 2) {
              scope.launch {
                listState.animateScrollToItem(
                  index = 2,
                  scrollOffset = -exerciseLandingOffsetPx,
                )
              }
            }
          },
          onTogglePause = onTogglePauseLiveSession,
          onFinish = onFinishLiveSession,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .graphicsLayer {
              translationY = morphDockY
            },
        )

        // =========================================================================
        // LAYER 5: SHRUNK "ACTIVE WORKOUT" SMALL TAB BELOW THE TIMER (fits cleanly 12dp above exercises!)
        // =========================================================================
        if (activeTabProgress > 0.01f) {
          val tabRestY = dockTargetY + dockContentHeightPx + with(density) { 6.dp.toPx() }
          val tabOffsetY = with(density) { lerp(12.dp.toPx(), 0f, activeTabProgress) }
          Box(
            modifier = Modifier
              .padding(horizontal = 18.dp)
              .graphicsLayer {
                translationY = tabRestY + tabOffsetY
                alpha = activeTabProgress
                val s = lerp(0.88f, 1f, activeTabProgress)
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0.5f)
              },
          ) {
            Box(
              modifier = Modifier
                .spatialGlassPill(shape = CircleShape)
                .padding(horizontal = 13.dp, vertical = 6.dp),
            ) {
              Text(
                text = "ACTIVE WORKOUT",
                style = IronSetTextStyles.Eyebrow,
                color = colors.inkSecondary,
              )
            }
          }
        }
      }

      // Isolated Rest Timer Host positioned cleanly above the floating 3-tab pill navbar
      UnifiedRestTimerOverlay(
        restTimerFlow = restTimerFlow,
        onAdjustSeconds = onAdjustRestTimer,
        onTogglePause = onTogglePauseRestTimer,
        onSkip = onSkipRestTimer,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = 84.dp),
      )
    }
  }

  // Ring Calendar Modal Sheet
  if (showCalendarSheet) {
    RingCalendarSheet(
      today = uiState.todayDate,
      selectedDate = activeDate,
      loggedDatesIso = uiState.loggedDatesIso,
      dateProgressResolver = { date ->
        val display = uiState.resolveDisplayDayForDate(date)
        computeDayProgress(uiState, date, display)
      },
      onSelectDate = { date -> onOpenCalendarDate(date) },
      onDismiss = { showCalendarSheet = false },
    )
  }

  // Day Options Sheet
  if (showDayOptions && selectedDay != null && day != null) {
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

  // Hold-on-Exercise Action Sheet: Modify / Change Exercise / Delete
  holdActionExercise?.let { target ->
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { holdActionExercise = null },
      modifier = Modifier.sheetElevation(),
      sheetState = sheetState,
      containerColor = colors.sheetSurface,
      contentColor = colors.inkPrimary,
      dragHandle = {
        Box(
          modifier = Modifier
            .padding(vertical = 12.dp)
            .width(36.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(colors.borderStrong),
        )
      },
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
          Text(
            text = target.exercise.name,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
          )
          Text(
            text = "${target.exercise.muscleGroup} · ${target.exercise.targetSets} sets",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
          )
        }

        HoldActionRow(
          icon = IronIcons.Edit,
          title = "Modify exercise",
          subtitle = "Edit sets, reps, rest, image or tutorial link",
          tint = colors.inkPrimary,
          onClick = {
            holdActionExercise = null
            if (day != null) {
              onEditExercise(day.id, displayDayLabel, target.exercise.id, activeDateIso)
            }
          },
        )

        HoldActionRow(
          icon = IronIcons.Swap,
          title = "Change exercise",
          subtitle = if (!target.exercise.altName.isNullOrBlank()) {
            "Swap with ${target.exercise.altName} or pick another lift"
          } else {
            "Replace with another movement from the library"
          },
          tint = colors.accent,
          onClick = {
            holdActionExercise = null
            replaceTargetExercise = target
          },
        )

        HoldActionRow(
          icon = IronIcons.Trash,
          title = "Delete exercise",
          subtitle = "Remove this exercise from $calendarDayName",
          tint = colors.danger,
          isDanger = true,
          onClick = {
            holdActionExercise = null
            deleteConfirmExercise = target
          },
        )
      }
    }
  }

  // Change Exercise Replacement Picker
  replaceTargetExercise?.let { target ->
    ExerciseLibrarySheet(
      title = "Replace ${target.exercise.name}",
      actionLabel = "Use",
      onSelect = { chosen ->
        onReplaceExercise(target.exercise.id, chosen)
        replaceTargetExercise = null
      },
      onDismiss = { replaceTargetExercise = null },
    )
  }

  // Delete Confirmation Dialog
  deleteConfirmExercise?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteConfirmExercise = null },
      containerColor = colors.sheetSurface,
      titleContentColor = colors.inkPrimary,
      textContentColor = colors.inkSecondary,
      title = { Text("Delete Exercise?", fontWeight = FontWeight.Bold) },
      text = { Text("Remove \"${target.exercise.name}\" from $calendarDayName?") },
      confirmButton = {
        TextButton(
          onClick = {
            val id = target.exercise.id
            deleteConfirmExercise = null
            onDeleteExercise(id)
          },
        ) {
          Text("Delete", color = colors.danger, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteConfirmExercise = null }) {
          Text("Cancel", color = colors.inkSecondary)
        }
      },
    )
  }
}

/**
 * Option A: Single Continuous 1:1 GPU-Interpolated Start Workout / Runner+Timer Element.
 * - Idle at top (morphProgress = 0): Full-width frosted "Start Workout" pill (no dot!).
 * - Scrolling up (morphProgress 0 -> 1): Pill background smoothly dissolves, "Start Workout" glides
 *   continuously from center to top-left, while the Runner logo (left) & Timer 00:00 (right) rise up
 *   smoothly together from below!
 * - Active (session.isActive): "Start Workout" disappears cleanly -> Runner logo (left) + live ticking
 *   Timer + Pause + circular ✓ Tick Finish button (right)!
 */
@Composable
private fun OptionAContinuousMorphDock(
  session: LiveWorkoutSessionState,
  morphProgress: Float,
  onStart: () -> Unit,
  onTogglePause: () -> Unit,
  onFinish: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val pauseInteractionSource = remember { MutableInteractionSource() }
  val finishInteractionSource = remember { MutableInteractionSource() }

  var rowWidthPx by remember { mutableIntStateOf(0) }
  var labelWidthPx by remember { mutableIntStateOf(0) }

  // Pill shell smoothly dissolves into sleek docked area as morphProgress -> 1f
  val pillAlpha = if (session.isActive) (1f - morphProgress).coerceIn(0f, 1f) else (1f - morphProgress).coerceIn(0f, 1f)
  val pillRadius = lerp(26f, 0f, morphProgress).dp
  val shellShape = RoundedCornerShape(pillRadius)
  val borderColor = if (session.isActive) {
    colors.accent.copy(alpha = 0.7f * pillAlpha)
  } else {
    colors.glassRimBright.copy(alpha = 0.55f * pillAlpha)
  }
  val fillColor = colors.surfaceElevated.copy(alpha = 0.92f * pillAlpha)

  Column(
    modifier = modifier
      .clip(shellShape)
      .background(fillColor, shellShape)
      .border(width = 1.dp, color = borderColor, shape = shellShape)
      .then(
        if (!session.isActive) {
          Modifier.clickable { onStart() }
        } else {
          Modifier
        },
      )
      .padding(
        horizontal = lerp(16f, 2f, morphProgress).dp,
        vertical = if (session.isActive) 8.dp else lerp(14f, 4f, morphProgress).dp,
      ),
  ) {
    // 1. "Start Workout" label: glides smoothly from center to top-left on scroll; disappears cleanly on Start!
    AnimatedVisibility(
      visible = !session.isActive,
      enter = fadeIn(IronMotion.standardTween()) + expandVertically(IronMotion.standardTween()),
      exit = fadeOut(IronMotion.fastTween()) + shrinkVertically(IronMotion.standardTween()),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(24.dp)
          .onSizeChanged { rowWidthPx = it.width },
        contentAlignment = Alignment.Center,
      ) {
        val leftShiftPx = if (rowWidthPx > 0 && labelWidthPx > 0) {
          -((rowWidthPx - labelWidthPx) / 2f)
        } else {
          0f
        }
        Text(
          text = "Start Workout",
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            letterSpacing = (-0.2).sp,
          ),
          color = colors.inkPrimary,
          maxLines = 1,
          modifier = Modifier
            .onSizeChanged { labelWidthPx = it.width }
            .graphicsLayer {
              translationX = leftShiftPx * morphProgress
              val s = lerp(1f, 0.88f, morphProgress)
              scaleX = s
              scaleY = s
              transformOrigin = TransformOrigin(0f, 0.5f)
            },
        )
      }
    }

    // 2. Runner Logo (left) & Timer + Pause + ✓ Tick Finish (right) rising smoothly together from below!
    val rowAppear = if (session.isActive) 1f else morphProgress
    // Active row is 44dp so pause/finish hit proper touch targets; dock total = 44 + 8 + 8 = 60dp
    val rowHeightDp = if (session.isActive) 44.dp else (40f * rowAppear).dp
    val risePx = with(density) { lerp(18.dp.toPx(), 0f, rowAppear) }

    if (rowAppear > 0.01f) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = if (session.isActive) 0.dp else (8f * rowAppear).dp)
          .height(rowHeightDp)
          .graphicsLayer {
            alpha = rowAppear
            translationY = risePx
          },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        // Left: Workout Runner Logo
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (session.isActive) colors.accent else colors.inkPrimary)
            .clickable {
              if (session.isActive) {
                haptic.tick()
                onTogglePause()
              } else {
                onStart()
              }
            },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = IronIcons.WorkoutRunner,
            contentDescription = if (session.isActive) "Active workout" else "Start workout",
            tint = if (session.isActive) colors.onAccent else colors.canvas,
            modifier = Modifier.size(23.dp),
          )
        }

        // Right: Timer + Pause + ✓ Tick Finish button
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = if (session.isActive) {
              WorkoutSessionController.formatElapsed(session.elapsedSeconds)
            } else {
              "00:00"
            },
            style = IronSetTextStyles.TabularTimer.copy(
              fontSize = 22.sp,
              fontWeight = FontWeight.Bold,
            ),
            color = when {
              session.isActive && session.isPaused -> colors.inkSecondary
              session.isActive -> colors.inkPrimary
              else -> colors.inkSecondary
            },
          )

          AnimatedVisibility(
            visible = session.isActive,
            enter = fadeIn(IronMotion.standardTween()) + expandHorizontally(IronMotion.standardTween()),
            exit = fadeOut(IronMotion.fastTween()) + shrinkHorizontally(IronMotion.fastTween()),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .pressScale(pauseInteractionSource, pressedScale = 0.9f)
                  .clip(CircleShape)
                  .background(colors.surfaceCard)
                  .border(1.dp, colors.borderSubtle, CircleShape)
                  .clickable(interactionSource = pauseInteractionSource, indication = null) {
                    haptic.tick()
                    onTogglePause()
                  },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = if (session.isPaused) IronIcons.Play else IronIcons.Pause,
                  contentDescription = if (session.isPaused) "Resume workout" else "Pause workout",
                  tint = colors.inkPrimary,
                  modifier = Modifier.size(14.dp),
                )
              }

              // Circular ✓ Tick button (replaces "Finish" text) — always reachable while logging
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .pressScale(finishInteractionSource, pressedScale = 0.9f)
                  .clip(CircleShape)
                  .background(colors.accent)
                  .clickable(interactionSource = finishInteractionSource, indication = null) {
                    haptic.confirm()
                    onFinish()
                  },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = IronIcons.Check,
                  contentDescription = "Finish workout",
                  tint = colors.onAccent,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HoldActionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  tint: Color,
  isDanger: Boolean = false,
  onClick: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(if (isDanger) colors.dangerSoft else colors.surfaceCard)
      .border(
        width = 1.dp,
        color = if (isDanger) colors.danger.copy(alpha = 0.3f) else colors.borderSubtle,
        shape = RoundedCornerShape(16.dp),
      )
      .clickable { onClick() }
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(CircleShape)
        .background(if (isDanger) colors.danger.copy(alpha = 0.16f) else colors.surfaceElevated),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(18.dp),
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = if (isDanger) colors.danger else colors.inkPrimary,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun WorkoutRingHeroSection(
  splitTitle: String,
  daySubtitle: String,
  ringProgress: Float,
  completedSets: Int,
  totalSets: Int,
  completedExercises: Int,
  totalExercises: Int,
  volumeLabel: String,
  streakDays: Int,
  exercises: List<ExerciseWithSets>,
  dayActionMode: WorkoutDayActionMode,
  showLiveMorphDock: Boolean,
  onHeroSlotMeasured: (Float) -> Unit,
  onTrainRestDay: () -> Unit,
  onViewSummary: () -> Unit,
  onScrollToExercises: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val isEffectiveRest = dayActionMode == WorkoutDayActionMode.REST
  val heroActionInteractionSource = remember { MutableInteractionSource() }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    // 1. Centered Hero Ring + Reserved Slot for the Continuous Morphing Start Workout Overlay
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = splitTitle,
        style = MaterialTheme.typography.displaySmall.copy(
          fontWeight = FontWeight.Bold,
          fontSize = 30.sp,
          lineHeight = 34.sp,
          letterSpacing = (-0.6).sp,
        ),
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = daySubtitle,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.inkSecondary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(28.dp))

      // Luminous Apple Fitness–style Activity Ring
      Box(
        modifier = Modifier.size(252.dp),
        contentAlignment = Alignment.Center,
      ) {
        ActivityRingCanvas(
          progress = ringProgress,
          strokeWidth = 30.dp,
          showGlow = true,
          modifier = Modifier.fillMaxSize(),
        )
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = if (isEffectiveRest) "REST" else "${(ringProgress * 100).toInt()}%",
            style = IronSetTextStyles.TabularTimer.copy(
              fontSize = 50.sp,
              lineHeight = 54.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = (-1).sp,
            ),
            color = if (ringProgress > 0f) colors.inkPrimary else colors.inkSecondary,
          )
          Text(
            text = when {
              isEffectiveRest -> "RECOVERY"
              totalSets > 0 -> "$completedSets / $totalSets SETS"
              else -> "0 SETS"
            },
            style = IronSetTextStyles.Eyebrow.copy(fontSize = 12.sp),
            color = colors.accent,
          )
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      // Exact slot where OptionAContinuousMorphDock rests on Today, or contextual 4-state pill on Completed/Past/Future/Rest
      if (showLiveMorphDock) {
        Spacer(
          modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .onGloballyPositioned { coords ->
              onHeroSlotMeasured(coords.positionInParent().y)
            },
        )
      } else {
        val isCompletedAction = dayActionMode == WorkoutDayActionMode.TODAY_COMPLETED ||
          dayActionMode == WorkoutDayActionMode.PAST_COMPLETED
        val pillLabel = when (dayActionMode) {
          WorkoutDayActionMode.REST -> "Train Today"
          WorkoutDayActionMode.TODAY_COMPLETED -> "Workout Complete · View Summary"
          WorkoutDayActionMode.PAST_COMPLETED -> "Completed · View Summary"
          WorkoutDayActionMode.PAST_LOG_MISSED -> "Log Past Workout"
          WorkoutDayActionMode.FUTURE_PLANNED -> "Upcoming · Plan Routine"
          WorkoutDayActionMode.TODAY_READY -> "Start Workout"
        }
        val pillIcon = when (dayActionMode) {
          WorkoutDayActionMode.REST -> IronIcons.Dumbbell
          WorkoutDayActionMode.TODAY_COMPLETED,
          WorkoutDayActionMode.PAST_COMPLETED -> IronIcons.Check
          WorkoutDayActionMode.PAST_LOG_MISSED -> IronIcons.Edit
          WorkoutDayActionMode.FUTURE_PLANNED -> IronIcons.Calendar
          WorkoutDayActionMode.TODAY_READY -> IronIcons.WorkoutRunner
        }
        val iconTint = if (isCompletedAction) colors.success else colors.accent

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressScale(heroActionInteractionSource, pressedScale = 0.98f)
            .then(
              if (isCompletedAction) {
                Modifier
                  .clip(CircleShape)
                  .background(colors.successSoft)
                  .border(1.dp, colors.success.copy(alpha = 0.45f), CircleShape)
              } else {
                Modifier.spatialGlassPill(shape = CircleShape)
              },
            )
            .clickable(interactionSource = heroActionInteractionSource, indication = null) {
              haptic.tick()
              when (dayActionMode) {
                WorkoutDayActionMode.REST -> onTrainRestDay()
                WorkoutDayActionMode.TODAY_COMPLETED,
                WorkoutDayActionMode.PAST_COMPLETED -> onViewSummary()
                WorkoutDayActionMode.PAST_LOG_MISSED,
                WorkoutDayActionMode.FUTURE_PLANNED,
                WorkoutDayActionMode.TODAY_READY -> onScrollToExercises()
              }
            }
            .padding(horizontal = 18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = pillIcon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = pillLabel,
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
            ),
            color = if (isCompletedAction) colors.success else colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // 2. Clean Borderless Metrics Readout — eyebrow labels over hero numerals
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
      HorizontalDivider(color = colors.divider, thickness = 1.dp)

      Row(modifier = Modifier.fillMaxWidth()) {
        MetricColumn(
          label = "Sets Completed",
          value = "$completedSets",
          suffix = if (totalSets > 0) "/$totalSets" else "",
          valueColor = colors.accent,
          modifier = Modifier.weight(1f),
        )
        MetricColumn(
          label = "Exercises",
          value = "$completedExercises",
          suffix = if (totalExercises > 0) "/$totalExercises" else "",
          valueColor = colors.inkPrimary,
          modifier = Modifier.weight(1f),
        )
      }

      Row(modifier = Modifier.fillMaxWidth()) {
        MetricColumn(
          label = "Session Volume",
          value = volumeLabel,
          suffix = "",
          valueColor = colors.inkPrimary,
          modifier = Modifier.weight(1f),
        )
        MetricColumn(
          label = "Streak",
          value = "${streakDays}d",
          suffix = if (streakDays > 0) " active" else "",
          valueColor = if (streakDays > 0) colors.accent else colors.inkSecondary,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 3. Per-Exercise Vertical Set-Completion Bar Chart
    if (!isEffectiveRest && exercises.isNotEmpty()) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "EXERCISE PROGRESS",
            style = IronSetTextStyles.Eyebrow,
            color = colors.inkSecondary,
          )
          Text(
            text = "${exercises.size} lifts · Scroll for checklist ↓",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted,
          )
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(76.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          exercises.forEachIndexed { idx, ex ->
            val target = ex.workingSets.size.coerceAtLeast(ex.exercise.targetSets).coerceAtLeast(1)
            val done = if (ex.exercise.isCompleted) target else ex.workingSets.count { it.isCompleted }
            val frac = (done.toFloat() / target.toFloat()).coerceIn(0f, 1f)

            Column(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Bottom,
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(colors.ringTrack),
                contentAlignment = Alignment.BottomCenter,
              ) {
                if (frac > 0f) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .fillMaxHeight(frac.coerceAtLeast(0.14f))
                      .clip(RoundedCornerShape(8.dp))
                      .background(colors.accent),
                  )
                }
              }
              Spacer(modifier = Modifier.height(5.dp))
              Text(
                text = "${idx + 1}",
                style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp),
                color = if (frac >= 1f) colors.accent else colors.inkMuted,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetricColumn(
  label: String,
  value: String,
  suffix: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = label.uppercase(),
      style = IronSetTextStyles.Eyebrow,
      color = colors.inkSecondary,
    )
    Row(verticalAlignment = Alignment.Bottom) {
      Text(
        text = value,
        style = IronSetTextStyles.MetricValue,
        color = valueColor,
      )
      if (suffix.isNotEmpty()) {
        Text(
          text = suffix,
          style = IronSetTextStyles.TabularSmall.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
          ),
          color = colors.inkMuted,
          modifier = Modifier.padding(bottom = 4.dp, start = 2.dp),
        )
      }
    }
  }
}

@Composable
private fun UnifiedRestTimerOverlay(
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

private fun computeDayProgress(
  uiState: WorkoutHomeUiState,
  date: LocalDate,
  display: ResolvedDisplayDay?,
): Float {
  if (display == null) return 0f
  if (display.plan.isEffectiveRest) return 0f
  if (uiState.isDateCompletedForDisplay(display) || date.toString() in uiState.loggedDatesIso) return 1f
  val exercises = display.dayWithExercises.exercises
  if (exercises.isEmpty()) return 0f
  val totalSets = exercises.sumOf { ex -> ex.workingSets.size.coerceAtLeast(ex.exercise.targetSets) }
  if (totalSets <= 0) {
    return (exercises.count { it.exercise.isCompleted }.toFloat() / exercises.size.toFloat()).coerceIn(0f, 1f)
  }
  val doneSets = exercises.sumOf { ex ->
    if (ex.exercise.isCompleted) {
      ex.workingSets.size.coerceAtLeast(ex.exercise.targetSets)
    } else {
      ex.workingSets.count { it.isCompleted }
    }
  }
  return (doneSets.toFloat() / totalSets.toFloat()).coerceIn(0f, 1f)
}

private fun openTutorialUrlSafe(context: Context, rawUrl: String) {
  try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)))
  } catch (_: Exception) {
    Toast.makeText(context, "Could not open tutorial link", Toast.LENGTH_SHORT).show()
  }
}
