package com.anonymouschat.app.ui.features.auth.register

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.local.crypto.KeyManager
import com.anonymouschat.app.ui.navigation.AppViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import com.anonymouschat.app.domain.usecase.auth.RegisterUseCase
import com.anonymouschat.app.data.remote.ws.MessageSocketManager


class RegisterViewModel(
    private val context: Context,
    private val registerUseCase: RegisterUseCase,
    private val appViewModel: AppViewModel,
) : ViewModel() {

    private val keyManager = KeyManager(context)

    private val _uiState = MutableStateFlow<RegisterUiState>(RegisterUiState.Idle)
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun register(username: String, seedPhrase: String) {
        if (_uiState.value is RegisterUiState.Loading) return

        _uiState.value = RegisterUiState.Loading

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                registerUseCase(username, seedPhrase)
            }

            result.fold(
                onSuccess = { user ->
                    withContext(Dispatchers.IO) {
                        keyManager.initializeKeysForNewAccount(user.id)
                        MessageSocketManager.connect(context)
                    }

                    appViewModel.refreshActiveIdentity()
                    _uiState.value = RegisterUiState.Success(seedPhrase)
                },
                onFailure = { e ->
                    _uiState.value = RegisterUiState.Error(e.message ?: "Registration failed")
                }
            )
        }
    }

    fun clearError() {
        _uiState.value = RegisterUiState.Idle
    }
}