package com.anonymouschat.app.ui.features.auth.seedPhrase

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.repository.MessageRepository
import com.anonymouschat.app.domain.usecase.auth.LoginUseCase
import com.anonymouschat.app.data.local.db.AppDatabase

import com.anonymouschat.app.ui.navigation.AppViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import com.anonymouschat.app.data.remote.ws.MessageSocketManager

class SeedPhraseViewModel(
    private val loginUseCase: LoginUseCase,
    private val appViewModel: AppViewModel,
    private val context: Context,
    private val messageRepository: MessageRepository
) : ViewModel() {

    private val activeIdentity = loginUseCase.getActiveIdentity()

    private val _username = MutableStateFlow(activeIdentity?.username ?: "Unknown")
    val username: StateFlow<String> = _username.asStateFlow()

    val id: String = activeIdentity?.id ?: "Unknown"

    private val _uiState = MutableStateFlow<SeedPhraseUiState>(SeedPhraseUiState.Idle)
    val uiState: StateFlow<SeedPhraseUiState> = _uiState.asStateFlow()

    private val _seedPhrase = MutableStateFlow("")
    val seedPhrase: StateFlow<String> = _seedPhrase.asStateFlow()

    fun onSeedPhraseChange(newPhrase: String) {
        _seedPhrase.value = newPhrase
    }

    fun login(onSuccess: () -> Unit, onAccountWiped: () -> Unit) {
        if (_uiState.value is SeedPhraseUiState.Loading) return

        val phrase = _seedPhrase.value.trim()
        if (phrase.isEmpty()) return

        _uiState.value = SeedPhraseUiState.Loading

        viewModelScope.launch {
            val loginResult = withContext(Dispatchers.IO) {
                loginUseCase(phrase)
            }

            loginResult.fold(
                onSuccess = { loggedUser ->

                    withContext(Dispatchers.IO) {
                        AppDatabase.getInstance(context)

                        val syncResult = messageRepository.syncQueueOnLogin(loggedUser.id)

                        if (syncResult.isSuccess) {
                            android.util.Log.d(
                                "SeedPhraseVM",
                                "Redis drenado con éxito. Mensajes procesados: ${syncResult.getOrNull()}"
                            )
                        } else {
                            android.util.Log.e(
                                "SeedPhraseVM",
                                "Error al sincronizar cola de login",
                                syncResult.exceptionOrNull()
                            )
                        }

                        MessageSocketManager.connect(context)
                    }

                    appViewModel.refreshActiveIdentity()
                    _uiState.value = SeedPhraseUiState.Success
                    onSuccess()
                },
                onFailure = { e ->

                    // NUEVO: distinguir "cuenta borrada por security wipe"
                    // de cualquier otro error de login normal (seed phrase
                    // incorrecta, bloqueo temporal, red, etc.). errorCode
                    // es "ACCOUNT_WIPED" -- ver AccountWipedException /
                    // GlobalExceptionHandler del backend.
                    if (e is com.anonymouschat.app.data.remote.exception.ApiException &&
                        e.errorCode == "ACCOUNT_WIPED") {

                        // Ya estamos dentro de viewModelScope.launch -- no
                        // hace falta un launch anidado, seguimos en la
                        // misma corrutina. _uiState se mantiene en Loading
                        // mientras se borra todo localmente, para que la
                        // UI no quede "libre" a mitad de un borrado.
                        withContext(Dispatchers.IO) {
                            com.anonymouschat.app.data.local.wipeAllLocalDataForAccount(context, id)
                        }

                        appViewModel.refreshActiveIdentity()
                        _uiState.value = SeedPhraseUiState.Idle
                        onAccountWiped()
                        return@fold
                    }

                    _uiState.value = SeedPhraseUiState.Error(e.message ?: "Login failed")
                    _seedPhrase.value = ""
                }
            )
        }
    }


    fun logout(onLogoutComplete: () -> Unit) {
        if (_uiState.value is SeedPhraseUiState.Loading) return

        viewModelScope.launch {
            _uiState.value = SeedPhraseUiState.Loading

            try {
                withContext(Dispatchers.IO) {
                    loginUseCase.logout()
                }

                appViewModel.refreshActiveIdentity()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            _uiState.value = SeedPhraseUiState.Idle
            onLogoutComplete()
        }
    }

    fun clearError() {
        _uiState.value = SeedPhraseUiState.Idle
    }
}