package com.ironset.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.ui.auth.AuthScreen
import com.ironset.app.ui.auth.AuthViewModel
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.liquidGlassNavBar
import com.ironset.app.ui.editor.ExerciseEditorScreen
import com.ironset.app.ui.editor.ExerciseEditorViewModel
import com.ironset.app.ui.home.UnifiedWorkoutScreen
import com.ironset.app.ui.home.WorkoutHomeViewModel
import com.ironset.app.ui.library.LibraryTabScreen
import com.ironset.app.ui.profile.EditProfileScreen
import com.ironset.app.ui.profile.ProfileHubScreen
import com.ironset.app.ui.profile.ProgramsScreen
import com.ironset.app.ui.profile.SettingsScreen
import com.ironset.app.ui.progress.ProgressScreen
import com.ironset.app.ui.progress.ProgressSectionFilter
import com.ironset.app.ui.progress.ProgressViewModel
import com.ironset.app.ui.theme.IronSetTheme
import com.ironset.app.ui.theme.IronSetThemeTokens

private enum class MainTab(val label: String) {
  WORKOUT("Workout"),
  LIBRARY("Library"),
  PROFILE("Profile"),
}

private sealed interface AppRoute {
  data object MainTabs : AppRoute
  data class ExerciseEditor(
    val dayId: Long,
    val dayLabel: String,
    val exerciseId: Long? = null,
    val targetDateIso: String? = null,
  ) : AppRoute
  data object EditProfile : AppRoute
  data object Settings : AppRoute
  data object Programs : AppRoute
  data class ProgressSection(val filter: ProgressSectionFilter) : AppRoute
}

