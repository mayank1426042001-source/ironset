package com.ironset.app.ui.editor

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.ironset.app.data.repository.ExerciseLibraryCatalog
import com.ironset.app.data.repository.LibraryExercise
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.domain.model.MuscleGroup
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.domain.util.YouTubeUrlParser
import com.ironset.app.ui.auth.CleanInputField
import com.ironset.app.ui.components.ExerciseLibrarySheet
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetTheme
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.io.File

@Composable
fun ExerciseEditorScreen(
  viewModel: ExerciseEditorViewModel,
  weightUnit: WeightUnit,
  onNavigateBack: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.onImagePicked(uri)
    }
  }

  ExerciseEditorContent(
    uiState = uiState,
    weightUnit = weightUnit,
    onNavigateBack = onNavigateBack,
    onNameChange = viewModel::onNameChange,
    onMuscleGroupChange = viewModel::onMuscleGroupChange,
    onSetsChange = viewModel::onSetsChange,
    onRepsChange = viewModel::onRepsChange,
    onTargetRirChange = viewModel::onTargetRirChange,
    onRestSecondsChange = viewModel::onRestSecondsChange,
    onDefaultWeightChange = viewModel::onDefaultWeightChange,
    onPickImage = {
      photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    },
    onRemoveImage = viewModel::onRemoveImage,
    onVideoUrlChange = viewModel::onVideoUrlChange,
    onAltNameChange = viewModel::onAltNameChange,
    onAltVideoUrlChange = viewModel::onAltVideoUrlChange,
    onTestVideoUrl = { raw ->
      val normalized = YouTubeUrlParser.normalizeUrl(raw) ?: return@ExerciseEditorContent
      try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
      } catch (_: Exception) {
        Toast.makeText(context, "Could not open video link", Toast.LENGTH_SHORT).show()
      }
    },
    onNotesChange = viewModel::onNotesChange,
    onApplyLibraryExercise = viewModel::applyLibraryExercise,
    onSave = { viewModel.save(onSaved = onNavigateBack) },
    onDelete = { viewModel.delete(onDeleted = onNavigateBack) },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditorContent(
  uiState: ExerciseEditorUiState,
  weightUnit: WeightUnit,
  onNavigateBack: () -> Unit,
  onNameChange: (String) -> Unit,
  onMuscleGroupChange: (MuscleGroup) -> Unit,
  onSetsChange: (Int) -> Unit,
  onRepsChange: (Int) -> Unit,
  onTargetRirChange: (Int) -> Unit,
  onRestSecondsChange: (Int) -> Unit,
  onDefaultWeightChange: (String) -> Unit,
  onPickImage: () -> Unit,
  onRemoveImage: () -> Unit,
  onVideoUrlChange: (String) -> Unit,
  onAltNameChange: (String) -> Unit,
  onAltVideoUrlChange: (String) -> Unit,
  onTestVideoUrl: (String) -> Unit,
  onNotesChange: (String) -> Unit,
  onApplyLibraryExercise: (LibraryExercise) -> Unit,
  onSave: () -> Unit,
  onDelete: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val context = LocalContext.current
  val scrollState = rememberScrollState()
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var showLibrarySheet by remember { mutableStateOf(false) }
  var showNameSuggestions by remember { mutableStateOf(false) }
  val matchingExercises = remember(uiState.name) {
    val q = uiState.name.trim()
    if (q.isEmpty()) emptyList() else ExerciseLibraryCatalog.search(q, null)
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .imePadding(),
    ) {
      // Minimal Black Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable { onNavigateBack() },
          contentAlignment = Alignment.Center,
        ) {
          Icon(IronIcons.ArrowBack, contentDescription = "Back", tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
        }

        Spacer(modifier = Modifier.width(6.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (uiState.isEditMode) "Edit exercise" else "New exercise",
            style = MaterialTheme.typography.titleLarge,
            color = colors.inkPrimary,
          )
          if (uiState.dayLabel.isNotBlank()) {
            Text(
              text = uiState.dayLabel,
              style = MaterialTheme.typography.bodySmall,
              color = colors.inkSecondary,
            )
          }
        }

        if (uiState.isEditMode) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .clickable { showDeleteConfirm = true },
            contentAlignment = Alignment.Center,
          ) {
            Icon(IronIcons.Trash, contentDescription = "Delete exercise", tint = colors.danger, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
        } else {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(colors.surfaceCard)
              .border(1.dp, colors.borderSubtle, RoundedCornerShape(10.dp))
              .clickable { showLibrarySheet = true }
              .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(IronIcons.BookOpen, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(14.dp))
            Text("Library", style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
          }
          Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (uiState.isSaving) colors.primary.copy(alpha = 0.65f) else colors.primary)
            .clickable(enabled = !uiState.isSaving) { onSave() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Text(
            text = "Save",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.onPrimary,
          )
        }
      }

      if (uiState.isLoading) {
        Column(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          CircularProgressIndicator(color = colors.accent)
          Spacer(modifier = Modifier.height(14.dp))
          Text(
            text = "Loading exercise…",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
          )
        }
      } else {
        Column(
          modifier = Modifier
            .weight(1f)
            .verticalScroll(scrollState)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Card 1: Name & Muscle Group
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.surfaceCard)
              .padding(16.dp),
          ) {
            CleanInputField(
              label = "Exercise name",
              value = uiState.name,
              placeholder = "e.g. Lateral Raise",
              onValueChange = { typed ->
                showNameSuggestions = typed.trim().isNotEmpty()
                onNameChange(typed)
              },
              keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
              ),
            )

            // Live autocomplete list of all matching exercises as the user types
            AnimatedVisibility(visible = showNameSuggestions && matchingExercises.isNotEmpty()) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(top = 8.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(colors.surfaceElevated)
                  .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
                  .heightIn(max = 220.dp)
                  .verticalScroll(rememberScrollState()),
              ) {
                matchingExercises.forEachIndexed { idx, match ->
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        onApplyLibraryExercise(match)
                        showNameSuggestions = false
                      }
                      .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                      Text(
                        text = match.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.inkPrimary,
                      )
                      val repStr = if (match.repRangeMin == match.repRangeMax) "${match.repRangeMax}" else "${match.repRangeMin}–${match.repRangeMax}"
                      Text(
                        text = "${match.muscleGroup.label} · ${match.defaultSets}×$repStr · ${match.equipment}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary,
                      )
                    }
                    Text(
                      text = "Use",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = colors.accent,
                    )
                  }
                  if (idx < matchingExercises.lastIndex) {
                    HorizontalDivider(color = colors.divider, thickness = 1.dp)
                  }
                }
              }
            }

            AnimatedVisibility(visible = uiState.errorMessage != null) {
              Text(
                text = uiState.errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger,
                modifier = Modifier.padding(top = 6.dp),
              )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text("Muscle group", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(7.dp),
              verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
              MuscleGroup.entries.forEach { group ->
                val selected = group == uiState.muscleGroup
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) colors.primary else colors.surfaceElevated)
                    .clickable { onMuscleGroupChange(group) }
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                ) {
                  Text(
                    text = group.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.onPrimary else colors.inkSecondary,
                  )
                }
              }
            }
          }

          // Card 2: Sets, Reps, Default Weight & Rest Between Sets
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.surfaceCard),
          ) {
            InlineStepperRow(
              label = "Total sets",
              value = uiState.targetSets,
              onDecrement = { onSetsChange(uiState.targetSets - 1) },
              onIncrement = { onSetsChange(uiState.targetSets + 1) },
            )
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
            InlineStepperRow(
              label = "Reps per set",
              value = uiState.targetReps,
              onDecrement = { onRepsChange(uiState.targetReps - 1) },
              onIncrement = { onRepsChange(uiState.targetReps + 1) },
            )
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))

            // Target Effort (RIR 0-2)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Target effort (RIR)", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                Text("Reps in reserve per working set", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 1, 2).forEach { rir ->
                  val selected = uiState.targetRir == rir
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(if (selected) colors.primary else colors.surfaceElevated)
                      .clickable { onTargetRirChange(rir) }
                      .padding(horizontal = 12.dp, vertical = 7.dp),
                  ) {
                    Text(
                      text = "$rir",
                      style = MaterialTheme.typography.labelMedium,
                      color = if (selected) colors.onPrimary else colors.inkSecondary,
                    )
                  }
                }
              }
            }
            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Default weight", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                Text("Optional starting load (${weightUnit.label})", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
              }
              Box(
                modifier = Modifier
                  .width(86.dp)
                  .height(36.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(colors.surfaceElevated)
                  .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                if (uiState.defaultWeightInput.isEmpty()) {
                  Text(
                    text = "0 ${weightUnit.label}",
                    style = IronSetTextStyles.TabularInput,
                    color = colors.inkMuted,
                  )
                }
                BasicTextField(
                  value = uiState.defaultWeightInput,
                  onValueChange = onDefaultWeightChange,
                  singleLine = true,
                  textStyle = IronSetTextStyles.TabularInput.copy(
                    color = colors.inkPrimary,
                    textAlign = TextAlign.Center,
                  ),
                  cursorBrush = SolidColor(colors.primary),
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }

            HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))

            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Rest between sets", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  SmallCircleButton(icon = IronIcons.Minus, description = "Decrease rest", onClick = { onRestSecondsChange(uiState.restSeconds - 15) })
                  Text(
                    text = WorkoutLogic.formatRestDuration(uiState.restSeconds),
                    style = IronSetTextStyles.TabularTimer,
                    color = colors.inkPrimary,
                  )
                  SmallCircleButton(icon = IronIcons.Plus, description = "Increase rest", onClick = { onRestSecondsChange(uiState.restSeconds + 15) })
                }
              }
              Spacer(modifier = Modifier.height(12.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(30 to "30s", 45 to "45s", 60 to "1m", 90 to "90s", 120 to "2m", 180 to "3m").forEach { (seconds, chipLabel) ->
                  val selected = uiState.restSeconds == seconds
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .height(34.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(if (selected) colors.primary else colors.surfaceElevated)
                      .clickable { onRestSecondsChange(seconds) },
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = chipLabel,
                      style = MaterialTheme.typography.labelMedium,
                      color = if (selected) colors.onPrimary else colors.inkSecondary,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }

          // Card 3: Exercise Photo, Tutorial Video & Form Notes
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.surfaceCard)
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            // Exercise Photo Upload & Preview
            Column {
              Text("Exercise image", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
              Spacer(modifier = Modifier.height(8.dp))
              val drawableRes = remember(uiState.imagePath) {
                com.ironset.app.ui.components.ExerciseImageResolver.resolveDrawableRes(uiState.imagePath)
              }
              val remoteOrFile = remember(uiState.imagePath) {
                com.ironset.app.ui.components.ExerciseImageResolver.resolveRemoteOrFileModel(uiState.imagePath)
              }
              if (drawableRes != null || remoteOrFile != null) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (drawableRes != null) colors.thumbnailSurface else colors.surfaceElevated),
                ) {
                  if (drawableRes != null) {
                    Image(
                      painter = painterResource(id = drawableRes),
                      contentDescription = "Exercise illustration",
                      contentScale = ContentScale.Fit,
                      modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 6.dp, bottom = 36.dp, start = 12.dp, end = 12.dp),
                    )
                  } else if (remoteOrFile != null) {
                    AsyncImage(
                      model = ImageRequest.Builder(context)
                        .data(remoteOrFile)
                        .crossfade(true)
                        .build(),
                      contentDescription = "Exercise photo",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                  Row(
                    modifier = Modifier
                      .align(Alignment.BottomEnd)
                      .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.scrim.copy(alpha = 0.8f))
                        .clickable { onPickImage() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                      Text("Replace", style = MaterialTheme.typography.labelMedium, color = colors.onScrim)
                    }
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.danger)
                        .clickable { onRemoveImage() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                      Text("Remove", style = MaterialTheme.typography.labelMedium, color = colors.onScrim)
                    }
                  }
                }
              } else {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceElevated)
                    .clickable { onPickImage() }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(IronIcons.ImageAdd, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
                  Column {
                    Text("Add exercise photo", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                    Text("Choose from gallery · Saved offline", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
                  }
                }
              }
            }

            // Tutorial Video URL + Live YouTube Preview
            Column {
              CleanInputField(
                label = "Tutorial video link",
                value = uiState.videoUrl,
                placeholder = "https://youtube.com/watch?v=...",
                onValueChange = onVideoUrlChange,
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Uri,
                  imeAction = ImeAction.Next,
                ),
                trailingContent = if (uiState.videoUrl.isNotBlank()) {
                  {
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceElevated)
                        .clickable { onTestVideoUrl(uiState.videoUrl) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                      Text("Open", style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
                    }
                  }
                } else null,
              )

              val ytThumb = uiState.youtubeThumbnailUrl
              AnimatedVisibility(visible = ytThumb != null) {
                if (ytThumb != null) {
                  Box(
                    modifier = Modifier
                      .padding(top = 10.dp)
                      .fillMaxWidth()
                      .aspectRatio(16f / 9f)
                      .clip(RoundedCornerShape(12.dp))
                      .background(colors.surfaceDoneRow)
                      .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                      .clickable { onTestVideoUrl(uiState.videoUrl) },
                  ) {
                    AsyncImage(
                      model = ImageRequest.Builder(context)
                        .data(ytThumb)
                        .crossfade(true)
                        .build(),
                      contentDescription = "YouTube preview",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                      modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(IronIcons.Play, contentDescription = "Watch tutorial", tint = colors.onPrimary, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }

            CleanInputField(
              label = "Alternative movement (for quick Swap)",
              value = uiState.altName,
              placeholder = "e.g. Cable Lateral Raise",
              onValueChange = onAltNameChange,
              keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
              ),
            )

            CleanInputField(
              label = "Alternative tutorial link (optional)",
              value = uiState.altVideoUrl,
              placeholder = "https://youtube.com/watch?v=...",
              onValueChange = onAltVideoUrlChange,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next,
              ),
            )

            CleanInputField(
              label = "Notes",
              value = uiState.notes,
              placeholder = "Form cues, bench angle, tempo...",
              onValueChange = onNotesChange,
              singleLine = false,
              minLines = 3,
              keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Default,
              ),
            )
          }

          Spacer(modifier = Modifier.height(6.dp))

          // Bottom Save CTA
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (uiState.isSaving) colors.primary.copy(alpha = 0.65f) else colors.primary)
              .clickable(enabled = !uiState.isSaving) { onSave() },
            contentAlignment = Alignment.Center,
          ) {
            if (uiState.isSaving) {
              CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
              Text(
                text = if (uiState.isEditMode) "Save changes" else "Save exercise",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onPrimary,
              )
            }
          }

          Spacer(modifier = Modifier.height(20.dp))
        }
      }
    }
    }
  }

  if (showLibrarySheet) {
    ExerciseLibrarySheet(
      title = "Pick from library",
      actionLabel = "Use",
      onSelect = onApplyLibraryExercise,
      onDismiss = { showLibrarySheet = false },
    )
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = colors.surfaceCard,
      titleContentColor = colors.inkPrimary,
      textContentColor = colors.inkSecondary,
      title = { Text("Delete exercise?", style = MaterialTheme.typography.titleLarge) },
      text = { Text("This removes \"${uiState.name}\" and all logged sets from this day.") },
      confirmButton = {
        TextButton(onClick = {
          showDeleteConfirm = false
          onDelete()
        }) {
          Text("Delete", color = colors.danger, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("Cancel", color = colors.inkSecondary)
        }
      },
    )
  }
}

