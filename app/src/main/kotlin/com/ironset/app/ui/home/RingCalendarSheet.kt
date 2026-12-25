package com.ironset.app.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.sheetElevation
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable Apple Fitness–style luminous circular progress ring.
 */
@Composable
fun ActivityRingCanvas(
  progress: Float,
  modifier: Modifier = Modifier,
  strokeWidth: Dp = 24.dp,
  trackColor: Color = IronSetThemeTokens.colors.ringTrack,
  activeColor: Color = IronSetThemeTokens.colors.accent,
  showGlow: Boolean = false,
  animate: Boolean = true,
) {
  val clamped = progress.coerceIn(0f, 1f)
  val animatedProgress by animateFloatAsState(
    targetValue = clamped,
    animationSpec = tween(durationMillis = if (animate) 550 else 0, easing = FastOutSlowInEasing),
    label = "activityRingSweep",
  )
  val sweepFraction = if (animate) animatedProgress else clamped
  val colors = IronSetThemeTokens.colors
  val glowColor = activeColor.copy(alpha = 0.22f)
  val brightTipColor = colors.accentBright
  val warmColor = colors.accentWarm

  Canvas(modifier = modifier) {
    val strokePx = strokeWidth.toPx()
    val inset = strokePx / 2f
    val arcSize = Size(
      width = (size.width - strokePx).coerceAtLeast(1f),
      height = (size.height - strokePx).coerceAtLeast(1f),
    )
    val topLeft = Offset(inset, inset)

    // Deep burgundy track circle
    drawArc(
      color = trackColor,
      startAngle = 0f,
      sweepAngle = 360f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokePx, cap = StrokeCap.Round),
    )

    if (sweepFraction > 0.005f) {
      val sweepAngle = (360f * sweepFraction).coerceAtLeast(6f)
      if (showGlow) {
        drawArc(
          color = glowColor,
          startAngle = -90f,
          sweepAngle = sweepAngle,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokePx * 1.32f, cap = StrokeCap.Round),
        )
      }
      // Fixed spatial sweep: accent at the top (arc start, gradient stop 0.75),
      // through bright pink at 3 o'clock and warm orange at the bottom, back to
      // accent on the left. Stops 0.0 and 1.0 share a color so there is no seam.
      drawArc(
        brush = Brush.sweepGradient(
          0.00f to brightTipColor,
          0.22f to warmColor,
          0.48f to activeColor,
          0.75f to activeColor,
          1.00f to brightTipColor,
        ),
        startAngle = -90f,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
      )
      // Luminous tip highlight riding the arc end (fades out as the ring closes).
      if (sweepFraction < 0.995f) {
        val tipAngleRad = (-90f + sweepAngle) * PI.toFloat() / 180f
        val ringRadius = arcSize.width / 2f
        drawCircle(
          color = brightTipColor,
          radius = strokePx / 2f,
          center = Offset(
            x = size.width / 2f + ringRadius * cos(tipAngleRad),
            y = size.height / 2f + ringRadius * sin(tipAngleRad),
          ),
        )
      }
    }
  }
}

/**
 * Full-height Apple Fitness–style scrollable Ring Calendar Modal Sheet.
 * Matches the reference screenshot: rounded dark sheet, sticky Month Year + frosted × button + M T W T F S S,
 * vertically scrolling continuous months with short month label aligned above the 1st,
 * filled pink circle on Today, and a progress ring underneath every date number.
 */
