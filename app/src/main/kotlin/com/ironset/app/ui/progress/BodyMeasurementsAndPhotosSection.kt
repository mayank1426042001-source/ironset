package com.ironset.app.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.ironset.app.data.local.entity.BodyMeasurementEntity
import com.ironset.app.data.local.entity.ProgressPhotoEntity
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.auth.CleanInputField
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.cardElevation
import com.ironset.app.ui.components.sheetElevation
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BodyMeasurementsCard(
  measurements: List<BodyMeasurementEntity>,
  weightUnit: WeightUnit,
  onSaveMeasurement: (
    weightKg: Double?,
    chestCm: Double?,
    waistCm: Double?,
    armsCm: Double?,
    thighsCm: Double?,
    shouldersCm: Double?,
    hipsCm: Double?,
    notes: String?,
  ) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  var showLogSheet by remember { mutableStateOf(false) }

  val latest = measurements.firstOrNull()
  val previous = measurements.getOrNull(1)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .cardElevation(shape = RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text("Body measurements", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
        Text(
          text = latest?.let { "Last logged · ${it.dateIso}" } ?: "Track waist, chest, arms & thighs",
          style = MaterialTheme.typography.bodySmall,
          color = colors.inkMuted,
        )
      }
      Row(
        modifier = Modifier
          .clip(CircleShape)
          .background(colors.primary)
          .clickable { showLogSheet = true }
          .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(IronIcons.Plus, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(12.dp))
        Text("Log", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.onPrimary)
      }
    }

    if (latest == null) {
      Text(
        text = "Tap Log to record your waist, chest, shoulders, arms, and thighs (cm) to see changes over time.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkMuted,
      )
    } else {
      val items = buildList {
        latest.waistCm?.let { add(Triple("Waist", "${WorkoutLogic.formatNumber(it)} cm", deltaText(it, previous?.waistCm, "cm"))) }
        latest.chestCm?.let { add(Triple("Chest", "${WorkoutLogic.formatNumber(it)} cm", deltaText(it, previous?.chestCm, "cm"))) }
        latest.armsCm?.let { add(Triple("Arms", "${WorkoutLogic.formatNumber(it)} cm", deltaText(it, previous?.armsCm, "cm"))) }
        latest.thighsCm?.let { add(Triple("Thighs", "${WorkoutLogic.formatNumber(it)} cm", deltaText(it, previous?.thighsCm, "cm"))) }
        latest.shouldersCm?.let { add(Triple("Shoulders", "${WorkoutLogic.formatNumber(it)} cm", deltaText(it, previous?.shouldersCm, "cm"))) }
        latest.hipsCm?.let { add(Triple("Hips", "${WorkoutLogic.formatNumber(it)} cm", deltaText(it, previous?.hipsCm, "cm"))) }
        latest.weightKg?.let {
          val curDisp = WorkoutLogic.kgToDisplay(it, weightUnit)
          val prevDisp = previous?.weightKg?.let { p -> WorkoutLogic.kgToDisplay(p, weightUnit) }
          add(Triple("Weight", "${WorkoutLogic.formatNumber(curDisp)} ${weightUnit.label}", deltaText(curDisp, prevDisp, weightUnit.label)))
        }
      }

      if (items.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items.forEach { (label, valStr, delta) ->
            Column(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
                .padding(horizontal = 12.dp, vertical = 9.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(label, style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
              Text(valStr, style = IronSetTextStyles.TabularSmall.copy(fontWeight = FontWeight.Bold), color = colors.inkPrimary)
              if (delta != null) {
                Text(delta, style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp), color = colors.accent)
              }
            }
          }
        }
      }
    }
  }

  if (showLogSheet) {
    LogMeasurementSheet(
      latest = latest,
      weightUnit = weightUnit,
      onDismiss = { showLogSheet = false },
      onSave = { w, ch, wa, ar, th, sh, hi, notes ->
        onSaveMeasurement(w, ch, wa, ar, th, sh, hi, notes)
        showLogSheet = false
      },
    )
  }
}

