package com.ironset.app.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironset.app.data.local.entity.WorkoutLogEntity
import com.ironset.app.ui.components.EmptyState
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.cardElevation
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private const val HEATMAP_WEEKS = 26

/** Accent alpha per intensity step (index 0 = lightest trained day). */
private val HEATMAP_ALPHAS = listOf(0.28f, 0.48f, 0.72f, 1f)

private data class DayLoad(
  val volumeKg: Double,
  val sets: Int,
)

/**
 * GitHub-style training-consistency heatmap: last [HEATMAP_WEEKS] weeks,
 * columns = weeks (Monday-first rows), cell intensity = that day's training
 * volume (working sets when no volume was recorded) on an accent alpha
 * scale. Rest / no-data days sit on [surfaceRecessed]; today is outlined.
 *
 * Data comes straight from the workout logs already exposed by
 * [ProgressViewModel] (`uiState.workoutLogs`, backed by
 * `ProgressDao.observeWorkoutLogs`) — aggregated per date here, no extra
 * queries.
 */
@Composable
fun ConsistencyHeatmapCard(
  workoutLogs: List<WorkoutLogEntity>,
  streakDays: Int = 0,
  today: LocalDate = LocalDate.now(),
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors

  // Aggregate multiple sessions on the same date into one cell.
  val loadByDate = remember(workoutLogs) {
    val map = mutableMapOf<LocalDate, DayLoad>()
    for (log in workoutLogs) {
      val date = runCatching { LocalDate.parse(log.dateIso) }.getOrNull() ?: continue
      val prev = map[date]
      map[date] = DayLoad(
        volumeKg = (prev?.volumeKg ?: 0.0) + log.totalVolumeKg,
        sets = (prev?.sets ?: 0) + log.workingSetsCompleted,
      )
    }
    map
  }

  // Monday of the current week anchors the last column.
  val firstMonday = remember(today) {
    today
      .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
      .minusWeeks((HEATMAP_WEEKS - 1).toLong())
  }
  val windowEnd = today
  val loadsInWindow = remember(loadByDate, firstMonday, windowEnd) {
    loadByDate.filterKeys { it in firstMonday..windowEnd }
  }
  val activeDays = loadsInWindow.size
  // Intensity basis: volume when any was recorded in the window, else sets.
  val useVolume = remember(loadsInWindow) { loadsInWindow.values.any { it.volumeKg > 0.0 } }
  val maxLoad = remember(loadsInWindow, useVolume) {
    loadsInWindow.values.maxOfOrNull { if (useVolume) it.volumeKg else it.sets.toDouble() } ?: 0.0
  }

  fun levelFor(date: LocalDate): Int {
    val load = loadByDate[date] ?: return 0
    if (maxLoad <= 0.0) return 1
    val value = if (useVolume) load.volumeKg else load.sets.toDouble()
    // Trained but no recorded volume still earns the lightest step.
    if (value <= 0.0) return 1
    return when (value / maxLoad) {
      in 0.0..0.25 -> 1
      in 0.25..0.5 -> 2
      in 0.5..0.75 -> 3
      else -> 4
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .cardElevation(shape = RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .padding(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text("Training consistency", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
        Text(
          text = if (useVolume) "Last 26 weeks · volume intensity" else "Last 26 weeks · sets intensity",
          style = MaterialTheme.typography.bodySmall,
          color = colors.inkMuted,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(horizontalAlignment = Alignment.End) {
          Text("$streakDays", style = IronSetTextStyles.TabularTimer, color = colors.accent)
          Text("streak", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
        }
        Column(horizontalAlignment = Alignment.End) {
          Text("${workoutLogs.size}", style = IronSetTextStyles.TabularTimer, color = colors.inkPrimary)
          Text("sessions", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
        }
      }
    }

    if (workoutLogs.isEmpty()) {
      EmptyState(
        icon = IronIcons.CalendarGrid,
        headline = "No sessions yet",
        caption = "Finish a workout and this grid starts filling in, one cell per training day.",
        compact = true,
      )
      return@Column
    }

    Spacer(modifier = Modifier.height(14.dp))

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val labelWidth = 14.dp
      val gap = 3.dp
      // 26 columns + 25 inter-column gaps + weekday label column and its gap.
      val cell = ((maxWidth - labelWidth - gap - gap * (HEATMAP_WEEKS - 1)) / HEATMAP_WEEKS)
        .coerceAtLeast(4.dp)

      Column(
        modifier = Modifier.semantics {
          contentDescription =
            "Training consistency heatmap, last 26 weeks, $activeDays active days"
        },
      ) {
        // Month labels along the top, aligned to the week column where the
        // month starts (label overflows right into following columns).
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
          Spacer(modifier = Modifier.width(labelWidth))
          for (week in 0 until HEATMAP_WEEKS) {
            val monday = firstMonday.plusWeeks(week.toLong())
            val prevMonday = monday.minusWeeks(1)
            val showLabel = week == 0 || monday.month != prevMonday.month
            Box(modifier = Modifier.width(cell).height(14.dp)) {
              if (showLabel) {
                Text(
                  text = monday.month.getDisplayName(JavaTextStyle.SHORT, Locale.US),
                  style = IronSetTextStyles.TabularSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                  color = colors.inkMuted,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
          // Weekday initials (Mon / Wed / Fri only, GitHub-style).
          Column(
            modifier = Modifier.width(labelWidth),
            verticalArrangement = Arrangement.spacedBy(gap),
          ) {
            val initials = listOf("M", "", "W", "", "F", "", "")
            for (initial in initials) {
              Box(
                modifier = Modifier.width(labelWidth).height(cell),
                contentAlignment = Alignment.Center,
              ) {
                if (initial.isNotEmpty()) {
                  Text(
                    text = initial,
                    style = IronSetTextStyles.TabularSmall.copy(
                      fontSize = 8.sp,
                      lineHeight = 9.sp,
                      fontWeight = FontWeight.Medium,
                    ),
                    color = colors.inkMuted,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }
          }

          for (week in 0 until HEATMAP_WEEKS) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
              for (day in 0 until 7) {
                val date = firstMonday.plusWeeks(week.toLong()).plusDays(day.toLong())
                val isFuture = date.isAfter(today)
                val level = if (isFuture) 0 else levelFor(date)
                val cellColor = when {
                  isFuture -> colors.surfaceRecessed.copy(alpha = 0.35f)
                  level == 0 -> colors.surfaceRecessed
                  else -> colors.accent.copy(alpha = HEATMAP_ALPHAS[level - 1])
                }
                Box(
                  modifier = Modifier
                    .size(cell)
                    .clip(RoundedCornerShape(2.dp))
                    .background(cellColor)
                    .then(
                      if (date == today) {
                        Modifier.border(
                          width = 1.dp,
                          // Full-accent cell would swallow an accent outline.
                          color = if (level == 4) colors.inkPrimary else colors.accent,
                          shape = RoundedCornerShape(2.dp),
                        )
                      } else {
                        Modifier
                      },
                    ),
                )
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = if (activeDays == 0) "No sessions in the last 26 weeks" else "$activeDays active days · Darker = heavier",
        style = MaterialTheme.typography.labelSmall,
        color = colors.inkMuted,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text("Less", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
        Box(
          modifier = Modifier
            .size(10.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(colors.surfaceRecessed),
        )
        for (alpha in HEATMAP_ALPHAS) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(colors.accent.copy(alpha = alpha)),
          )
        }
        Text("More", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
      }
    }
  }
}
