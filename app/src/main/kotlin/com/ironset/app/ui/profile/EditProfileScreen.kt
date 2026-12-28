package com.ironset.app.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ironset.app.data.preferences.UserProfileDetails
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.ui.auth.CleanInputField
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.home.ActivityRingCanvas
import com.ironset.app.ui.home.WorkoutHomeViewModel
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.io.File

@Composable
fun EditProfileScreen(
  viewModel: WorkoutHomeViewModel,
  onNavigateBack: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val details by viewModel.profileDetails.collectAsStateWithLifecycle()
  val colors = IronSetThemeTokens.colors

  val formattedProfileWeight = remember(details.weightKg, details.weightDisplay, uiState.weightUnit) {
    details.weightKg?.takeIf { it > 0.0 }?.let {
      WorkoutLogic.formatNumber(WorkoutLogic.kgToDisplay(it, uiState.weightUnit))
    } ?: details.weightDisplay
  }
  var name by remember(uiState.user?.displayName) { mutableStateOf(uiState.user?.displayName.orEmpty()) }
  var bio by remember(details.bio) { mutableStateOf(details.bio) }
  var weight by remember(formattedProfileWeight) { mutableStateOf(formattedProfileWeight) }
  var heightCm by remember(details.heightCm) { mutableStateOf(details.heightCm) }
  var birthday by remember(details.birthday) { mutableStateOf(details.birthday) }
  var gender by remember(details.gender) { mutableStateOf(details.gender) }
  var trainingLevel by remember(details.trainingLevel) { mutableStateOf(details.trainingLevel) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.saveProfileAvatarUri(uri)
    }
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .imePadding(),
      ) {
        // Top Bar: Back button, Title, Save Pill
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .spatialGlassPill(shape = CircleShape)
              .clickable { onNavigateBack() },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = IronIcons.ChevronLeft,
              contentDescription = "Back",
              tint = colors.inkPrimary,
              modifier = Modifier.size(18.dp),
            )
          }

          Text(
            text = "Edit Profile",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.inkPrimary,
          )

          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(colors.accent)
              .clickable {
                val parsedKg = weight.trim().toDoubleOrNull()?.takeIf { it > 0.0 }?.let {
                  WorkoutLogic.displayToKg(it, uiState.weightUnit)
                }
                viewModel.saveUserProfile(
                  displayName = name,
                  details = details.copy(
                    bio = bio,
                    weightDisplay = weight.trim(),
                    weightKg = parsedKg,
                    heightCm = heightCm,
                    birthday = birthday,
                    gender = gender,
                    trainingLevel = trainingLevel,
                  ),
                )
                onNavigateBack()
              }
              .padding(horizontal = 16.dp, vertical = 9.dp),
          ) {
            Text(
              text = "Save",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = colors.onAccent,
            )
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
          // Avatar Photo Picker
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier
                .size(100.dp)
                .clickable {
                  photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
              contentAlignment = Alignment.Center,
            ) {
              ActivityRingCanvas(
                progress = 1f,
                strokeWidth = 4.dp,
                animate = false,
                modifier = Modifier.fillMaxSize(),
              )
              Box(
                modifier = Modifier
                  .size(84.dp)
                  .clip(CircleShape)
                  .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center,
              ) {
                val avatarFile = details.avatarPath.takeIf { it.isNotBlank() }?.let { File(it) }
                if (avatarFile != null && avatarFile.exists()) {
                  AsyncImage(
                    model = avatarFile,
                    contentDescription = "Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                } else {
                  Text(
                    text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.inkPrimary,
                  )
                }
              }
              Box(
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .size(30.dp)
                  .clip(CircleShape)
                  .background(colors.accent)
                  .border(2.dp, colors.canvas, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = IronIcons.Camera,
                  contentDescription = "Change photo",
                  tint = colors.onAccent,
                  modifier = Modifier.size(14.dp),
                )
              }
            }

            Text(
              text = "Change photo",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = colors.accent,
              modifier = Modifier.clickable {
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
            )
          }

          CleanInputField(
            label = "Name",
            value = name,
            placeholder = "Your name",
            onValueChange = { name = it },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          )

          CleanInputField(
            label = "Goal / Bio",
            value = bio,
            placeholder = "Lean hypertrophy · 6 days/wk",
            onValueChange = { bio = it },
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CleanInputField(
              label = "Weight (${uiState.weightUnit.label})",
              value = weight,
              placeholder = "79.0",
              onValueChange = { weight = it },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
            CleanInputField(
              label = "Height (cm)",
              value = heightCm,
              placeholder = "178",
              onValueChange = { heightCm = it },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }

          CleanInputField(
            label = "Birthday",
            value = birthday,
            placeholder = "May 14, 1998",
            onValueChange = { birthday = it },
          )

          ProfileSegmentSelector(
            label = "Gender",
            options = listOf("Male", "Female", "Other"),
            selected = gender,
            onSelect = { gender = it },
          )

          ProfileSegmentSelector(
            label = "Training Level",
            options = listOf("Beginner", "Intermediate", "Advanced"),
            selected = trainingLevel,
            onSelect = { trainingLevel = it },
          )

          Spacer(modifier = Modifier.height(24.dp))
        }
      }
    }
  }
}

@Composable
private fun ProfileSegmentSelector(
  label: String,
  options: List<String>,
  selected: String,
  onSelect: (String) -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
      color = colors.inkSecondary,
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .spatialGlassPill(shape = CircleShape, active = false)
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      options.forEach { option ->
        val isActive = option.equals(selected, ignoreCase = true)
        Box(
          modifier = Modifier
            .weight(1f)
            .height(40.dp)
            .clip(CircleShape)
            .background(if (isActive) colors.accent else Color.Transparent)
            .clickable { onSelect(option) },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = option,
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (isActive) colors.onAccent else colors.inkSecondary,
            maxLines = 1,
          )
        }
      }
    }
  }
}
