package com.ironset.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ironset.app.data.repository.AuthRepository
import com.ironset.app.data.repository.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
  val isSignUpMode: Boolean = false,
  val name: String = "",
  val email: String = "",
  val password: String = "",
  val isPasswordVisible: Boolean = false,
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
)

class AuthViewModel(
  private val authRepository: AuthRepository,
) : ViewModel() {
  private val _uiState = MutableStateFlow(AuthUiState())
  val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

  fun setMode(signUp: Boolean) {
    _uiState.update { it.copy(isSignUpMode = signUp, errorMessage = null) }
  }

  fun onNameChange(value: String) {
    _uiState.update { it.copy(name = value, errorMessage = null) }
  }

  fun onEmailChange(value: String) {
    _uiState.update { it.copy(email = value, errorMessage = null) }
  }

  fun onPasswordChange(value: String) {
    _uiState.update { it.copy(password = value, errorMessage = null) }
  }

  fun togglePasswordVisibility() {
    _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
  }

  fun submit() {
    val state = _uiState.value
    if (state.isLoading) return

    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      val result = if (state.isSignUpMode) {
        authRepository.signUp(
          name = state.name,
          email = state.email,
          password = state.password,
        )
      } else {
        authRepository.signIn(
          email = state.email,
          password = state.password,
        )
      }
      when (result) {
        is AuthResult.Success -> {
          _uiState.update { it.copy(isLoading = false, errorMessage = null) }
        }
        is AuthResult.Error -> {
          _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
        }
      }
    }
  }

  class Factory(private val authRepository: AuthRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(authRepository) as T
  }
}
