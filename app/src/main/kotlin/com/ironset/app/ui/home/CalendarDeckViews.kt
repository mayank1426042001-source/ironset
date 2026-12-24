package com.ironset.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironset.app.data.local.entity.DayWithExercises
import com.ironset.app.data.local.entity.WorkoutDayEntity
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.util.RollingScheduleResolver
import com.ironset.app.domain.util.RollingScheduleState
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.spatialGlassCard
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetTheme
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

enum class DeckCalendarMode {
  DAY,
  MONTH,
  YEAR,
}

/**
 * Single clean Calendar View Tab (Day | Month | Year) directly above the hero card.
 * Active segment uses crisp Nothing-OS monochrome inversion (White on Black in Dark,
 * Jet Black on White in Light) — restrained, zero red overload.
 */
@Composable
fun CalendarModeTabBar(
  calendarMode: DeckCalendarMode,
  onSelectCalendarMode: (DeckCalendarMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors

  Row(
    modifier = modifier
      .fillMaxWidth()
      .spatialGlassPill(shape = CircleShape, active = false)
      .padding(3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    listOf(
      DeckCalendarMode.DAY to "Day",
      DeckCalendarMode.MONTH to "Month",
      DeckCalendarMode.YEAR to "Year",
    ).forEach { (mode, label) ->
      val selected = calendarMode == mode
      Box(
        modifier = Modifier
          .weight(1f)
          .height(34.dp)
          .clip(CircleShape)
          .background(if (selected) colors.primary else Color.Transparent)
          .clickable { onSelectCalendarMode(mode) },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          ),
          color = if (selected) colors.onPrimary else colors.inkSecondary,
          maxLines = 1,
          softWrap = false,
        )
      }
    }
  }
}

/**
 * Spatial Frosted Glass Monthly Calendar Card showing all dates & days of the month.
 * Clicking any date opens that day's scheduled exercises immediately.
 * Clicking the year badge swaps smoothly up into Year overview.
 */