@Composable
fun IronSetApp(
  app: IronSetApplication,
  deepLink: LaunchDeepLink = LaunchDeepLink(),
  onDeepLinkConsumed: () -> Unit = {},
) {
  val activeUserIdState by app.authRepository.activeUserId.collectAsStateWithLifecycle(initialValue = -1L)
  val themeMode by app.sessionManager.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.DARK)
  val weightUnit by app.sessionManager.weightUnit.collectAsStateWithLifecycle(initialValue = WeightUnit.KG)

  IronSetTheme(themeMode = themeMode) {
    val colors = IronSetThemeTokens.colors

    if (activeUserIdState == -1L) {
      Box(modifier = Modifier.fillMaxSize().background(colors.canvas))
      return@IronSetTheme
    }

    Crossfade(
      targetState = activeUserIdState,
      label = "sessionRoot",
    ) { userId ->
      if (userId == null) {
        val authViewModel: AuthViewModel = viewModel(
          key = "auth_vm",
          factory = AuthViewModel.Factory(app.authRepository),
        )
        AuthScreen(viewModel = authViewModel)
      } else {
        var selectedTab by remember(userId) { mutableStateOf(MainTab.WORKOUT) }
        var currentRoute by remember(userId) { mutableStateOf<AppRoute>(AppRoute.MainTabs) }
        var scrollToWorkoutToken by remember(userId) { mutableIntStateOf(0) }

        val homeViewModel: WorkoutHomeViewModel = viewModel(
          key = "home_vm_$userId",
          factory = WorkoutHomeViewModel.Factory(
            appContext = app.applicationContext,
            userId = userId,
            authRepository = app.authRepository,
            workoutRepository = app.workoutRepository,
            progressRepository = app.progressRepository,
            dateSessionRepository = app.dateSessionRepository,
            programRepository = app.programRepository,
            backupManager = app.backupManager,
            cloudSyncManager = app.cloudSyncManager,
            sessionManager = app.sessionManager,
            imageStorageHelper = app.imageStorageHelper,
            restTimerController = app.restTimerController,
            workoutSessionController = app.workoutSessionController,
          ),
        )

        val progressViewModel: ProgressViewModel = viewModel(
          key = "progress_vm_$userId",
          factory = ProgressViewModel.Factory(
            userId = userId,
            progressRepository = app.progressRepository,
            workoutRepository = app.workoutRepository,
            bodyMetricsRepository = app.bodyMetricsRepository,
            imageStorageHelper = app.imageStorageHelper,
            sessionManager = app.sessionManager,
            cloudSyncManager = app.cloudSyncManager,
          ),
        )

        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
          homeViewModel.onForegroundResume()
          progressViewModel.refreshToday()
        }

        LaunchedEffect(userId) {
          val rolled = app.workoutRepository.ensureCurrentWeekFresh(
            userId = userId,
            sessionManager = app.sessionManager,
            progressRepository = app.progressRepository,
          )
          if (rolled) {
            app.cloudSyncManager.markDirtyAndSchedulePush(userId)
          }
          app.cloudSyncManager.syncOnAppStart(userId)
        }

        LaunchedEffect(deepLink.token) {
          when (deepLink.target) {
            LaunchTarget.TODAY_EXERCISES -> {
              homeViewModel.selectToday()
              selectedTab = MainTab.WORKOUT
              currentRoute = AppRoute.MainTabs
              scrollToWorkoutToken++
              onDeepLinkConsumed()
            }
            LaunchTarget.PROGRESS -> {
              selectedTab = MainTab.PROFILE
              currentRoute = AppRoute.ProgressSection(ProgressSectionFilter.DAILY_FUEL)
              onDeepLinkConsumed()
            }
            LaunchTarget.NONE -> Unit
          }
        }

        BackHandler(enabled = currentRoute != AppRoute.MainTabs || selectedTab != MainTab.WORKOUT) {
          if (currentRoute != AppRoute.MainTabs) {
            currentRoute = AppRoute.MainTabs
          } else {
            selectedTab = MainTab.WORKOUT
          }
        }

        AnimatedContent(
          targetState = currentRoute,
          transitionSpec = {
            val forward = initialState is AppRoute.MainTabs && targetState !is AppRoute.MainTabs
            if (forward) {
              (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 6 } + fadeOut())
            } else {
              (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 6 } + fadeOut())
            }
          },
          label = "appRouteTransition",
        ) { route ->
          when (route) {
            AppRoute.MainTabs -> {
              Box(modifier = Modifier.fillMaxSize()) {
                Crossfade(
                  targetState = selectedTab,
                  label = "mainTabCrossfade",
                ) { tab ->
                  when (tab) {
                    MainTab.WORKOUT -> {
                      UnifiedWorkoutScreen(
                        viewModel = homeViewModel,
                        scrollToWorkoutToken = scrollToWorkoutToken,
                        onAddExercise = { dayId, dayLabel, dateIso ->
                          currentRoute = AppRoute.ExerciseEditor(
                            dayId = dayId,
                            dayLabel = dayLabel,
                            exerciseId = null,
                            targetDateIso = dateIso,
                          )
                        },
                        onEditExercise = { dayId, dayLabel, exerciseId, dateIso ->
                          currentRoute = AppRoute.ExerciseEditor(
                            dayId = dayId,
                            dayLabel = dayLabel,
                            exerciseId = exerciseId,
                            targetDateIso = dateIso,
                          )
                        },
                        onOpenLibraryTab = { selectedTab = MainTab.LIBRARY },
                      )
                    }
                    MainTab.LIBRARY -> {
                      LibraryTabScreen(viewModel = homeViewModel)
                    }
                    MainTab.PROFILE -> {
                      ProfileHubScreen(
                        homeViewModel = homeViewModel,
                        progressViewModel = progressViewModel,
                        onOpenEditProfile = { currentRoute = AppRoute.EditProfile },
                        onOpenSettings = { currentRoute = AppRoute.Settings },
                        onOpenPrograms = { currentRoute = AppRoute.Programs },
                        onOpenProgressSection = { filter ->
                          currentRoute = AppRoute.ProgressSection(filter)
                        },
                      )
                    }
                  }
                }

                // Floating Liquid-Glass 3-Tab Bottom Pill Navigation Bar (Workout · Library · Profile)
                FloatingLiquidNavBar(
                  selectedTab = selectedTab,
                  onSelectTab = { selectedTab = it },
                  modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp, start = 24.dp, end = 24.dp),
                )
              }
            }

            is AppRoute.ExerciseEditor -> {
              val editorViewModel: ExerciseEditorViewModel = viewModel(
                key = "editor_${route.dayId}_${route.exerciseId ?: "new"}_${route.targetDateIso ?: "live"}",
                factory = ExerciseEditorViewModel.Factory(
                  appContext = app.applicationContext,
                  userId = userId,
                  dayId = route.dayId,
                  dayLabel = route.dayLabel,
                  exerciseId = route.exerciseId,
                  targetDateIso = route.targetDateIso,
                  weightUnit = weightUnit,
                  workoutRepository = app.workoutRepository,
                  dateSessionRepository = app.dateSessionRepository,
                  sessionManager = app.sessionManager,
                  cloudSyncManager = app.cloudSyncManager,
                  imageStorageHelper = app.imageStorageHelper,
                ),
              )
              ExerciseEditorScreen(
                viewModel = editorViewModel,
                weightUnit = weightUnit,
                onNavigateBack = { currentRoute = AppRoute.MainTabs },
              )
            }

            AppRoute.EditProfile -> {
              EditProfileScreen(
                viewModel = homeViewModel,
                onNavigateBack = { currentRoute = AppRoute.MainTabs },
              )
            }

            AppRoute.Settings -> {
              SettingsScreen(
                viewModel = homeViewModel,
                onNavigateBack = { currentRoute = AppRoute.MainTabs },
              )
            }

            AppRoute.Programs -> {
              ProgramsScreen(
                viewModel = homeViewModel,
                onNavigateBack = { currentRoute = AppRoute.MainTabs },
              )
            }

            is AppRoute.ProgressSection -> {
              ProgressScreen(
                viewModel = progressViewModel,
                sectionFilter = route.filter,
                onNavigateBack = { currentRoute = AppRoute.MainTabs },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FloatingLiquidNavBar(
  selectedTab: MainTab,
  onSelectTab: (MainTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val tabs = listOf(
    Triple(MainTab.WORKOUT, IronIcons.ActivityRing, "Workout"),
    Triple(MainTab.LIBRARY, IronIcons.BookOpen, "Library"),
    Triple(MainTab.PROFILE, IronIcons.User, "Profile"),
  )

  Row(
    modifier = modifier
      .widthIn(max = 316.dp)
      .height(62.dp)
      .liquidGlassNavBar(shape = CircleShape)
      .padding(horizontal = 6.dp, vertical = 5.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    tabs.forEach { (tab, icon, label) ->
      val active = tab == selectedTab
      FloatingNavTabItem(
        icon = icon,
        label = label,
        active = active,
        onClick = { onSelectTab(tab) },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun FloatingNavTabItem(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  Column(
    modifier = modifier
      .height(52.dp)
      .clip(CircleShape)
      .background(if (active) colors.navActivePill else Color.Transparent)
      .clickable { onClick() },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (active) colors.success else colors.inkSecondary,
      modifier = Modifier.size(20.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
      ),
      color = if (active) colors.success else colors.inkSecondary,
      maxLines = 1,
    )
  }
}
