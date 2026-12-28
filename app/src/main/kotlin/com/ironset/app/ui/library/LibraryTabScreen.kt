package com.ironset.app.ui.library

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ironset.app.data.repository.ExerciseLibraryCatalog
import com.ironset.app.data.repository.LibraryExercise
import com.ironset.app.domain.model.MuscleGroup
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.components.EmptyState
import com.ironset.app.ui.components.ExerciseImageResolver
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.cardElevation
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.home.WorkoutHomeViewModel
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun LibraryTabScreen(
  viewModel: WorkoutHomeViewModel,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  var query by remember { mutableStateOf("") }
  var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }

  val activeDisplay = uiState.activeDisplayDay
  val activeDay = activeDisplay?.dayWithExercises?.day
  val activeDayName = remember(uiState.activeDate) {
    uiState.activeDate.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
  }
  val filtered = remember(query, selectedMuscle) {
    ExerciseLibraryCatalog.search(query, selectedMuscle)
  }

  LaunchedEffect(uiState.statusMessage) {
    val message = uiState.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(message)
    viewModel.clearMessage()
  }

  val colors = IronSetThemeTokens.colors

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
          .navigationBarsPadding()
          .padding(bottom = 84.dp),
      )
    },
  ) { innerPadding ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding(),
      ) {
        // Clean Top Header with generous breathing room
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Exercise Library",
            style = MaterialTheme.typography.headlineMedium.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 28.sp,
            ),
            color = colors.inkPrimary,
          )
          Text(
            text = "${filtered.size} movements · Tap + Add to append to $activeDayName",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
          )
        }

        // Frosted Search Bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(48.dp)
            .clip(CircleShape)
            .background(colors.surfaceCard)
            .border(1.dp, colors.borderSubtle, CircleShape)
            .padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = IronIcons.Search,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
              Text(
                text = "Search exercise, muscle, or equipment...",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
              )
            }
            BasicTextField(
              value = query,
              onValueChange = { query = it },
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.inkPrimary),
              cursorBrush = SolidColor(colors.accent),
              modifier = Modifier.fillMaxWidth(),
            )
          }
          if (query.isNotEmpty()) {
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { query = "" },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = IronIcons.Close,
                contentDescription = "Clear search",
                tint = colors.inkMuted,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Muscle Filter Chips
        LazyRow(
          contentPadding = PaddingValues(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item(key = "all") {
            val active = selectedMuscle == null
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(if (active) colors.accent else colors.surfaceCard)
                .border(1.dp, if (active) colors.accent else colors.borderSubtle, CircleShape)
                .clickable { selectedMuscle = null }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
              Text(
                text = "All",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) colors.onAccent else colors.inkSecondary,
              )
            }
          }
          items(MuscleGroup.entries, key = { it.name }) { group ->
            val active = selectedMuscle == group
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(if (active) colors.accent else colors.surfaceCard)
                .border(1.dp, if (active) colors.accent else colors.borderSubtle, CircleShape)
                .clickable { selectedMuscle = if (active) null else group }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
              Text(
                text = group.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) colors.onAccent else colors.inkSecondary,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Scrollable Exercise List
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 120.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (filtered.isEmpty()) {
            item(key = "empty") {
              EmptyState(
                icon = IronIcons.Search,
                headline = "No matching exercises",
                caption = "Try a different search term or muscle group.",
                modifier = Modifier.padding(vertical = 16.dp),
              )
            }
          } else {
            items(filtered, key = { it.name }) { item ->
              LibraryTabRow(
                item = item,
                onAdd = {
                  if (activeDay != null) {
                    viewModel.quickAddFromLibrary(activeDay.id, item)
                  }
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LibraryTabRow(
  item: LibraryExercise,
  onAdd: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val drawableRes = remember(item.imagePath) {
    ExerciseImageResolver.resolveDrawableRes(item.imagePath)
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .cardElevation(shape = RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .clickable { onAdd() }
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (drawableRes != null) {
      val isPreview = LocalInspectionMode.current
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.thumbnailSurface),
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
          .size(48.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.surfaceElevated)
          .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = item.muscleGroup.label.take(2).uppercase(),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = colors.accent,
        )
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = item.name,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val repLabel = if (item.repRangeMin == item.repRangeMax) "${item.repRangeMax}" else "${item.repRangeMin}–${item.repRangeMax}"
      val restLabel = if (item.restSeconds > 0) " · ${WorkoutLogic.formatRestChip(item.restSeconds)}" else ""
      Text(
        text = "${item.muscleGroup.label} · ${item.defaultSets}×$repLabel$restLabel · ${item.equipment}",
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.width(10.dp))

    Box(
      modifier = Modifier
        .spatialGlassPill(shape = CircleShape)
        .clickable { onAdd() }
        .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
      Text(
        text = "+ Add",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = colors.accent,
      )
    }
  }
}