@Composable
fun MonthCalendarCard(
  yearMonth: YearMonth,
  days: List<DayWithExercises>,
  today: LocalDate = LocalDate.now(),
  rollingSchedule: RollingScheduleState = RollingScheduleState(),
  loggedDatesIso: Set<String>,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onOpenYearView: () -> Unit,
  onSelectDate: (LocalDate) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val weekdayLabels = remember { listOf("M", "T", "W", "T", "F", "S", "S") }

  val monthName = remember(yearMonth) {
    yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
  }
  val monthPrefix = remember(yearMonth) {
    "%04d-%02d-".format(yearMonth.year, yearMonth.monthValue)
  }
  val loggedCountThisMonth = remember(loggedDatesIso, monthPrefix) {
    loggedDatesIso.count { it.startsWith(monthPrefix) }
  }
  val restWeekdayIndices = remember(days) {
    days.filter { it.day.isRestDay }.map { it.day.dayIndex }.toSet()
  }

  Column(
    modifier = modifier
      .spatialGlassCard(shape = RoundedCornerShape(32.dp))
      .padding(horizontal = 20.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    // Card Header: Month Name + Tappable Frosted Year Pill + Prev/Next Frosted Arrows
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier
            .spatialGlassPill(shape = CircleShape)
            .clickable { onOpenYearView() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Box(
            modifier = Modifier
              .size(5.dp)
              .clip(CircleShape)
              .background(colors.success),
          )
          Text(
            text = yearMonth.year.toString(),
            style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = colors.inkPrimary,
          )
          Icon(
            imageVector = IronIcons.ChevronDown,
            contentDescription = "Open year overview",
            tint = colors.inkSecondary,
            modifier = Modifier.size(12.dp),
          )
        }
        Text(
          text = monthName,
          style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
          color = colors.inkPrimary,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .size(36.dp)
            .spatialGlassPill(shape = CircleShape)
            .clickable { onPreviousMonth() },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = IronIcons.ChevronLeft,
            contentDescription = "Previous month",
            tint = colors.inkPrimary,
            modifier = Modifier.size(16.dp),
          )
        }
        Box(
          modifier = Modifier
            .size(36.dp)
            .spatialGlassPill(shape = CircleShape)
            .clickable { onNextMonth() },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = IronIcons.ChevronRight,
            contentDescription = "Next month",
            tint = colors.inkPrimary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Weekday Labels Row
    Row(modifier = Modifier.fillMaxWidth()) {
      weekdayLabels.forEachIndexed { idx, label ->
        val isTodayCol = yearMonth == YearMonth.from(today) && (today.dayOfWeek.value - 1) == idx
        val isRestCol = idx in restWeekdayIndices
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = when {
            isTodayCol -> colors.success
            isRestCol -> colors.inkMuted.copy(alpha = 0.75f)
            else -> colors.inkSecondary
          },
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Animated 6-Row Date Grid (consistent geometry across all months)
    AnimatedContent(
      targetState = yearMonth,
      transitionSpec = {
        val forward = targetState.isAfter(initialState)
        if (forward) {
          (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180))) togetherWith
            (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(150)))
        } else {
          (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180))) togetherWith
            (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(150)))
        }
      },
      modifier = Modifier.weight(1f),
      label = "monthGridPager",
    ) { ym ->
      val firstOfMonth = ym.atDay(1)
      val leadingBlanks = firstOfMonth.dayOfWeek.value - 1 // Monday = 0 .. Sunday = 6
      val daysInMonth = ym.lengthOfMonth()

      Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceEvenly,
      ) {
        for (row in 0 until 6) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            for (col in 0 until 7) {
              val cellIndex = row * 7 + col
              val dayNum = cellIndex - leadingBlanks + 1
              if (dayNum in 1..daysInMonth) {
                val date = ym.atDay(dayNum)
                val isToday = date == today
                val isLogged = date.toString() in loggedDatesIso
                val datePlan = RollingScheduleResolver.resolve(date, restWeekdayIndices, rollingSchedule)
                val isRestDay = datePlan.isEffectiveRest
                val isSkipped = datePlan.isSkippedRest

                Box(
                  modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(
                      when {
                        isToday -> colors.primary
                        isLogged -> colors.successSoft
                        else -> Color.Transparent
                      },
                    )
                    .then(
                      when {
                        isLogged && !isToday -> Modifier.border(1.dp, colors.success.copy(alpha = 0.45f), CircleShape)
                        isSkipped && !isToday -> Modifier.border(1.dp, colors.borderStrong, CircleShape)
                        else -> Modifier
                      },
                    )
                    .clickable { onSelectDate(date) },
                  contentAlignment = Alignment.Center,
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                  ) {
                    Text(
                      text = dayNum.toString(),
                      style = IronSetTextStyles.TabularSmall.copy(
                        fontSize = 13.sp,
                        fontWeight = if (isToday || isLogged) FontWeight.Bold else FontWeight.Medium,
                      ),
                      color = when {
                        isToday -> colors.onPrimary
                        isLogged -> colors.success
                        isRestDay -> colors.inkMuted
                        else -> colors.inkPrimary
                      },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                      modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(
                          when {
                            isToday -> colors.success
                            isLogged -> colors.success
                            !isRestDay -> colors.borderStrong.copy(alpha = 0.75f)
                            else -> Color.Transparent
                          },
                        ),
                    )
                  }
                }
              } else {
                Spacer(
                  modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f),
                )
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Card Footer
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(if (loggedCountThisMonth > 0) colors.success else colors.borderStrong),
        )
        Text(
          text = if (loggedCountThisMonth > 0) {
            "$loggedCountThisMonth ${if (loggedCountThisMonth == 1) "session" else "sessions"} logged"
          } else {
            "Tap any date to open its week"
          },
          style = MaterialTheme.typography.labelMedium,
          color = if (loggedCountThisMonth > 0) colors.success else colors.inkSecondary,
        )
      }

      Text(
        text = "Open week ›",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = colors.inkSecondary,
      )
    }
  }
}

/**
 * Spatial Frosted Glass 12-Month Year Overview Card.
 * Tapping any month zooms smoothly into that month's full dates & days calendar.
 */
