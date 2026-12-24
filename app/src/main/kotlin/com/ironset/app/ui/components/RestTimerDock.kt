package com.ironset.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ironset.app.domain.model.RestTimerState
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens

@Composable
fun RestTimerDock(
  timerState: RestTimerState,
  onAdjustSeconds: (Int) -> Unit,
  onTogglePause: () -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val animatedProgressState = animateFloatAsState(
    targetValue = timerState.progress.coerceIn(0f, 1f),
    label = "restProgress",
  )

  AnimatedVisibility(
    visible = timerState.isVisible,
    enter = slideInVertically(initialOffsetY = { it }),
    exit = slideOutVertically(targetOffsetY = { it }),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(colors.surfaceElevated)
        .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
        .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Minimal monochrome circular progress ring (Draw-phase deferred)
      val track = colors.borderStrong.copy(alpha = 0.55f)
      val ring = colors.primary
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .drawBehind {
            val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            drawArc(color = track, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
            drawArc(color = ring, startAngle = -90f, sweepAngle = 360f * animatedProgressState.value, useCenter = false, style = stroke)
          }
          .clickable { onTogglePause() },
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (timerState.isPaused) IronIcons.Play else IronIcons.Pause,
          contentDescription = if (timerState.isPaused) "Resume timer" else "Pause timer",
          tint = colors.inkPrimary,
          modifier = Modifier.size(13.dp),
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = WorkoutLogic.formatRestDuration(timerState.remainingSeconds),
          style = IronSetTextStyles.TabularTimer,
          color = colors.inkPrimary,
        )
        Text(
          text = if (timerState.isPaused) "Paused · ${timerState.exerciseName}" else "Rest · ${timerState.exerciseName}",
          style = MaterialTheme.typography.bodySmall,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        MinimalTimerChip(label = "-15", onClick = { onAdjustSeconds(-15) })
        MinimalTimerChip(label = "+15", onClick = { onAdjustSeconds(15) })
        Box(
          modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(colors.primary)
            .clickable { onSkip() }
            .padding(horizontal = 13.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Skip",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onPrimary,
          )
        }
      }
    }
  }
}

@Composable
private fun MinimalTimerChip(
  label: String,
  onClick: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Box(
    modifier = Modifier
      .height(34.dp)
      .clip(RoundedCornerShape(9.dp))
      .background(colors.surfaceCard)
      .clickable { onClick() }
      .padding(horizontal = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = IronSetTextStyles.TabularSmall,
      color = colors.inkSecondary,
    )
  }
}
