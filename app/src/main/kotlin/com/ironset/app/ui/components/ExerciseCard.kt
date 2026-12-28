package com.ironset.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.ironset.app.data.local.entity.ExerciseSetEntity
import com.ironset.app.data.local.entity.ExerciseWithSets
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.SetTagType
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.domain.util.YouTubeUrlParser
import com.ironset.app.ui.theme.IronMotion
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import com.ironset.app.ui.theme.confirm
import com.ironset.app.ui.theme.pressScale
import com.ironset.app.ui.theme.tick

/**
 * Notion-style animated strikethrough text:
 * Draws a horizontal line smoothly sweeping left-to-right across each line while dimming text.
 */
@Composable
fun NotionStrikeText(
  text: String,
  struck: Boolean,
  style: TextStyle,
  activeColor: Color,
  struckColor: Color,
  maxLines: Int = 2,
  modifier: Modifier = Modifier,
) {
  val strikeProgressState = animateFloatAsState(
    targetValue = if (struck) 1f else 0f,
    animationSpec = IronMotion.slowTween(),
    label = "notionStrikeLine",
  )
  val textColor by animateColorAsState(
    targetValue = if (struck) struckColor else activeColor,
    animationSpec = IronMotion.slowTween(),
    label = "notionStrikeColor",
  )
  var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

  Text(
    text = text,
    style = style,
    color = textColor,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
    onTextLayout = { layoutResult = it },
    modifier = modifier.drawWithContent {
      drawContent()
      val layout = layoutResult ?: return@drawWithContent
      val progress = strikeProgressState.value
      if (progress > 0.01f) {
        val strokePx = 1.5.dp.toPx()
        for (line in 0 until layout.lineCount) {
          val left = layout.getLineLeft(line)
          val right = layout.getLineRight(line)
          val top = layout.getLineTop(line)
          val bottom = layout.getLineBottom(line)
          val centerY = top + (bottom - top) * 0.54f
          val currentEnd = left + (right - left) * progress
          drawLine(
            color = textColor,
            start = Offset(left, centerY),
            end = Offset(currentEnd, centerY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
          )
        }
      }
    },
  )
}

@Composable
fun NotionCheckbox(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  contentDescription: String,
  modifier: Modifier = Modifier,
  locked: Boolean = false,
) {
  val colors = IronSetThemeTokens.colors
  val bgColor by animateColorAsState(
    targetValue = if (checked) colors.accentSoft else Color.Transparent,
    animationSpec = IronMotion.standardTween(),
    label = "cbBg",
  )
  val borderColor by animateColorAsState(
    targetValue = if (checked) colors.accent.copy(alpha = 0.55f) else colors.borderStrong,
    animationSpec = IronMotion.standardTween(),
    label = "cbBorder",
  )
  val checkScaleState = animateFloatAsState(
    targetValue = if (checked) 1f else 0.4f,
    animationSpec = IronMotion.snappySpring(),
    label = "cbCheckScale",
  )
  val checkAlphaState = animateFloatAsState(
    targetValue = if (checked) 1f else 0f,
    animationSpec = IronMotion.fastTween(),
    label = "cbAlpha",
  )
  val interactionSource = remember { MutableInteractionSource() }

  Box(
    modifier = modifier
      .size(44.dp)
      .graphicsLayer { alpha = if (locked) 0.35f else 1f }
      .pressScale(interactionSource, pressedScale = 0.88f)
      .clip(RoundedCornerShape(10.dp))
      .clickable(interactionSource = interactionSource, indication = null) { onCheckedChange(!checked) },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(24.dp)
        .clip(RoundedCornerShape(7.dp))
        .background(bgColor)
        .border(width = 1.25.dp, color = borderColor, shape = RoundedCornerShape(7.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = IronIcons.Check,
        contentDescription = contentDescription,
        tint = colors.accent,
        modifier = Modifier
          .size(14.dp)
          .graphicsLayer {
            alpha = checkAlphaState.value
            scaleX = checkScaleState.value
            scaleY = checkScaleState.value
          },
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExerciseCard(
  item: ExerciseWithSets,
  weightUnit: WeightUnit,
  isDeloadWeek: Boolean,
  isExpanded: Boolean,
  isDragging: Boolean,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onToggleExpand: () -> Unit,
  onToggleExerciseComplete: (Boolean) -> Unit,
  onToggleSetComplete: (ExerciseSetEntity, Boolean) -> Unit,
  onToggleSetWarmup: (Long) -> Unit,
  onAddWarmupSet: () -> Unit,
  onSwapAlternative: () -> Unit,
  onUpdateRir: (Int) -> Unit,
  onCycleSupersetGroup: () -> Unit = {},
  onUpdateSetMetrics: (setId: Long, weightKg: Double?, reps: Int?) -> Unit,
  onAddSet: () -> Unit,
  onRemoveSet: (Long) -> Unit,
  onPickExerciseImage: () -> Unit,
  onWatchTutorial: (String) -> Unit,
  onEditExercise: () -> Unit,
  onDeleteExercise: () -> Unit = {},
  onLongPressExercise: () -> Unit = {},
  onStartRestTimer: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onDragStart: () -> Unit,
  onDragDelta: (Float) -> Unit,
  onDragEnd: () -> Unit,
  // First incomplete exercise of the day — gets the luminous border so the
  // current lift is unmistakable while scanning the list mid-workout.
  isCurrentExercise: Boolean = false,
  completionLocked: Boolean = false,
  sessionKey: String = "",
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val context = LocalContext.current
  val exercise = item.exercise
  val sets = item.sortedSets

  val cardBg by animateColorAsState(
    targetValue = when {
      isDragging -> colors.surfaceElevated
      exercise.isCompleted -> colors.surfaceDoneRow
      isCurrentExercise -> colors.glassLiftActiveBg
      else -> colors.surfaceCard
    },
    animationSpec = IronMotion.slowTween(),
    label = "exCardBg",
  )

  val hasSuperset = !exercise.supersetGroupId.isNullOrBlank()
  val borderColor by animateColorAsState(
    targetValue = when {
      isDragging -> colors.primary
      hasSuperset && !exercise.isCompleted -> colors.accent.copy(alpha = 0.5f)
      isCurrentExercise && !exercise.isCompleted -> colors.accent.copy(alpha = 0.45f)
      isExpanded && !exercise.isCompleted -> colors.borderSubtle
      else -> Color.Transparent
    },
    animationSpec = IronMotion.slowTween(),
    label = "exCardBorder",
  )

  val metaColor by animateColorAsState(
    targetValue = if (exercise.isCompleted) colors.inkMuted else colors.inkSecondary,
    animationSpec = IronMotion.slowTween(),
    label = "exMetaColor",
  )

  val drawableRes = remember(exercise.imagePath) {
    ExerciseImageResolver.resolveDrawableRes(exercise.imagePath)
  }
  val remoteOrFile = remember(exercise.imagePath) {
    ExerciseImageResolver.resolveRemoteOrFileModel(exercise.imagePath)
  }
  val hasCustomOrBundledPhoto = drawableRes != null || remoteOrFile != null
  val ytThumb = remember(exercise.videoUrl) { YouTubeUrlParser.thumbnailUrl(exercise.videoUrl) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      // Light-theme depth; lifts higher while dragging. No-op in dark.
      .cardElevation(
        shape = RoundedCornerShape(20.dp),
        elevation = if (isDragging) 12.dp else 6.dp,
      )
      .clip(RoundedCornerShape(20.dp))
      .background(cardBg)
      .then(
        if (borderColor != Color.Transparent) {
          Modifier.border(1.dp, borderColor, RoundedCornerShape(20.dp))
        } else {
          Modifier
        },
      ),
  ) {
    // Notion-style Exercise Row Header (Tap to expand, Hold for Modify / Change / Delete sheet)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = { onToggleExpand() },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongPressExercise()
          },
        )
        .padding(start = 8.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Subtle drag handle
      Box(
        modifier = Modifier
          .size(width = 24.dp, height = 48.dp)
          .pointerInput(exercise.id) {
            detectDragGesturesAfterLongPress(
              onDragStart = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onDragStart()
              },
              onDrag = { change, dragAmount ->
                change.consume()
                onDragDelta(dragAmount.y)
              },
              onDragEnd = { onDragEnd() },
              onDragCancel = { onDragEnd() },
            )
          },
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = IronIcons.DragHandle,
          contentDescription = "Reorder ${exercise.name}",
          tint = if (isDragging) colors.primary else colors.inkMuted.copy(alpha = 0.6f),
          modifier = Modifier.size(14.dp),
        )
      }

      // Notion Checkbox
      NotionCheckbox(
        checked = exercise.isCompleted,
        locked = completionLocked,
        onCheckedChange = { done ->
          if (!completionLocked && done) haptic.confirm() else haptic.tick()
          onToggleExerciseComplete(done)
        },
        contentDescription = if (exercise.isCompleted) "Mark ${exercise.name} incomplete" else "Mark ${exercise.name} done",
      )

      Spacer(modifier = Modifier.width(4.dp))

      // Title with smooth sweeping Notion strikethrough + metadata + Superset & Double-Progression badges
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (hasSuperset) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(colors.accentSoft)
                .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
              Text(
                text = "SS ${exercise.supersetGroupId}",
                style = IronSetTextStyles.TabularSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.accent,
              )
            }
          }
          NotionStrikeText(
            text = exercise.name,
            struck = exercise.isCompleted,
            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = (-0.3).sp),
            activeColor = colors.inkPrimary,
            struckColor = colors.inkMuted,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
        Spacer(modifier = Modifier.height(3.dp))
        val setsLabel = if (isDeloadWeek) "${item.deloadWorkingSetTarget()} deload" else "${exercise.targetSets}"
        val repRange = if (exercise.repRangeMin < exercise.repRangeMax) {
          "${exercise.repRangeMin}–${exercise.repRangeMax}"
        } else {
          "${exercise.targetReps}"
        }
        val metaParts = buildList {
          add(exercise.muscleGroup)
          add("$setsLabel × $repRange")
          if (exercise.restSeconds > 0) add("${WorkoutLogic.formatRestChip(exercise.restSeconds)} rest")
          // Live set progress so a collapsed card still reads at a glance
          if (!exercise.isCompleted && item.completedSetsCount > 0 && item.workingSets.isNotEmpty()) {
            add("${item.completedSetsCount}/${item.workingSets.size} sets")
          }
        }
        Text(
          text = metaParts.joinToString(" · "),
          style = MaterialTheme.typography.bodySmall,
          color = metaColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        // Smart Double-Progression Cue (when all working sets hit top of rep range!)
        if (item.isReadyToProgressWeight && !isDeloadWeek) {
          Spacer(modifier = Modifier.height(4.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(colors.accentSoft)
              .padding(horizontal = 7.dp, vertical = 2.dp),
          ) {
            Text(
              text = "↑ Ready for ${WorkoutLogic.suggestedDoubleProgressionBump(weightUnit)}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = colors.accent,
            )
          }
        } else if (isDeloadWeek && !exercise.isCompleted) {
          Spacer(modifier = Modifier.height(4.dp))
          val deloadWeightHint = item.lastBestSummary?.let { (lastKg, _) ->
            " · Try ${WorkoutLogic.formatWeightWithUnit(WorkoutLogic.deloadWeightKg(lastKg), weightUnit)}"
          }.orEmpty()
          Text(
            text = "Deload: ${item.deloadWorkingSetTarget()} sets · −15% load$deloadWeightHint",
            style = MaterialTheme.typography.labelSmall,
            color = colors.warning,
          )
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      // Compact Exercise Image / Video Thumbnail
      ExerciseThumbnail(
        exerciseName = exercise.name,
        imagePath = exercise.imagePath,
        videoUrl = exercise.videoUrl,
        isCompleted = exercise.isCompleted,
        size = 48.dp,
        modifier = Modifier.clickable {
          if (!hasCustomOrBundledPhoto && exercise.videoUrl.isNullOrBlank()) {
            onPickExerciseImage()
          } else {
            onToggleExpand()
          }
        },
      )
    }

    // Expanded Body: Image Slot + Action Strip (Rest, Swap, RIR, Edit) + Notes + Warmup/Working Set Table
    AnimatedVisibility(
      visible = isExpanded,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Dedicated Exercise Image / Media Reference Slot
        val asyncMedia: Any? = remoteOrFile ?: ytThumb
        if (drawableRes != null || asyncMedia != null) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(186.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(if (drawableRes != null) colors.thumbnailSurface else colors.surfaceElevated)
              .clickable {
                if (!exercise.videoUrl.isNullOrBlank() && !hasCustomOrBundledPhoto) {
                  onWatchTutorial(exercise.videoUrl)
                } else {
                  onPickExerciseImage()
                }
              },
          ) {
            if (drawableRes != null) {
              val isPreview = LocalInspectionMode.current
              if (isPreview) {
                Image(
                  painter = painterResource(id = drawableRes),
                  contentDescription = "${exercise.name} form illustration",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 6.dp, bottom = 36.dp, start = 12.dp, end = 12.dp)
                    .graphicsLayer { alpha = if (exercise.isCompleted) 0.5f else 1f },
                )
              } else {
                AsyncImage(
                  model = drawableRes,
                  contentDescription = "${exercise.name} form illustration",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 6.dp, bottom = 36.dp, start = 12.dp, end = 12.dp)
                    .graphicsLayer { alpha = if (exercise.isCompleted) 0.5f else 1f },
                )
              }
            } else if (asyncMedia != null) {
              AsyncImage(
                model = ImageRequest.Builder(context)
                  .data(asyncMedia)
                  .crossfade(true)
                  .build(),
                contentDescription = "${exercise.name} form reference",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer { alpha = if (exercise.isCompleted) 0.5f else 1f },
              )
            }

            Row(
              modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(colors.scrim.copy(alpha = 0.851f))
                  .clickable { onPickExerciseImage() }
                  .padding(horizontal = 10.dp, vertical = 5.dp),
              ) {
                Text(
                  text = if (hasCustomOrBundledPhoto) "Change photo" else "Add photo",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.onScrim,
                )
              }

              if (!exercise.videoUrl.isNullOrBlank()) {
                Row(
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.scrim.copy(alpha = 0.902f))
                    .clickable { onWatchTutorial(exercise.videoUrl) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(IronIcons.Play, contentDescription = null, tint = colors.onScrim, modifier = Modifier.size(10.dp))
                  Text("Watch tutorial", style = MaterialTheme.typography.labelSmall, color = colors.onScrim)
                }
              }
            }
          }
        } else {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.surfaceElevated)
              .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
              .clickable { onPickExerciseImage() }
              .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(IronIcons.ImageAdd, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Add exercise image", style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
              Text("Tap to attach a form reference photo", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
            }
            if (!exercise.videoUrl.isNullOrBlank()) {
              Row(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(colors.primary)
                  .clickable { onWatchTutorial(exercise.videoUrl) }
                  .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(IronIcons.Play, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(10.dp))
                Text("Tutorial", style = MaterialTheme.typography.labelSmall, color = colors.onPrimary)
              }
            }
          }
        }

        // Edit & Delete buttons directly below the exercise image
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(colors.surfaceElevated)
              .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
              .clickable { onEditExercise() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = IronIcons.Edit,
              contentDescription = "Edit exercise",
              tint = colors.inkPrimary,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Edit",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = colors.inkPrimary,
            )
          }

          Row(
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(colors.dangerSoft)
              .border(1.dp, colors.danger.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
              .clickable { onDeleteExercise() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = IronIcons.Trash,
              contentDescription = "Delete exercise",
              tint = colors.danger,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Delete",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = colors.danger,
            )
          }
        }

        // Quick Action Strip: Rest Timer, RIR cycler, Superset, Alternative Swap
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (exercise.restSeconds > 0) {
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceElevated)
                .clickable { onStartRestTimer() }
                .padding(horizontal = 11.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(IronIcons.Timer, contentDescription = "Start rest timer", tint = colors.inkSecondary, modifier = Modifier.size(13.dp))
              Text(WorkoutLogic.formatRestChip(exercise.restSeconds), style = MaterialTheme.typography.labelSmall, color = colors.inkPrimary)
            }
          }

          // Quick RIR cycler (0 -> 1 -> 2 -> 0)
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(colors.surfaceElevated)
              .clickable { onUpdateRir((exercise.targetRir + 1) % 3) }
              .padding(horizontal = 11.dp, vertical = 9.dp),
          ) {
            Text(
              text = "${exercise.targetRir} RIR",
              style = MaterialTheme.typography.labelSmall,
              color = colors.inkSecondary,
            )
          }

          // Superset / Giant-Set link cycler (Off -> SS A -> SS B -> SS C -> Off)
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(if (hasSuperset) colors.accentSoft else colors.surfaceElevated)
              .clickable { onCycleSupersetGroup() }
              .padding(horizontal = 11.dp, vertical = 9.dp),
          ) {
            Text(
              text = if (hasSuperset) "SS ${exercise.supersetGroupId}" else "Superset",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (hasSuperset) FontWeight.Bold else FontWeight.Medium,
              ),
              color = if (hasSuperset) colors.accent else colors.inkSecondary,
            )
          }

          // One-tap Alternative Machine/Exercise Swap (from PDF swap table!)
          if (!exercise.altName.isNullOrBlank()) {
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceElevated)
                .clickable { onSwapAlternative() }
                .padding(horizontal = 11.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(IronIcons.Swap, contentDescription = "Swap to ${exercise.altName}", tint = colors.inkPrimary, modifier = Modifier.size(12.dp))
              Text("Swap", style = MaterialTheme.typography.labelSmall, color = colors.inkPrimary)
            }
          }
        }

        if (!exercise.altName.isNullOrBlank()) {
          Text(
            text = "Alt available: ${exercise.altName}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted,
          )
        }

        if (!exercise.notes.isNullOrBlank()) {
          Text(
            text = exercise.notes,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
          )
        }

        // Clean Set-by-Set Logger Matrix (with W for Warm-up & 1,2,3 for Working sets)
        // Column widths mirror SetLogRow exactly: badge 30 + 6 gap, weight 68, reps 56, check 44.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("SET", style = IronSetTextStyles.Eyebrow, color = colors.inkMuted, modifier = Modifier.width(36.dp))
            Text("PREV", style = IronSetTextStyles.Eyebrow, color = colors.inkMuted, modifier = Modifier.weight(1f))
            Text(weightUnit.label.uppercase(), style = IronSetTextStyles.Eyebrow, color = colors.inkMuted, textAlign = TextAlign.Center, modifier = Modifier.width(68.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("REPS", style = IronSetTextStyles.Eyebrow, color = colors.inkMuted, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("✓", style = IronSetTextStyles.Eyebrow, color = colors.inkMuted, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
          }

          // The next set to perform — highlighted so it's findable at arm's length
          val currentSetId = if (exercise.isCompleted) {
            null
          } else {
            sets.firstOrNull { !it.isCompleted }?.id
          }
          var workingCounter = 0
          sets.forEach { set ->
            val setTag = SetTagType.from(set.setType, set.isWarmup)
            val displayBadge = when (setTag) {
              SetTagType.WARMUP -> "W"
              SetTagType.DROPSET -> {
                workingCounter++
                "D"
              }
              SetTagType.FAILURE -> {
                workingCounter++
                "F"
              }
              SetTagType.WORKING -> (++workingCounter).toString()
            }
            SetLogRow(
              set = set,
              setTag = setTag,
              badgeText = displayBadge,
              defaultReps = if (set.isWarmup) exercise.repRangeMin else exercise.targetReps,
              weightUnit = weightUnit,
              sessionKey = sessionKey,
              isCurrent = !completionLocked && set.id == currentSetId,
              completionLocked = completionLocked,
              onToggleWarmup = { onToggleSetWarmup(set.id) },
              onUpdateMetrics = { wKg, reps -> onUpdateSetMetrics(set.id, wKg, reps) },
              onToggleDone = { checked ->
                if (!completionLocked && checked) haptic.confirm() else haptic.tick()
                onToggleSetComplete(set, checked)
              },
            )
          }
        }

        // Bottom Card Footer (+ Add set, + Warm-up, - Remove set, Reorder)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(colors.surfaceElevated)
              .clickable { onAddSet() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(IronIcons.Plus, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text("Set", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.inkPrimary)
          }

          Box(
            modifier = Modifier
              .height(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(colors.surfaceElevated)
              .clickable { onAddWarmupSet() }
              .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text("+ W", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
          }

          if (sets.size > 1) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
                .clickable { onRemoveSet(sets.last().id) },
              contentAlignment = Alignment.Center,
            ) {
              Icon(IronIcons.Minus, contentDescription = "Remove last set", tint = colors.inkSecondary, modifier = Modifier.size(15.dp))
            }
          }

          if (canMoveUp) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
                .clickable { onMoveUp() },
              contentAlignment = Alignment.Center,
            ) {
              Icon(IronIcons.ChevronUp, contentDescription = "Move up", tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
            }
          }

          if (canMoveDown) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
                .clickable { onMoveDown() },
              contentAlignment = Alignment.Center,
            ) {
              Icon(IronIcons.ChevronDown, contentDescription = "Move down", tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SetLogRow(
  set: ExerciseSetEntity,
  setTag: SetTagType,
  badgeText: String,
  defaultReps: Int,
  weightUnit: WeightUnit,
  sessionKey: String = "",
  isCurrent: Boolean = false,
  completionLocked: Boolean = false,
  onToggleWarmup: () -> Unit,
  onUpdateMetrics: (weightKg: Double?, reps: Int?) -> Unit,
  onToggleDone: (Boolean) -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val formattedWeight = remember(sessionKey, set.id, set.weightKg, weightUnit) {
    set.weightKg?.let { WorkoutLogic.formatNumber(WorkoutLogic.kgToDisplay(it, weightUnit)) }.orEmpty()
  }
  val formattedReps = remember(sessionKey, set.id, set.reps) {
    set.reps?.toString().orEmpty()
  }

  var weightText by remember(sessionKey, set.id, weightUnit) { mutableStateOf(formattedWeight) }
  var repsText by remember(sessionKey, set.id) { mutableStateOf(formattedReps) }

  // Keep local text synced if DB state changes externally (e.g. Exercise Editor, cloud sync,
  // or synthetic index shift after deleting an exercise in a past/future week).
  LaunchedEffect(sessionKey, set.id, set.weightKg, weightUnit) {
    val localKg = weightText.toDoubleOrNull()?.let { WorkoutLogic.displayToKg(it, weightUnit) }
    val targetKg = set.weightKg
    val differs = (localKg == null) != (targetKg == null) ||
      (localKg != null && targetKg != null && kotlin.math.abs(localKg - targetKg) > 0.05)
    if (differs) {
      weightText = formattedWeight
    }
  }
  LaunchedEffect(sessionKey, set.id, set.reps) {
    if (repsText.toIntOrNull() != set.reps) {
      repsText = formattedReps
    }
  }

  val prevText = when {
    setTag == SetTagType.WARMUP -> "Warm-up"
    setTag == SetTagType.DROPSET && set.lastWeightKg == null -> "Dropset"
    setTag == SetTagType.FAILURE && set.lastWeightKg == null -> "AMRAP / Fail"
    set.lastWeightKg != null && set.lastReps != null -> {
      val tagSuffix = when (setTag) {
        SetTagType.DROPSET -> " · D"
        SetTagType.FAILURE -> " · F"
        else -> ""
      }
      "${WorkoutLogic.formatNumber(WorkoutLogic.kgToDisplay(set.lastWeightKg, weightUnit))}×${set.lastReps}$tagSuffix"
    }
    else -> "—"
  }

  // Current set glows crimson-soft; completed sets recede onto the done-row
  // surface; upcoming sets stay flat so the eye lands on "now" first.
  val rowBg by animateColorAsState(
    targetValue = when {
      isCurrent -> colors.accentSoft
      set.isCompleted -> colors.surfaceDoneRow
      else -> Color.Transparent
    },
    animationSpec = IronMotion.standardTween(),
    label = "setRowBg",
  )
  val rowBorder by animateColorAsState(
    targetValue = if (isCurrent) colors.accent.copy(alpha = 0.4f) else Color.Transparent,
    animationSpec = IronMotion.standardTween(),
    label = "setRowBorder",
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(rowBg)
      .border(1.dp, rowBorder, RoundedCornerShape(14.dp))
      .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Tappable Set Tag Badge: cycles Working (1,2,3) -> W (Warm-up) -> D (Dropset) -> F (Failure/AMRAP)
    Box(
      modifier = Modifier
        .width(30.dp)
        .height(30.dp)
        .clip(RoundedCornerShape(9.dp))
        .background(
          when {
            isCurrent -> colors.accent
            setTag == SetTagType.FAILURE -> colors.accentSoft
            setTag == SetTagType.DROPSET -> colors.surfaceElevated
            setTag == SetTagType.WARMUP -> colors.surfaceElevated
            else -> Color.Transparent
          },
        )
        .then(
          if (!isCurrent && (setTag == SetTagType.FAILURE || setTag == SetTagType.DROPSET)) {
            Modifier.border(
              1.dp,
              if (setTag == SetTagType.FAILURE) colors.accent.copy(alpha = 0.5f) else colors.borderStrong,
              RoundedCornerShape(9.dp),
            )
          } else {
            Modifier
          },
        )
        .clickable { onToggleWarmup() },
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = badgeText,
        style = IronSetTextStyles.TabularSmall.copy(
          fontSize = 13.sp,
          fontWeight = if (isCurrent || setTag == SetTagType.FAILURE || setTag == SetTagType.DROPSET) {
            FontWeight.Bold
          } else {
            FontWeight.Medium
          },
        ),
        color = when {
          isCurrent -> colors.onAccent
          set.isCompleted -> colors.inkMuted
          setTag == SetTagType.FAILURE -> colors.accent
          setTag == SetTagType.DROPSET -> colors.inkPrimary
          setTag == SetTagType.WARMUP -> colors.inkSecondary
          else -> colors.inkPrimary
        },
      )
    }

    Spacer(modifier = Modifier.width(6.dp))

    NotionStrikeText(
      text = prevText,
      struck = set.isCompleted,
      style = IronSetTextStyles.TabularSmall.copy(fontSize = 13.sp),
      // Actual previous performance reads in the cool data color; set-type
      // labels (Warm-up / Dropset / AMRAP) stay muted ink.
      activeColor = when {
        set.lastWeightKg != null && set.lastReps != null -> colors.dataSecondary
        isCurrent -> colors.inkSecondary
        else -> colors.inkMuted
      },
      struckColor = colors.inkMuted.copy(alpha = 0.6f),
      maxLines = 1,
      modifier = Modifier.weight(1f),
    )

    CompactNoirInput(
      value = weightText,
      placeholder = "0",
      keyboardType = KeyboardType.Decimal,
      isCompleted = set.isCompleted,
      onValueChange = { raw ->
        val filtered = raw.filter { it.isDigit() || it == '.' }.take(6)
        weightText = filtered
        val weightKg = filtered.toDoubleOrNull()?.let { WorkoutLogic.displayToKg(it, weightUnit) }
        val repsVal = repsText.toIntOrNull()
        onUpdateMetrics(weightKg, repsVal)
      },
      modifier = Modifier.width(68.dp),
    )

    Spacer(modifier = Modifier.width(8.dp))

    CompactNoirInput(
      value = repsText,
      placeholder = defaultReps.toString(),
      keyboardType = KeyboardType.Number,
      isCompleted = set.isCompleted,
      onValueChange = { raw ->
        val filtered = raw.filter { it.isDigit() }.take(3)
        repsText = filtered
        val weightKg = weightText.toDoubleOrNull()?.let { WorkoutLogic.displayToKg(it, weightUnit) }
        val repsVal = filtered.toIntOrNull()
        onUpdateMetrics(weightKg, repsVal)
      },
      modifier = Modifier.width(56.dp),
    )

    Spacer(modifier = Modifier.width(8.dp))

    NotionCheckbox(
      checked = set.isCompleted,
      locked = completionLocked,
      onCheckedChange = onToggleDone,
      contentDescription = if (set.isCompleted) "Set $badgeText completed" else "Complete set $badgeText",
    )
  }
}

@Composable
private fun CompactNoirInput(
  value: String,
  placeholder: String,
  keyboardType: KeyboardType,
  isCompleted: Boolean,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val strikeProgressState = animateFloatAsState(
    targetValue = if (isCompleted) 1f else 0f,
    animationSpec = IronMotion.slowTween(),
    label = "inputStrike",
  )
  val inputBg by animateColorAsState(
    targetValue = if (isCompleted) colors.surfaceDoneRow else colors.surfaceElevated,
    animationSpec = IronMotion.slowTween(),
    label = "inputBg",
  )
  val inputTextColor by animateColorAsState(
    targetValue = if (isCompleted) colors.inkMuted else colors.inkPrimary,
    animationSpec = IronMotion.slowTween(),
    label = "inputTextColor",
  )

  Box(
    modifier = modifier
      .height(44.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(inputBg)
      .drawWithContent {
        drawContent()
        val progress = strikeProgressState.value
        if (progress > 0.01f) {
          val pad = 14.dp.toPx()
          val endX = pad + (size.width - pad * 2) * progress
          drawLine(
            color = colors.inkMuted,
            start = Offset(pad, size.height / 2f),
            end = Offset(endX, size.height / 2f),
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }
      }
      .padding(horizontal = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (value.isEmpty()) {
      Text(
        text = placeholder,
        style = IronSetTextStyles.TabularInputLarge,
        color = colors.inkMuted,
        textAlign = TextAlign.Center,
      )
    }
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      textStyle = IronSetTextStyles.TabularInputLarge.copy(
        color = inputTextColor,
        textAlign = TextAlign.Center,
      ),
      cursorBrush = SolidColor(colors.primary),
      keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}
