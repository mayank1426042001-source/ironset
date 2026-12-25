package com.ironset.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.PrCelebrationEvent
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.theme.IronMotion
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import com.ironset.app.ui.theme.confirm
import com.ironset.app.ui.theme.tick
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Total on-screen time before the celebration dismisses itself. */
private const val CELEBRATION_DURATION_MS = 1_600

private data class BurstParticle(
  val angleRad: Float,
  val distanceFactor: Float,
  val radiusDp: Float,
  val colorIndex: Int,
  val delayFactor: Float,
)

private fun easeOutCubic(t: Float): Float {
  val inv = 1f - t.coerceIn(0f, 1f)
  return 1f - inv * inv * inv
}

/**
 * Non-modal PR celebration: expanding rings + particle burst behind a small
 * card naming the lift. Only the card itself consumes touches (tap dismisses);
 * the rest of the overlay is touch-transparent so logging is never blocked.
 * Auto-dismisses after [CELEBRATION_DURATION_MS]. A newer [event] restarts
 * the animation in place — celebrations never stack.
 */
@Composable
fun PrCelebrationOverlay(
  event: PrCelebrationEvent?,
  weightUnit: WeightUnit,
  onDismiss: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (event == null) return
  val colors = IronSetThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val pr = event.pr

  val progress = remember(event.id) { Animatable(0f) }
  var entered by remember(event.id) { mutableStateOf(false) }
  val cardScale by animateFloatAsState(
    targetValue = if (entered) 1f else 0.82f,
    animationSpec = IronMotion.snappySpring(),
    label = "prCelebrationCardScale",
  )
  val particles = remember(event.id) {
    val random = Random(event.id * 31L + 7L)
    List(28) { index ->
      BurstParticle(
        angleRad = (index / 28f) * 2f * PI.toFloat() + random.nextFloat() * 0.35f,
        distanceFactor = 0.5f + random.nextFloat() * 0.5f,
        radiusDp = 2.5f + random.nextFloat() * 3.5f,
        colorIndex = index % 3,
        delayFactor = random.nextFloat() * 0.22f,
      )
    }
  }

  LaunchedEffect(event.id) {
    entered = true
    // Distinct triple-pulse, unlike the single confirm() of a normal set.
    launch {
      haptic.confirm()
      delay(130)
      haptic.tick()
      delay(130)
      haptic.confirm()
    }
    progress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = CELEBRATION_DURATION_MS, easing = LinearEasing),
    )
    onDismiss(event.id)
  }

  val p = progress.value
  // Fade in fast, hold, fade out over the last fifth before auto-dismiss.
  val overlayAlpha = minOf(p / 0.06f, (1f - p) / 0.2f).coerceIn(0f, 1f)
  val burstColors = listOf(colors.success, colors.accent, colors.accentBright)

  Box(
    modifier = modifier
      .fillMaxSize()
      .graphicsLayer { alpha = overlayAlpha },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(340.dp)) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val maxRadius = size.minDimension / 2f

      // Three staggered expanding rings, success → accent → bright tip.
      repeat(3) { ring ->
        val local = ((p - ring * 0.12f) / 0.72f).coerceIn(0f, 1f)
        if (local <= 0f || local >= 1f) return@repeat
        drawCircle(
          color = burstColors[ring].copy(alpha = (1f - local) * 0.55f),
          radius = 28.dp.toPx() + (maxRadius - 28.dp.toPx()) * easeOutCubic(local),
          center = center,
          style = Stroke(width = (9f * (1f - local) + 1.5f).dp.toPx(), cap = StrokeCap.Round),
        )
      }

      particles.forEach { particle ->
        val local = ((p - particle.delayFactor) / 0.68f).coerceIn(0f, 1f)
        if (local <= 0f || local >= 1f) return@forEach
        val distance = maxRadius * particle.distanceFactor * easeOutCubic(local)
        drawCircle(
          color = burstColors[particle.colorIndex].copy(alpha = 1f - local),
          radius = (particle.radiusDp * (1f - local * 0.6f)).dp.toPx(),
          center = Offset(
            x = center.x + cos(particle.angleRad) * distance,
            y = center.y + sin(particle.angleRad) * distance,
          ),
        )
      }
    }

    val cardShape = RoundedCornerShape(24.dp)
    Column(
      modifier = Modifier
        .widthIn(max = 320.dp)
        .padding(horizontal = 24.dp)
        .graphicsLayer {
          scaleX = cardScale
          scaleY = cardScale
        }
        .cardElevation(cardShape)
        .clip(cardShape)
        .background(colors.surfaceCard)
        .border(1.dp, colors.success.copy(alpha = 0.55f), cardShape)
        .clickable(
          interactionSource = remember(event.id) { MutableInteractionSource() },
          indication = null,
        ) { onDismiss(event.id) }
        .padding(horizontal = 22.dp, vertical = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(colors.success),
        )
        Text(
          text = "NEW PR · ${pr.kind.label.uppercase()}",
          style = IronSetTextStyles.Eyebrow,
          color = colors.success,
        )
      }
      Text(
        text = pr.exerciseName,
        style = MaterialTheme.typography.headlineMedium,
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "${WorkoutLogic.formatWeightWithUnit(pr.weightKg, weightUnit)} × ${pr.reps}",
        style = IronSetTextStyles.TabularTimer.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        color = colors.accent,
      )
      Text(
        text = "est. 1RM ${WorkoutLogic.formatWeightWithUnit(pr.estimated1RmKg, weightUnit)}",
        style = IronSetTextStyles.TabularSmall,
        color = colors.inkMuted,
      )
    }
  }
}
