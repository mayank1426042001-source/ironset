package com.ironset.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ironset.app.data.local.entity.ProgramTemplateEntity
import com.ironset.app.data.repository.ProgramTemplatesCatalog
import com.ironset.app.ui.auth.CleanInputField
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.theme.IronSetThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramsSheet(
  activeProgramName: String,
  savedTemplates: List<ProgramTemplateEntity>,
  onSaveCurrentSplit: (name: String) -> Unit,
  onSelectBuiltInProgram: (programId: String) -> Unit,
  onSelectCustomTemplate: (templateId: Long) -> Unit,
  onDeleteCustomTemplate: (templateId: Long) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showSaveInput by remember { mutableStateOf(false) }
  var newTemplateName by remember { mutableStateOf("") }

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
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 4.dp),
    ) {
      Text(
        text = "Programs & splits",
        style = MaterialTheme.typography.headlineSmall,
        color = colors.inkPrimary,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Active: $activeProgramName",
        style = MaterialTheme.typography.bodySmall,
        color = colors.success,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "Switching splits saves your weights, reps & edits automatically.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkMuted,
      )

      Spacer(modifier = Modifier.height(16.dp))

      // Save current split as reusable template
      if (showSaveInput) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated)
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CleanInputField(
            label = "Template name",
            value = newTemplateName,
            placeholder = "e.g. Summer Cut PPL",
            onValueChange = { newTemplateName = it.take(36) },
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
              modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceCard)
                .clickable { showSaveInput = false },
              contentAlignment = Alignment.Center,
            ) {
              Text("Cancel", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
            }
            Box(
              modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.primary)
                .clickable {
                  onSaveCurrentSplit(newTemplateName.ifBlank { "My Custom Split" })
                  newTemplateName = ""
                  showSaveInput = false
                },
              contentAlignment = Alignment.Center,
            ) {
              Text("Save split", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.onPrimary)
            }
          }
        }
      } else {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
            .clickable { showSaveInput = true }
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(IronIcons.Plus, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Save current split as template", style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
        }
      }

      if (savedTemplates.isNotEmpty()) {
        Spacer(modifier = Modifier.height(18.dp))
        Text("Your saved templates", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          savedTemplates.forEach { tpl ->
            val isActive = activeProgramName.equals(tpl.name, ignoreCase = true)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceElevated)
                .border(
                  width = 1.dp,
                  color = if (isActive) colors.success.copy(alpha = 0.55f) else colors.borderSubtle,
                  shape = RoundedCornerShape(14.dp),
                )
                .clickable {
                  onSelectCustomTemplate(tpl.id)
                  onDismiss()
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = tpl.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = colors.inkPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = tpl.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.inkSecondary,
                  maxLines = 1,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .clickable { onDeleteCustomTemplate(tpl.id) },
                contentAlignment = Alignment.Center,
              ) {
                Icon(IronIcons.Trash, contentDescription = "Delete template", tint = colors.inkMuted, modifier = Modifier.size(15.dp))
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))
      HorizontalDivider(color = colors.divider)
      Spacer(modifier = Modifier.height(14.dp))

      Text("Built-in programs", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
      Spacer(modifier = Modifier.height(8.dp))

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProgramTemplatesCatalog.allBuiltIn.forEach { prog ->
          val isActive = activeProgramName.equals(prog.name, ignoreCase = true)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(colors.surfaceElevated)
              .border(
                width = 1.dp,
                color = if (isActive) colors.success.copy(alpha = 0.55f) else colors.borderSubtle,
                shape = RoundedCornerShape(14.dp),
              )
              .clickable {
                onSelectBuiltInProgram(prog.id)
                onDismiss()
              }
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = prog.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = colors.inkPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isActive) colors.successSoft else colors.surfaceCard)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                  Text(
                    text = if (isActive) "Active" else "${prog.daysPerWeek}d",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) colors.success else colors.inkSecondary,
                  )
                }
              }
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = prog.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 2,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}
