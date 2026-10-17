package com.anonymouschat.app.ui.features.settings

data class SettingsUiState(
    val isLoading: Boolean = true,
    val securityWipeEnabled: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)