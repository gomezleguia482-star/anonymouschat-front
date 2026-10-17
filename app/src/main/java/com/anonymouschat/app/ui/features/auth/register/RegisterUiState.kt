package com.anonymouschat.app.ui.features.auth.register

sealed class RegisterUiState {
    data object Idle : RegisterUiState()
    data object Loading : RegisterUiState()
    data class Error(val message: String, val attemptsLeft: Int? = null) : RegisterUiState()
    data class Success(val seedPhrase: String) : RegisterUiState()
}