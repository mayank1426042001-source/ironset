package com.ironset.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.ironset.app.domain.util.YouTubeUrlParser
import com.ironset.app.ui.theme.IronSetThemeTokens

@Composable
fun ExerciseThumbnail(
  exerciseName: String,
  imagePath: String?,
  videoUrl: String?,
  isCompleted: Boolean = false,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val context = LocalContext.current
  val isPreview = LocalInspectionMode.current

  val drawableRes = remember(imagePath) { ExerciseImageResolver.resolveDrawableRes(imagePath) }
  val remoteOrFile = remember(imagePath) { ExerciseImageResolver.resolveRemoteOrFileModel(imagePath) }
  val ytThumb = remember(videoUrl) { YouTubeUrlParser.thumbnailUrl(videoUrl) }
  val hasVideo = !videoUrl.isNullOrBlank()
  val hasAnyMedia = drawableRes != null || remoteOrFile != null || ytThumb != null

  Box(
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(10.dp))
      .background(if (drawableRes != null) Color(0xFFFCFCFD) else colors.surfaceElevated)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(10.dp))
      .graphicsLayer { alpha = if (isCompleted) 0.42f else 1f },
    contentAlignment = Alignment.Center,
  ) {
    when {
      drawableRes != null -> {
        if (isPreview) {
          Image(
            painter = painterResource(id = drawableRes),
            contentDescription = "$exerciseName illustration",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .padding(2.dp),
          )
        } else {
          AsyncImage(
            model = drawableRes,
            contentDescription = "$exerciseName illustration",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .padding(2.dp),
          )
        }
      }
      remoteOrFile != null || ytThumb != null -> {
        AsyncImage(
          model = ImageRequest.Builder(context)
            .data(remoteOrFile ?: ytThumb)
            .crossfade(true)
            .build(),
          contentDescription = "$exerciseName reference",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      else -> {
        Icon(
          imageVector = if (hasVideo) IronIcons.Play else IronIcons.ImageAdd,
          contentDescription = "Add image for $exerciseName",
          tint = colors.inkMuted,
          modifier = Modifier.size(16.dp),
        )
      }
    }

    if (hasVideo && hasAnyMedia) {
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(2.dp)
          .size(15.dp)
          .clip(CircleShape)
          .background(Color(0xDD000000)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = IronIcons.Play,
          contentDescription = "Has tutorial video",
          tint = Color.White,
          modifier = Modifier.size(8.dp),
        )
      }
    }
  }
}
