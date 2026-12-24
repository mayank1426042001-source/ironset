package com.ironset.app.ui.components

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ironset.app.data.repository.ExerciseLibraryCatalog
import com.ironset.app.data.repository.LibraryExercise
import com.ironset.app.domain.model.MuscleGroup
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.theme.IronSetThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseLibrarySheet(
  title: String = "Exercise library",
  actionLabel: String = "Add",
  onSelect: (LibraryExercise) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }
  var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }

  val filtered = remember(query, selectedMuscle) {
    ExerciseLibraryCatalog.search(query, selectedMuscle)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surfaceCard,
    contentColor = colors.inkPrimary,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(vertical = 12.dp)
          .width(36.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(colors.borderStrong),
      )
    },
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.86f)
        .navigationBarsPadding(),
    ) {
      // Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.inkPrimary)
          Text(
            text = "${filtered.size} of ${ExerciseLibraryCatalog.allExercises.size} movements",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
          )
        }
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(colors.surfaceElevated)
            .clickable { onDismiss() },
          contentAlignment = Alignment.Center,
        ) {
          Icon(IronIcons.Close, contentDescription = "Close library", tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Search Box
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .height(44.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.surfaceElevated)
          .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(IronIcons.Search, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (query.isEmpty()) {
            Text(
              text = "Search by name, muscle, or equipment...",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.inkMuted,
            )
          }
          BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.inkPrimary),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (query.isNotEmpty()) {
          Box(
            modifier = Modifier
              .size(24.dp)
              .clip(CircleShape)
              .clickable { query = "" },
            contentAlignment = Alignment.Center,
          ) {
            Icon(IronIcons.Close, contentDescription = "Clear search", tint = colors.inkMuted, modifier = Modifier.size(13.dp))
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Muscle Group Filter Pills
      LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        item(key = "all", contentType = "filter") {
          val active = selectedMuscle == null
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(9.dp))
              .background(if (active) colors.primary else colors.surfaceElevated)
              .clickable { selectedMuscle = null }
              .padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Text(
              text = "All",
              style = MaterialTheme.typography.labelMedium,
              color = if (active) colors.onPrimary else colors.inkSecondary,
            )
          }
        }
        items(MuscleGroup.entries, key = { it.name }, contentType = { "filter" }) { group ->
          val active = selectedMuscle == group
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(9.dp))
              .background(if (active) colors.primary else colors.surfaceElevated)
              .clickable { selectedMuscle = if (active) null else group }
              .padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Text(
              text = group.label,
              style = MaterialTheme.typography.labelMedium,
              color = if (active) colors.onPrimary else colors.inkSecondary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Results List
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (filtered.isEmpty()) {
          item(key = "empty", contentType = "empty") {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 36.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "No matching exercises found.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
              )
            }
          }
        } else {
          items(filtered, key = { it.name }, contentType = { "exercise" }) { item ->
            LibraryExerciseRow(
              item = item,
              actionLabel = actionLabel,
              onClick = {
                onSelect(item)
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
private fun LibraryExerciseRow(
  item: LibraryExercise,
  actionLabel: String,
  onClick: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val drawableRes = remember(item.imagePath) {
    ExerciseImageResolver.resolveDrawableRes(item.imagePath)
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(colors.surfaceElevated)
      .clickable { onClick() }
      .padding(horizontal = 12.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (drawableRes != null) {
      val isPreview = LocalInspectionMode.current
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFFFCFCFD)),
        contentAlignment = Alignment.Center,
      ) {
        if (isPreview) {
          Image(
            painter = painterResource(id = drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .padding(3.dp),
          )
        } else {
          AsyncImage(
            model = drawableRes,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .padding(3.dp),
          )
        }
      }
    } else {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(colors.surfaceCard)
          .border(1.dp, colors.borderSubtle, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = item.muscleGroup.label.take(2).uppercase(),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = colors.inkSecondary,
        )
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = item.name,
        style = MaterialTheme.typography.titleSmall,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      val repLabel = if (item.repRangeMin == item.repRangeMax) "${item.repRangeMax}" else "${item.repRangeMin}–${item.repRangeMax}"
      val restLabel = if (item.restSeconds > 0) " · ${WorkoutLogic.formatRestChip(item.restSeconds)}" else ""
      Text(
        text = "${item.muscleGroup.label} · ${item.defaultSets} × $repLabel$restLabel · ${item.equipment}",
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.width(8.dp))

    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(colors.surfaceCard)
        .border(1.dp, colors.borderSubtle, RoundedCornerShape(8.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
      Text(
        text = actionLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = colors.inkPrimary,
      )
    }
  }
}
