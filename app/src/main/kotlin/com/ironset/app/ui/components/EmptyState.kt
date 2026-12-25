package com.ironset.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ironset.app.ui.theme.IronSetThemeTokens

/**
 * Shared empty state: accentSoft icon medallion, Space Grotesk headline
 * (titleLarge), one-line inkSecondary caption. Matches the hand-rolled
 * empty/rest cards in UnifiedWorkoutScreen so every empty surface in the
 * app speaks the same language.
 *
 * [compact] shrinks the medallion and padding for in-card / in-sheet use.
 * Callers that need a CTA render it below this block, keeping their own
 * callbacks — this component deliberately owns no actions.
 */
@Composable
fun EmptyState(
  icon: ImageVector,
  headline: String,
  caption: String,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val colors = IronSetThemeTokens.colors
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(
        horizontal = 24.dp,
        vertical = if (compact) 20.dp else 32.dp,
      ),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .size(if (compact) 48.dp else 56.dp)
        .clip(CircleShape)
        .background(colors.accentSoft),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(if (compact) 22.dp else 26.dp),
      )
    }
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = headline,
      style = MaterialTheme.typography.titleLarge,
      color = colors.inkPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = caption,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.inkSecondary,
      textAlign = TextAlign.Center,
    )
  }
}
