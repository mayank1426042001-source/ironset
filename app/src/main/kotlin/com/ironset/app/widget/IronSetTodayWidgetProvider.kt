package com.ironset.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.ironset.app.IronSetApplication
import com.ironset.app.MainActivity
import com.ironset.app.R
import com.ironset.app.data.local.IronSetDatabase
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.data.repository.ProgressRepository
import com.ironset.app.data.repository.WorkoutRepository
import com.ironset.app.domain.util.RollingScheduleResolver
import com.ironset.app.domain.util.RollingScheduleState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

class IronSetTodayWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val views = buildRemoteViews(context)
        appWidgetIds.forEach { id ->
          appWidgetManager.updateAppWidget(id, views)
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    fun requestUpdate(context: Context) {
      val appWidgetManager = AppWidgetManager.getInstance(context)
      val component = ComponentName(context, IronSetTodayWidgetProvider::class.java)
      val ids = appWidgetManager.getAppWidgetIds(component)
      if (ids.isEmpty()) return
      CoroutineScope(Dispatchers.IO).launch {
        runCatching {
          val views = buildRemoteViews(context)
          ids.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
        }
      }
    }

    private suspend fun buildRemoteViews(context: Context): RemoteViews {
      val views = RemoteViews(context.packageName, R.layout.widget_today_card)
      val today = LocalDate.now()
      val todayIso = today.toString()
      val fallbackDayName = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())

      val appContext = context.applicationContext
      val ironApp = appContext as? IronSetApplication
      val sessionManager = ironApp?.sessionManager ?: SessionManager(appContext)
      val userId = runCatching { sessionManager.loggedInUserId.first() }.getOrNull()
      val isDeload = runCatching { sessionManager.isDeloadWeek.first() }.getOrDefault(false)
      val rollingSchedule = runCatching { sessionManager.rollingSchedule.first() }.getOrDefault(RollingScheduleState())

      var dayTitle = fallbackDayName
      var splitSubtitle = "Tap to open IronSet"
      var statusText = "Sign in to view today's split"
      var badgeText = if (isDeload) "● Today · Deload" else "● Today"
      var progressPct = 0
      var showProgress = false
      var completed = false

      if (userId != null) {
        val db = ironApp?.database ?: IronSetDatabase.getInstance(appContext)
        val workoutRepo = ironApp?.workoutRepository ?: WorkoutRepository(db.workoutDao(), db.dateSessionDao())
        val progressRepo = ironApp?.progressRepository ?: ProgressRepository(db, db.progressDao(), db.workoutDao())
        runCatching {
          workoutRepo.ensureCurrentWeekFresh(userId, sessionManager, progressRepo, today)
        }

        val days = db.workoutDao().getDaysWithExercisesForUser(userId)
        val restSlots = days.filter { it.day.isRestDay }.map { it.day.dayIndex }.toSet()
        val resolved = RollingScheduleResolver.resolve(today, restSlots, rollingSchedule)
        val todayItem = days.firstOrNull { it.day.dayIndex == resolved.slotIndex }
        if (todayItem != null) {
          val day = todayItem.day
          val slotMatchesToday = day.sessionDateIso.isNullOrBlank() || day.sessionDateIso == todayIso
          dayTitle = fallbackDayName
          val total = if (resolved.isEffectiveRest) 0 else todayItem.exercises.size
          val done = if (resolved.isEffectiveRest || !slotMatchesToday) 0 else todayItem.completedExercisesCount
          completed = !resolved.isEffectiveRest && slotMatchesToday && day.isCompleted

          splitSubtitle = when {
            resolved.isSkippedRest -> "Skipped · Workouts shifted +1 day"
            resolved.isEffectiveRest -> day.customLabel.ifBlank { "Active recovery & mobility" }
            day.customLabel.isNotBlank() -> day.customLabel
            total > 0 -> "$total exercises scheduled"
            else -> "Tap to add workouts"
          }

          if (resolved.isEffectiveRest) {
            badgeText = if (resolved.isSkippedRest) "● Rest (Skipped)" else "● Rest day"
            statusText = "Recovery · Steps, protein & sleep"
            showProgress = false
          } else if (total == 0) {
            statusText = "No workouts scheduled"
            showProgress = false
          } else {
            showProgress = true
            progressPct = ((done * 100) / total).coerceIn(0, 100)
            if (completed) {
              badgeText = "✓ Completed"
              statusText = "All $total exercises done"
            } else {
              statusText = "$done of $total exercises done"
            }
          }
        }
      }

      // Semantic badge: success green when done, warning amber on deload,
      // neutral ink otherwise. Colors resolve from res/values(-night) token
      // mirrors so the widget follows the system light/dark setting.
      val showDeloadBadge = isDeload && badgeText.contains("Deload")
      views.setTextViewText(R.id.widget_badge, badgeText)
      val badgeColorRes = when {
        completed -> R.color.ironset_success
        showDeloadBadge -> R.color.ironset_warning
        else -> R.color.ironset_ink_primary
      }
      setDynamicTextColor(context, views, R.id.widget_badge, badgeColorRes)
      views.setInt(
        R.id.widget_badge,
        "setBackgroundResource",
        when {
          completed -> R.drawable.widget_pill_bg_success
          showDeloadBadge -> R.drawable.widget_pill_bg_warning
          else -> R.drawable.widget_pill_bg
        },
      )
      views.setTextViewText(R.id.widget_day_name, dayTitle)
      views.setTextViewText(R.id.widget_split_label, splitSubtitle)
      views.setViewVisibility(R.id.widget_progress, if (showProgress) View.VISIBLE else View.INVISIBLE)
      views.setProgressBar(R.id.widget_progress, 100, progressPct, false)
      views.setTextViewText(R.id.widget_status, statusText)
      setDynamicTextColor(
        context,
        views,
        R.id.widget_status,
        if (completed) R.color.ironset_success else R.color.ironset_ink_secondary,
      )

      val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_OPEN_TODAY, true)
      }
      val pendingIntent = PendingIntent.getActivity(
        context,
        501,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

      return views
    }

    private fun setDynamicTextColor(
      context: Context,
      views: RemoteViews,
      viewId: Int,
      colorResId: Int,
    ) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        views.setColorStateList(viewId, "setTextColor", colorResId)
      } else {
        views.setTextColor(viewId, context.getColor(colorResId))
      }
    }
  }
}