private fun deltaText(current: Double, previous: Double?, unit: String): String? {
  if (previous == null) return null
  val diff = current - previous
  if (kotlin.math.abs(diff) < 0.05) return "0 $unit"
  val sign = if (diff > 0) "+" else "−"
  return "$sign${WorkoutLogic.formatNumber(kotlin.math.abs(diff))} $unit"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogMeasurementSheet(
  latest: BodyMeasurementEntity?,
  weightUnit: WeightUnit,
  onDismiss: () -> Unit,
  onSave: (
    weightKg: Double?,
    chestCm: Double?,
    waistCm: Double?,
    armsCm: Double?,
    thighsCm: Double?,
    shouldersCm: Double?,
    hipsCm: Double?,
    notes: String?,
  ) -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var weightTxt by remember {
    mutableStateOf(
      latest?.weightKg?.let { WorkoutLogic.formatNumber(WorkoutLogic.kgToDisplay(it, weightUnit)) }.orEmpty(),
    )
  }
  var waistTxt by remember { mutableStateOf(latest?.waistCm?.let(WorkoutLogic::formatNumber).orEmpty()) }
  var chestTxt by remember { mutableStateOf(latest?.chestCm?.let(WorkoutLogic::formatNumber).orEmpty()) }
  var armsTxt by remember { mutableStateOf(latest?.armsCm?.let(WorkoutLogic::formatNumber).orEmpty()) }
  var thighsTxt by remember { mutableStateOf(latest?.thighsCm?.let(WorkoutLogic::formatNumber).orEmpty()) }
  var shouldersTxt by remember { mutableStateOf(latest?.shouldersCm?.let(WorkoutLogic::formatNumber).orEmpty()) }
  var hipsTxt by remember { mutableStateOf(latest?.hipsCm?.let(WorkoutLogic::formatNumber).orEmpty()) }
  var notesTxt by remember { mutableStateOf("") }

  fun filterNum(raw: String): String = raw.filter { it.isDigit() || it == '.' }.take(6)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    modifier = Modifier.sheetElevation(),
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
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Log body measurements", style = MaterialTheme.typography.headlineSmall, color = colors.inkPrimary)
      Text("Fill any fields you measured today (centimeters).", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CleanInputField(
          label = "Waist (cm)",
          value = waistTxt,
          placeholder = "82.0",
          onValueChange = { waistTxt = filterNum(it) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
        CleanInputField(
          label = "Chest (cm)",
          value = chestTxt,
          placeholder = "102.0",
          onValueChange = { chestTxt = filterNum(it) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CleanInputField(
          label = "Arms (cm)",
          value = armsTxt,
          placeholder = "38.5",
          onValueChange = { armsTxt = filterNum(it) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
        CleanInputField(
          label = "Thighs (cm)",
          value = thighsTxt,
          placeholder = "58.0",
          onValueChange = { thighsTxt = filterNum(it) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CleanInputField(
          label = "Shoulders (cm)",
          value = shouldersTxt,
          placeholder = "122.0",
          onValueChange = { shouldersTxt = filterNum(it) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
        CleanInputField(
          label = "Hips (cm)",
          value = hipsTxt,
          placeholder = "96.0",
          onValueChange = { hipsTxt = filterNum(it) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
      }

      CleanInputField(
        label = "Bodyweight (${weightUnit.label})",
        value = weightTxt,
        placeholder = "79.0",
        onValueChange = { weightTxt = filterNum(it) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      )

      CleanInputField(
        label = "Notes (optional)",
        value = notesTxt,
        placeholder = "Morning fasted check-in",
        onValueChange = { notesTxt = it.take(120) },
      )

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp, bottom = 14.dp)
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(colors.primary)
          .clickable {
            val weightKg = weightTxt.toDoubleOrNull()?.let { WorkoutLogic.displayToKg(it, weightUnit) }
            onSave(
              weightKg,
              chestTxt.toDoubleOrNull(),
              waistTxt.toDoubleOrNull(),
              armsTxt.toDoubleOrNull(),
              thighsTxt.toDoubleOrNull(),
              shouldersTxt.toDoubleOrNull(),
              hipsTxt.toDoubleOrNull(),
              notesTxt,
            )
          },
        contentAlignment = Alignment.Center,
      ) {
        Text("Save measurements", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.onPrimary)
      }
    }
  }
}

@Composable
fun ProgressPhotosTimelineCard(
  photos: List<ProgressPhotoEntity>,
  weightUnit: WeightUnit,
  onPickNewPhoto: (poseTag: String) -> Unit,
  onDeletePhoto: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val context = LocalContext.current
  val poses = remember { listOf("Front", "Side", "Back") }
  var selectedPoseForUpload by remember { mutableStateOf("Front") }
  var showCompareSheet by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .cardElevation(shape = RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surfaceCard)
      .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Progress photos", style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
        Text("Private on-device timeline", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (photos.size >= 2) {
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(colors.surfaceElevated)
              .border(1.dp, colors.borderStrong, CircleShape)
              .clickable { showCompareSheet = true }
              .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text("Compare", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.inkPrimary)
          }
        }
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(colors.primary)
            .clickable { onPickNewPhoto(selectedPoseForUpload) }
            .padding(horizontal = 11.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(IronIcons.ImageAdd, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(13.dp))
          Text("Add", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.onPrimary)
        }
      }
    }

    // Pose tag selector for next upload
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      poses.forEach { pose ->
        val sel = selectedPoseForUpload == pose
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (sel) colors.accentSoft else colors.surfaceElevated)
            .border(
              1.dp,
              if (sel) colors.accent.copy(alpha = 0.45f) else Color.Transparent,
              CircleShape,
            )
            .clickable { selectedPoseForUpload = pose }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Text(
            text = pose,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
            color = if (sel) colors.accent else colors.inkSecondary,
          )
        }
      }
    }

    if (photos.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.surfaceElevated)
          .clickable { onPickNewPhoto(selectedPoseForUpload) }
          .padding(vertical = 20.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(IronIcons.ImageAdd, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(22.dp))
          Text("Add your first $selectedPoseForUpload check-in photo", style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
          Text("Stored privately on this phone for before/after comparisons", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
        }
      }
    } else {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(photos, key = { it.id }, contentType = { "progress_photo" }) { photo ->
          Box(
            modifier = Modifier
              .width(126.dp)
              .aspectRatio(0.78f)
              .clip(RoundedCornerShape(14.dp))
              .background(colors.surfaceElevated)
              .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp)),
          ) {
            AsyncImage(
              model = ImageRequest.Builder(context)
                .data(File(photo.imagePath))
                .crossfade(true)
                .build(),
              contentDescription = "${photo.poseTag} check-in ${photo.dateIso}",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.scrim.copy(alpha = 0.8f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
              Text(photo.poseTag, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = colors.onScrim)
            }
            Box(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(colors.scrim.copy(alpha = 0.8f))
                .clickable { onDeletePhoto(photo.id) },
              contentAlignment = Alignment.Center,
            ) {
              Icon(IronIcons.Close, contentDescription = "Delete photo", tint = colors.onScrim, modifier = Modifier.size(11.dp))
            }
            Column(
              modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(colors.scrim.copy(alpha = 0.8f))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
              Text(photo.dateIso, style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp), color = colors.onScrim)
              photo.weightKg?.let { w ->
                Text(
                  text = WorkoutLogic.formatWeightWithUnit(w, weightUnit),
                  style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                  color = Color(0xFFFF6B95),
                )
              }
            }
          }
        }
      }
    }
  }

  if (showCompareSheet && photos.size >= 2) {
    BeforeAfterCompareSheet(
      photos = photos,
      weightUnit = weightUnit,
      onDismiss = { showCompareSheet = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BeforeAfterCompareSheet(
  photos: List<ProgressPhotoEntity>,
  weightUnit: WeightUnit,
  onDismiss: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val chronological = remember(photos) { photos.sortedBy { it.dateIso } }
  var beforeIdx by remember(chronological) { mutableIntStateOf(0) }
  var afterIdx by remember(chronological) { mutableIntStateOf(chronological.lastIndex) }

  val before = chronological[beforeIdx.coerceIn(0, chronological.lastIndex)]
  val after = chronological[afterIdx.coerceIn(0, chronological.lastIndex)]

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    modifier = Modifier.sheetElevation(),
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
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Before / After compare", style = MaterialTheme.typography.headlineSmall, color = colors.inkPrimary)

      if (before.weightKg != null && after.weightKg != null) {
        val diffKg = after.weightKg - before.weightKg
        val diffDisp = WorkoutLogic.kgToDisplay(kotlin.math.abs(diffKg), weightUnit)
        val sign = if (diffKg >= 0) "+" else "−"
        Text(
          text = "${before.dateIso} → ${after.dateIso} · $sign${WorkoutLogic.formatNumber(diffDisp)} ${weightUnit.label}",
          style = IronSetTextStyles.TabularSmall,
          color = colors.accent,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ComparePhotoColumn(
          label = "BEFORE",
          photo = before,
          weightUnit = weightUnit,
          onCycle = { beforeIdx = (beforeIdx + 1) % chronological.size },
          modifier = Modifier.weight(1f),
        )
        ComparePhotoColumn(
          label = "AFTER",
          photo = after,
          weightUnit = weightUnit,
          onCycle = { afterIdx = (afterIdx + 1) % chronological.size },
          modifier = Modifier.weight(1f),
        )
      }

      Text(
        text = "Tap either photo to cycle through your timeline",
        style = MaterialTheme.typography.labelSmall,
        color = colors.inkMuted,
        modifier = Modifier.padding(bottom = 12.dp),
      )
    }
  }
}

@Composable
private fun ComparePhotoColumn(
  label: String,
  photo: ProgressPhotoEntity,
  weightUnit: WeightUnit,
  onCycle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  val context = LocalContext.current
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(label, style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp, letterSpacing = 1.sp), color = colors.inkMuted)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(0.75f)
        .clip(RoundedCornerShape(14.dp))
        .background(colors.surfaceElevated)
        .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
        .clickable { onCycle() },
    ) {
      AsyncImage(
        model = ImageRequest.Builder(context)
          .data(File(photo.imagePath))
          .crossfade(true)
          .build(),
        contentDescription = "$label ${photo.dateIso}",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Column(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .fillMaxWidth()
          .background(colors.scrim.copy(alpha = 0.8f))
          .padding(horizontal = 8.dp, vertical = 5.dp),
      ) {
        Text("${photo.dateIso} · ${photo.poseTag}", style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp), color = colors.onScrim)
        photo.weightKg?.let { w ->
          Text(WorkoutLogic.formatWeightWithUnit(w, weightUnit), style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = Color(0xFFFF6B95))
        }
      }
    }
  }
}
