package com.ironset.app.ui.auth

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ironset.app.domain.model.AppThemeMode
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.SpatialAmbientBackdrop
import com.ironset.app.ui.components.spatialGlassCard
import com.ironset.app.ui.components.spatialGlassPill
import com.ironset.app.ui.theme.IronSetTheme
import com.ironset.app.ui.theme.IronSetThemeTokens

@Composable
fun AuthScreen(
  viewModel: AuthViewModel,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  AuthScreenContent(
    uiState = uiState,
    onSelectMode = viewModel::setMode,
    onNameChange = viewModel::onNameChange,
    onEmailChange = viewModel::onEmailChange,
    onPasswordChange = viewModel::onPasswordChange,
    onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
    onSubmit = viewModel::submit,
  )
}

@Composable
fun AuthScreenContent(
  uiState: AuthUiState,
  onSelectMode: (Boolean) -> Unit,
  onNameChange: (String) -> Unit,
  onEmailChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onTogglePasswordVisibility: () -> Unit,
  onSubmit: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val scrollState = rememberScrollState()

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    SpatialAmbientBackdrop(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .imePadding()
          .verticalScroll(scrollState)
          .navigationBarsPadding()
          .padding(horizontal = 24.dp),
      ) {
        Spacer(modifier = Modifier.height(52.dp))

        // Original IronSet brand logo mark (kept identical to before)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(
            modifier = Modifier
              .size(52.dp)
              .spatialGlassCard(shape = RoundedCornerShape(15.dp), lightShadowElevation = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = IronIcons.Dumbbell,
              contentDescription = "IronSet",
              tint = colors.inkPrimary,
              modifier = Modifier.size(24.dp),
            )
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "IronSet",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = colors.inkPrimary,
            )
            Text(
              text = "Hypertrophy & Strength",
              style = MaterialTheme.typography.labelMedium,
              color = colors.inkSecondary,
            )
          }
        }

        Spacer(modifier = Modifier.height(36.dp))

        Text(
          text = if (uiState.isSignUpMode) "Create account" else "Welcome back",
          style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
          color = colors.inkPrimary,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = if (uiState.isSignUpMode) {
            "Set up your account to track workouts, sets, PRs, and recovery."
          } else {
            "Sign in to continue your split, logged sets, and progress."
          },
          style = MaterialTheme.typography.bodyLarge,
          color = colors.inkSecondary,
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Clean Liquid-Glass Mode Switcher (Sign In | Create Account)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .spatialGlassPill(shape = CircleShape, active = false)
            .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf(false to "Sign in", true to "Sign up").forEach { (isSignUp, label) ->
            val selected = uiState.isSignUpMode == isSignUp
            Box(
              modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .clip(CircleShape)
                .background(if (selected) colors.navActivePill else Color.Transparent)
                .clickable { onSelectMode(isSignUp) },
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) colors.inkPrimary else colors.inkSecondary,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
          AnimatedVisibility(visible = uiState.isSignUpMode) {
            CleanInputField(
              label = "Name (optional)",
              value = uiState.name,
              placeholder = "Your name",
              onValueChange = onNameChange,
              keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
              ),
            )
          }

          CleanInputField(
            label = "Email",
            value = uiState.email,
            placeholder = "you@example.com",
            onValueChange = onEmailChange,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Email,
              imeAction = ImeAction.Next,
            ),
          )

          CleanInputField(
            label = "Password",
            value = uiState.password,
            placeholder = if (uiState.isSignUpMode) "Minimum 6 characters" else "Enter your password",
            onValueChange = onPasswordChange,
            visualTransformation = if (uiState.isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            trailingContent = {
              Box(
                modifier = Modifier
                  .size(36.dp)
                  .clip(CircleShape)
                  .clickable { onTogglePasswordVisibility() },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = if (uiState.isPasswordVisible) IronIcons.EyeOff else IronIcons.Eye,
                  contentDescription = if (uiState.isPasswordVisible) "Hide password" else "Show password",
                  tint = colors.inkMuted,
                  modifier = Modifier.size(18.dp),
                )
              }
            },
          )
        }

        AnimatedVisibility(visible = uiState.errorMessage != null) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 18.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(colors.dangerSoft)
              .padding(horizontal = 14.dp, vertical = 12.dp),
          ) {
            Text(
              text = uiState.errorMessage.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = colors.danger,
            )
          }
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(32.dp))

        // Luminous Crimson-Pink primary pill CTA — no extra message underneath
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .background(if (uiState.isLoading) colors.accent.copy(alpha = 0.7f) else colors.accent)
            .clickable(enabled = !uiState.isLoading) { onSubmit() },
          contentAlignment = Alignment.Center,
        ) {
          if (uiState.isLoading) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(
                color = colors.onAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (uiState.isSignUpMode) "Setting up account..." else "Signing in...",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onAccent,
              )
            }
          } else {
            Text(
              text = if (uiState.isSignUpMode) "Create account" else "Sign in",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = colors.onAccent,
            )
          }
        }

        Spacer(modifier = Modifier.height(28.dp))
      }
    }
  }
}

@Composable
fun CleanInputField(
  label: String,
  value: String,
  placeholder: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  singleLine: Boolean = true,
  minLines: Int = 1,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
  trailingContent: @Composable (() -> Unit)? = null,
) {
  val colors = IronSetThemeTokens.colors
  var isFocused by remember { mutableStateOf(false) }

  Column(modifier = modifier.fillMaxWidth()) {
    if (label.isNotBlank()) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
        color = colors.inkSecondary,
      )
      Spacer(modifier = Modifier.height(8.dp))
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(colors.surfaceCard)
        .border(
          width = 1.dp,
          color = if (isFocused) colors.accent else colors.borderSubtle,
          shape = RoundedCornerShape(16.dp),
        )
        .padding(start = 16.dp, end = if (trailingContent != null) 8.dp else 16.dp, top = 15.dp, bottom = 15.dp),
      verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
    ) {
      Box(modifier = Modifier.weight(1f)) {
        if (value.isEmpty()) {
          Text(
            text = placeholder,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.inkMuted,
          )
        }
        BasicTextField(
          value = value,
          onValueChange = onValueChange,
          singleLine = singleLine,
          minLines = minLines,
          textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.inkPrimary),
          cursorBrush = SolidColor(colors.accent),
          visualTransformation = visualTransformation,
          keyboardOptions = keyboardOptions,
          keyboardActions = keyboardActions,
          modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        )
      }
      if (trailingContent != null) {
        Spacer(modifier = Modifier.width(6.dp))
        trailingContent()
      }
    }
  }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AuthScreenPreview() {
  IronSetTheme(themeMode = AppThemeMode.DARK) {
    AuthScreenContent(
      uiState = AuthUiState(
        isSignUpMode = false,
        email = "mayank@ironset.fit",
        password = "••••••••••",
      ),
      onSelectMode = {},
      onNameChange = {},
      onEmailChange = {},
      onPasswordChange = {},
      onTogglePasswordVisibility = {},
      onSubmit = {},
    )
  }
}
