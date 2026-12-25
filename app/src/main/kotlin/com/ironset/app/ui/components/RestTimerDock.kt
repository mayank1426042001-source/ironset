package com.ironset.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ironset.app.domain.model.RestTimerState
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.theme.IronMotion
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import com.ironset.app.ui.theme.confirm
import com.ironset.app.ui.theme.pressScale
import kotlinx.coroutines.delay

@Composable
fun RestTimerDock(
  timerState: RestTimerState,
  onAdjustSeconds: (Int) -> Unit,
  onTogglePause: () -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val haptic = LocalHapticFeedback.current

  // In-app finish buzz: double confirm when the countdown reaches zero.
  // (The notification + chime cover the backgrounded case.)
  var lastFinishedTrigger by remember { mutableLongStateOf(timerState.finishedTrigger) }
  LaunchedEffect(timerState.finishedTrigger) {
    if (timerState.finishedTrigger != 0L && timerState.finishedTrigger != lastFinishedTrigger) {
      haptic.confirm()
      delay(140)
      haptic.confirm()
    }
    lastFinishedTrigger = timerState.finishedTrigger
  }

  // Linear 1s sweep between second ticks so the ring glides instead of stepping.
  val animatedProgressState = animateFloatAsState(
    targetValue = timerState.progress.coerceIn(0f, 1f),
    animationSpec = tween(durationMillis = 1000, easing = LinearEasing),
    label = "restProgress",
  )

  val isFinalSeconds = timerState.isRunning && !timerState.isPaused &&
    timerState.remainingSeconds in 1..5

  val ringColorState = animateColorAsState(
    targetValue = if (isFinalSeconds) colors.accent else colors.primary,
    animationSpec = IronMotion.standardTween(),
    label = "restRingColor",
  )
  val timeColor by animateColorAsState(
    targetValue = if (isFinalSeconds) colors.accent else colors.inkPrimary,
    animationSpec = IronMotion.standardTween(),
    label = "restTimeColor",
  )

  // Gentle pulse through the final seconds, settling back to 1f after.
  val pulseScale = remember { Animatable(1f) }
  LaunchedEffect(isFinalSeconds) {
    if (isFinalSeconds) {
      while (true) {
        pulseScale.animateTo(1.1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
        pulseScale.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
      }
    } else {
      pulseScale.animateTo(1f, IronMotion.standardTween())
    }
  }

  AnimatedVisibility(
    visible = timerState.isVisible,
    enter = slideInVertically(
      initialOffsetY = { it },
      animationSpec = IronMotion.smoothSpring(),
    ) + fadeIn(animationSpec = IronMotion.standardTween()),
    exit = slideOutVertically(
      targetOffsetY = { it },
      animationSpec = IronMotion.smoothSpring(),
    ) + fadeOut(animationSpec = IronMotion.fastTween()),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .cardElevation(shape = RoundedCornerShape(16.dp), elevation = 10.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(colors.surfaceElevated)
        .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
        .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Minimal monochrome circular progress ring (Draw-phase deferred)
      val track = colors.borderStrong.copy(alpha = 0.55f)
      val ringInteractionSource = remember { MutableInteractionSource() }
      Box(
        modifier = Modifier
          .size(36.dp)
          .graphicsLayer {
            scaleX = pulseScale.value
            scaleY = pulseScale.value
          }
          .pressScale(ringInteractionSource, pressedScale = 0.9f)
          .clip(CircleShape)
          .drawBehind {
            val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            drawArc(color = track, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
            drawArc(color = ringColorState.value, startAngle = -90f, sweepAngle = 360f * animatedProgressState.value, useCenter = false, style = stroke)
          }
          .clickable(interactionSource = ringInteractionSource, indication = null) { onTogglePause() },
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
          color = timeColor,
          modifier = Modifier.graphicsLayer {
            scaleX = pulseScale.value
            scaleY = pulseScale.value
            transformOrigin = TransformOrigin(0f, 0.5f)
          },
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
        val skipInteractionSource = remember { MutableInteractionSource() }
        Box(
          modifier = Modifier
            .height(34.dp)
            .pressScale(skipInteractionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(9.dp))
            .background(colors.primary)
            .clickable(interactionSource = skipInteractionSource, indication = null) { onSkip() }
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
  val interactionSource = remember { MutableInteractionSource() }
  Box(
    modifier = Modifier
      .height(34.dp)
      .pressScale(interactionSource, pressedScale = 0.92f)
      .clip(RoundedCornerShape(9.dp))
      .background(colors.surfaceCard)
      .clickable(interactionSource = interactionSource, indication = null) { onClick() }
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