@Composable
fun YearCalendarCard(
  year: Int,
  loggedDatesIso: Set<String>,
  today: LocalDate = LocalDate.now(),
  onPreviousYear: () -> Unit,
  onNextYear: () -> Unit,
  onSelectMonth: (YearMonth) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val currentYm = remember(today) { YearMonth.from(today) }

  val countsByMonth = remember(year, loggedDatesIso) {
    val prefix = "%04d-".format(year)
    val map = IntArray(13)
    for (iso in loggedDatesIso) {
      if (iso.startsWith(prefix) && iso.length >= 7) {
        val m = iso.substring(5, 7).toIntOrNull()
        if (m != null && m in 1..12) map[m]++
      }
    }
    map
  }
  val totalYearSessions = remember(countsByMonth) { countsByMonth.sum() }

  Column(
    modifier = modifier
      .spatialGlassCard(shape = RoundedCornerShape(32.dp))
      .padding(horizontal = 20.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    // Year Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = year.toString(),
          style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
          color = colors.inkPrimary,
        )
        Text(
          text = if (totalYearSessions > 0) {
            "$totalYearSessions workouts logged"
          } else {
            "12 months · Choose a month"
          },
          style = MaterialTheme.typography.bodySmall,
          color = if (totalYearSessions > 0) colors.success else colors.inkSecondary,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .size(36.dp)
            .spatialGlassPill(shape = CircleShape)
            .clickable { onPreviousYear() },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = IronIcons.ChevronLeft,
            contentDescription = "Previous year",
            tint = colors.inkPrimary,
            modifier = Modifier.size(16.dp),
          )
        }
        Box(
          modifier = Modifier
            .size(36.dp)
            .spatialGlassPill(shape = CircleShape)
            .clickable { onNextYear() },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = IronIcons.ChevronRight,
            contentDescription = "Next year",
            tint = colors.inkPrimary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 4 x 3 Frosted Month Grid
    AnimatedContent(
      targetState = year,
      transitionSpec = {
        val forward = targetState > initialState
        if (forward) {
          (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180))) togetherWith
            (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(150)))
        } else {
          (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180))) togetherWith
            (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(150)))
        }
      },
      modifier = Modifier.weight(1f),
      label = "yearGridPager",
    ) { targetYear ->
      Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
      ) {
        for (row in 0 until 4) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
          ) {
            for (col in 0 until 3) {
              val monthNum = row * 3 + col + 1
              val ym = YearMonth.of(targetYear, monthNum)
              val shortName = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
              val isCurrentMonth = ym == currentYm
              val loggedCount = if (targetYear == year) countsByMonth[monthNum] else 0
              val activeDots = (loggedCount / 3).coerceIn(0, 5)
              val tileShape = RoundedCornerShape(18.dp)

              Column(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .clip(tileShape)
                  .background(
                    when {
                      isCurrentMonth -> colors.primary
                      else -> colors.glassLiftDoneBg
                    },
                  )
                  .border(
                    width = 1.dp,
                    color = when {
                      isCurrentMonth -> colors.primary
                      loggedCount > 0 -> colors.success.copy(alpha = 0.45f)
                      else -> colors.borderSubtle.copy(alpha = 0.7f)
                    },
                    shape = tileShape,
                  )
                  .clickable { onSelectMonth(ym) }
                  .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = shortName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isCurrentMonth) colors.onPrimary else colors.inkPrimary,
                  )
                  if (loggedCount > 0) {
                    Text(
                      text = loggedCount.toString(),
                      style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                      color = if (isCurrentMonth) colors.success else colors.success,
                    )
                  }
                }

                // Nothing-OS 5-dot activity pulse matrix inside each month tile
                Row(
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  for (dotIdx in 0 until 5) {
                    val lit = dotIdx < activeDots || (loggedCount > 0 && dotIdx == 0)
                    Box(
                      modifier = Modifier
                        .size(if (lit) 5.dp else 4.dp)
                        .clip(CircleShape)
                        .background(
                          when {
                            isCurrentMonth && lit -> colors.success
                            isCurrentMonth -> colors.onPrimary.copy(alpha = 0.28f)
                            lit -> colors.success
                            else -> colors.borderStrong.copy(alpha = 0.7f)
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
    }

    Spacer(modifier = Modifier.height(12.dp))

    Text(
      text = "Tap any month to view all dates & exercises",
      style = MaterialTheme.typography.labelMedium,
      color = colors.inkSecondary,
    )
  }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 620)
@Composable
private fun MonthCalendarCardPreview() {
  val ym = YearMonth.of(2026, 12)
  val sampleDays = listOf(
    DayWithExercises(WorkoutDayEntity(1, 1, 0, "MON", "Monday", "Push A", false, true), emptyList()),
    DayWithExercises(WorkoutDayEntity(2, 1, 1, "TUE", "Tuesday", "Pull A", false, true), emptyList()),
    DayWithExercises(WorkoutDayEntity(3, 1, 2, "WED", "Wednesday", "Legs A", false, true), emptyList()),
    DayWithExercises(WorkoutDayEntity(4, 1, 3, "THU", "Thursday", "Push B", false, false), emptyList()),
    DayWithExercises(WorkoutDayEntity(5, 1, 4, "FRI", "Friday", "Pull B", false, false), emptyList()),
    DayWithExercises(WorkoutDayEntity(6, 1, 5, "SAT", "Saturday", "Legs B", false, false), emptyList()),
    DayWithExercises(WorkoutDayEntity(7, 1, 6, "SUN", "Sunday", "Rest", true, false), emptyList()),
  )
  IronSetTheme(themeMode = AppThemeMode.DARK) {
    SpatialAmbientBackdrop {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        MonthCalendarCard(
          yearMonth = ym,
          days = sampleDays,
          loggedDatesIso = setOf("2026-12-02", "2026-12-04", "2026-12-07", "2026-12-10", "2026-12-14", "2026-12-17", "2026-12-18", "2026-12-19"),
          onPreviousMonth = {},
          onNextMonth = {},
          onOpenYearView = {},
          onSelectDate = {},
          modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.94f),
        )
      }
    }
  }
}
