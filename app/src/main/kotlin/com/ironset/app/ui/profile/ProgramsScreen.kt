package com.ironset.app.ui.profile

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironset.app.data.repository.ProgramTemplatesCatalog
import com.ironset.app.ui.auth.CleanInputField
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.spatialGlassCard
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.home.ActivityRingCanvas
import com.ironset.app.ui.home.WorkoutHomeViewModel
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens

@Composable
fun ProgramsScreen(
  viewModel: WorkoutHomeViewModel,
  onNavigateBack: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val colors = IronSetThemeTokens.colors
  val snackbarHostState = remember { SnackbarHostState() }
  var showSaveDialog by remember { mutableStateOf(false) }
  var customName by remember { mutableStateOf("") }

  LaunchedEffect(uiState.statusMessage) {
    val msg = uiState.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearMessage()
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState, modifier = Modifier.navigationBarsPadding()) },
  ) { innerPadding ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding(),
      ) {
        // Top Header
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
              text = "Programs & Splits",
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = colors.inkPrimary,
            )
          }

          Box(
            modifier = Modifier
              .spatialGlassPill(shape = CircleShape)
              .clickable {
                customName = ""
                showSaveDialog = true
              }
              .padding(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Text(
              text = "+ Save",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.accent,
            )
          }
        }

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .navigationBarsPadding(),
          contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 36.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
          // Active Program Hero
          item(key = "active_program") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .spatialGlassCard(shape = RoundedCornerShape(22.dp))
                .padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Box(
                modifier = Modifier.size(58.dp),
                contentAlignment = Alignment.Center,
              ) {
                val activeFrac = (uiState.activeTrainingDaysCount / 7f).coerceIn(0.15f, 1f)
                ActivityRingCanvas(
                  progress = activeFrac,
                  strokeWidth = 6.dp,
                  showGlow = true,
                  modifier = Modifier.fillMaxSize(),
                )
                Text(
                  text = "${uiState.activeTrainingDaysCount}/7",
                  style = IronSetTextStyles.TabularSmall.copy(fontWeight = FontWeight.Bold),
                  color = colors.inkPrimary,
                )
              }

              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "ACTIVE PROGRAM",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                  ),
                  color = colors.accent,
                )
                Text(
                  text = uiState.activeProgramName,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = colors.inkPrimary,
                )
                Text(
                  text = "${uiState.completedDaysCount} of ${uiState.activeTrainingDaysCount} days completed this week",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.inkSecondary,
                )
              }
            }
          }

          // Built-in Splits
          item(key = "builtin_header") {
            Text(
              text = "BUILT-IN SPLITS",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp,
              ),
              color = colors.inkSecondary,
              modifier = Modifier.padding(start = 4.dp),
            )
          }

          items(ProgramTemplatesCatalog.allBuiltIn, key = { it.id }) { program ->
            val isActive = program.name == uiState.activeProgramName
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .spatialGlassCard(shape = RoundedCornerShape(18.dp))
                .clickable { viewModel.applyBuiltInProgram(program.id) }
                .padding(horizontal = 16.dp, vertical = 15.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = program.name,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = colors.inkPrimary,
                )
                Text(
                  text = "${program.daysPerWeek} days/wk · ${program.subtitle}",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.inkSecondary,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(if (isActive) colors.accent else colors.surfaceElevated)
                  .border(1.dp, if (isActive) colors.accent else colors.borderSubtle, CircleShape)
                  .padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Text(
                  text = if (isActive) "Active" else "Switch",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (isActive) colors.onAccent else colors.inkPrimary,
                )
              }
            }
          }

          // Saved Custom Templates
          if (uiState.savedTemplates.isNotEmpty()) {
            item(key = "saved_header") {
              Text(
                text = "SAVED CUSTOM TEMPLATES",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 1.1.sp,
                ),
                color = colors.inkSecondary,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
              )
            }

            items(uiState.savedTemplates, key = { it.id }) { template ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .spatialGlassCard(shape = RoundedCornerShape(18.dp))
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.inkPrimary,
                  )
                  Text(
                    text = template.subtitle.ifBlank { "Custom saved split" },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accentSoft)
                    .clickable { viewModel.applyCustomTemplate(template.id) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                  Text(
                    text = "Load",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.accent,
                  )
                }

                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated)
                    .clickable { viewModel.deleteCustomTemplate(template.id) },
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = IronIcons.Trash,
                    contentDescription = "Delete template",
                    tint = colors.inkMuted,
                    modifier = Modifier.size(15.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showSaveDialog) {
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      containerColor = colors.sheetSurface,
      titleContentColor = colors.inkPrimary,
      title = { Text("Save Current Split", fontWeight = FontWeight.Bold) },
      text = {
        CleanInputField(
          label = "Template name",
          value = customName,
          placeholder = "e.g., Summer Cut PPL",
          onValueChange = { customName = it },
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            if (customName.isNotBlank()) {
              viewModel.saveCurrentSplitAsTemplate(customName)
              showSaveDialog = false
            }
          },
        ) {
          Text("Save", color = colors.accent, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) {
          Text("Cancel", color = colors.inkSecondary)
        }
      },
    )
  }
}
