package com.anonymouschat.app.ui.features.auth.seedPhrase

sealed class SeedPhraseUiState {
    data object Idle : SeedPhraseUiState()
    data object Loading : SeedPhraseUiState()
    data class Error(val message: String, val attemptsLeft: Int? = null) : SeedPhraseUiState()
    data object Success : SeedPhraseUiState()
}