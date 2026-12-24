package com.ironset.app.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Shared motion language for IronSet.
 *
 * Springs drive anything the user touches or toggles (press feedback, pill
 * slides, completion pops) so motion stays interruptible and physical.
 * Tweens drive fades and color transitions where a fixed duration reads
 * cleaner. Durations match the values the UI already used ad-hoc
 * (140–300ms, mostly 180–200ms) so token swaps don't change the feel.
 */
object IronMotion {
  /** Quick settle with a hint of overshoot — pill slides, icon/check pops. */
  fun <T> snappySpring(): SpringSpec<T> = spring(
    dampingRatio = 0.75f,
    stiffness = 650f,
  )

  /** Calm, no overshoot — progress values and large-surface movement. */
  fun <T> smoothSpring(): SpringSpec<T> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
  )

  /** Soft and slow — ambient movement that should never demand attention. */
  fun <T> gentleSpring(): SpringSpec<T> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessLow,
  )

  /** Fast press-in, springy release with slight overshoot past 1f. */
  fun <T> pressSpring(): SpringSpec<T> = spring(
    dampingRatio = 0.65f,
    stiffness = 900f,
  )

  /** Exits and small fades. */
  fun <T> fastTween(): TweenSpec<T> = tween(
    durationMillis = 160,
    easing = FastOutSlowInEasing,
  )

  /** Default fade / color transition. */
  fun <T> standardTween(): TweenSpec<T> = tween(
    durationMillis = 200,
    easing = FastOutSlowInEasing,
  )

  /** Slower sweeps — strikethroughs, card-level color changes. */
  fun <T> slowTween(): TweenSpec<T> = tween(
    durationMillis = 280,
    easing = FastOutSlowInEasing,
  )
}

/**
 * Scales the element down while pressed and springs back on release.
 *
 * Pass the same [interactionSource] to the element's `clickable` (with
 * `indication = null`) so the scale replaces the ripple as press feedback.
 */
fun Modifier.pressScale(
  interactionSource: MutableInteractionSource,
  pressedScale: Float = 0.97f,
): Modifier = composed {
  val isPressed by interactionSource.collectIsPressedAsState()
  val scaleState = animateFloatAsState(
    targetValue = if (isPressed) pressedScale else 1f,
    animationSpec = IronMotion.pressSpring(),
    label = "pressScale",
  )
  graphicsLayer {
    scaleX = scaleState.value
    scaleY = scaleState.value
  }
}

/** Light tick for selection changes (tab switch, day switch, un-complete). */
fun HapticFeedback.tick() {
  performHapticFeedback(HapticFeedbackType.TextHandleMove)
}

/** Firm confirm for completed actions (set done, rest timer finished). */
fun HapticFeedback.confirm() {
  performHapticFeedback(HapticFeedbackType.LongPress)
}