@Composable
fun RingCalendarSheet(
  today: LocalDate,
  selectedDate: LocalDate,
  loggedDatesIso: Set<String>,
  dateProgressResolver: (LocalDate) -> Float,
  onSelectDate: (LocalDate) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val weekdayLetters = remember { listOf("M", "T", "W", "T", "F", "S", "S") }

  // 12 months back .. 6 months forward
  val months = remember(today) {
    val startYm = YearMonth.from(today).minusMonths(12)
    List(19) { idx -> startYm.plusMonths(idx.toLong()) }
  }
  val initialMonthIndex = remember(months, selectedDate) {
    val targetYm = YearMonth.from(selectedDate)
    months.indexOf(targetYm).takeIf { it >= 0 } ?: 12
  }
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialMonthIndex)

  val headerYearMonth by remember(months) {
    derivedStateOf {
      val idx = listState.firstVisibleItemIndex.coerceIn(0, months.lastIndex)
      months[idx]
    }
  }
  val headerTitle = remember(headerYearMonth) {
    val monthName = headerYearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
    "$monthName ${headerYearMonth.year}"
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.scrim.copy(alpha = 0.72f))
        .statusBarsPadding()
        .padding(top = 12.dp),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .fillMaxHeight()
          .sheetElevation()
          .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
          .background(colors.sheetSurface)
          .border(
            width = 1.dp,
            color = colors.glassRimSubtle,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
          ),
      ) {
        // Sticky Translucent Header: Centered Month Year + Right Frosted Close Button + Weekday Letters
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(colors.sheetSurface.copy(alpha = 0.96f))
            .padding(top = 16.dp, bottom = 10.dp),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp),
          ) {
            Text(
              text = headerTitle,
              style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
              ),
              color = colors.inkPrimary,
              modifier = Modifier.align(Alignment.Center),
            )

            Box(
              modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(40.dp)
                .spatialGlassPill(shape = CircleShape)
                .clickable { onDismiss() },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = IronIcons.Close,
                contentDescription = "Close calendar",
                tint = colors.inkPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          // M T W T F S S weekday labels
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp),
          ) {
            weekdayLetters.forEach { letter ->
              Text(
                text = letter,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 11.sp,
                ),
                color = colors.inkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        HorizontalDivider(color = colors.divider, thickness = 1.dp)

        // Continuously Vertically Scrollable Months with Ring Cells
        LazyColumn(
          state = listState,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .navigationBarsPadding(),
          contentPadding = PaddingValues(top = 14.dp, bottom = 36.dp),
          verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
          items(months, key = { "${it.year}-${it.monthValue}" }) { ym ->
            RingCalendarMonthBlock(
              yearMonth = ym,
              today = today,
              selectedDate = selectedDate,
              loggedDatesIso = loggedDatesIso,
              dateProgressResolver = dateProgressResolver,
              onSelectDate = { date ->
                onSelectDate(date)
                onDismiss()
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RingCalendarMonthBlock(
  yearMonth: YearMonth,
  today: LocalDate,
  selectedDate: LocalDate,
  loggedDatesIso: Set<String>,
  dateProgressResolver: (LocalDate) -> Float,
  onSelectDate: (LocalDate) -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val firstDay = remember(yearMonth) { yearMonth.atDay(1) }
  val leadingBlanks = remember(firstDay) { firstDay.dayOfWeek.value - 1 } // Mon = 0 .. Sun = 6
  val daysInMonth = remember(yearMonth) { yearMonth.lengthOfMonth() }
  val totalRows = remember(leadingBlanks, daysInMonth) { (leadingBlanks + daysInMonth + 6) / 7 }
  val shortMonthName = remember(yearMonth) {
    yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Month short title aligned over column of the 1st day (exact Apple Fitness layout)
    Row(modifier = Modifier.fillMaxWidth()) {
      for (col in 0 until 7) {
        if (col == leadingBlanks) {
          Text(
            text = shortMonthName,
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 20.sp,
            ),
            color = colors.inkPrimary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f),
          )
        } else {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }

    // Calendar date rows with ring under each date number
    for (row in 0 until totalRows) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        for (col in 0 until 7) {
          val dayNum = row * 7 + col - leadingBlanks + 1
          if (dayNum in 1..daysInMonth) {
            val date = yearMonth.atDay(dayNum)
            val isToday = date == today
            val isSelected = date == selectedDate
            val isLogged = date.toString() in loggedDatesIso
            val progress = when {
              isLogged -> 1f
              else -> dateProgressResolver(date)
            }

            Column(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .then(
                  if (isSelected && !isToday) {
                    Modifier.background(colors.surfaceElevated.copy(alpha = 0.7f))
                  } else {
                    Modifier
                  },
                )
                .clickable { onSelectDate(date) }
                .padding(vertical = 4.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              // Date number (Today highlighted in a solid #FA114F crimson-pink circle)
              Box(
                modifier = Modifier
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(if (isToday) colors.accent else Color.Transparent),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = dayNum.toString(),
                  style = IronSetTextStyles.TabularSmall.copy(
                    fontSize = 13.sp,
                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = when {
                    isToday -> colors.onAccent
                    isSelected -> colors.accent
                    else -> colors.inkPrimary
                  },
                )
              }

              // Ring cell underneath the date number
              Box(
                modifier = Modifier.size(34.dp),
                contentAlignment = Alignment.Center,
              ) {
                ActivityRingCanvas(
                  progress = progress,
                  strokeWidth = 5.5.dp,
                  animate = false,
                  modifier = Modifier.size(32.dp),
                )
                if (isToday && progress < 0.05f) {
                  // Subtle active dot at the top of Today's ring matching reference screenshot
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopCenter)
                      .padding(top = 1.dp)
                      .size(5.dp)
                      .clip(CircleShape)
                      .background(colors.accent),
                  )
                }
              }
            }
          } else {
            Spacer(modifier = Modifier.weight(1f))
          }
        }
      }
    }
  }
}