@Composable
private fun InlineStepperRow(
  label: String,
  value: Int,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.titleSmall,
      color = colors.inkPrimary,
      modifier = Modifier.weight(1f),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SmallCircleButton(icon = IronIcons.Minus, description = "Decrease $label", onClick = onDecrement)
      Text(
        text = value.toString(),
        style = IronSetTextStyles.TabularTimer,
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(34.dp),
      )
      SmallCircleButton(icon = IronIcons.Plus, description = "Increase $label", onClick = onIncrement)
    }
  }
}

@Composable
private fun SmallCircleButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  description: String,
  onClick: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Box(
    modifier = Modifier
      .size(32.dp)
      .clip(CircleShape)
      .background(colors.surfaceElevated)
      .clickable { onClick() },
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = description, tint = colors.inkPrimary, modifier = Modifier.size(15.dp))
  }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ExerciseEditorPreview() {
  IronSetTheme(themeMode = AppThemeMode.DARK) {
    ExerciseEditorContent(
      uiState = ExerciseEditorUiState(
        dayLabel = "Thursday · Push",
        name = "Lateral Raise",
        muscleGroup = MuscleGroup.SHOULDERS,
        targetSets = 4,
        targetReps = 15,
        restSeconds = 60,
        defaultWeightInput = "10",
        videoUrl = "https://youtu.be/3VcKaXpzqRo",
        notes = "Lead with elbows, slight lean forward.",
      ),
      weightUnit = WeightUnit.KG,
      onNavigateBack = {},
      onNameChange = {},
      onMuscleGroupChange = {},
      onSetsChange = {},
      onRepsChange = {},
      onTargetRirChange = {},
      onRestSecondsChange = {},
      onDefaultWeightChange = {},
      onPickImage = {},
      onRemoveImage = {},
      onVideoUrlChange = {},
      onAltNameChange = {},
      onAltVideoUrlChange = {},
      onTestVideoUrl = {},
      onNotesChange = {},
      onApplyLibraryExercise = {},
      onSave = {},
      onDelete = {},
    )
  }
}
