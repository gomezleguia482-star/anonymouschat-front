package com.anonymouschat.app.ui.navigation

import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.data.remote.ws.MessageSocketManager
import com.anonymouschat.app.domain.usecase.auth.LoginUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(
    private val context: Context,
    private val loginUseCase: LoginUseCase
) : ViewModel() {

    private val _username = MutableStateFlow("Unknown")
    val username: StateFlow<String> = _username.asStateFlow()

    private val _id = mutableStateOf<String?>(null)
    val id: State<String?> = _id

    private val _isLoading = mutableStateOf(true)
    val isLoading: State<Boolean> = _isLoading

    var isAppLocked by mutableStateOf(false)

    val isSocketConnected: StateFlow<Boolean> = MessageSocketManager.isConnected
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun loadIdentity() {
        viewModelScope.launch {
            try {
                val activeIdentity = withContext(Dispatchers.IO) {
                    IdentityStorage.getActiveIdentity(context)
                }
                _id.value = activeIdentity?.id
                _username.value = activeIdentity?.username ?: "Unknown"

                // 🚀 Opcional: Iniciar conexión al socket una vez que hay identidad
                if (activeIdentity != null) {
                    MessageSocketManager.connect(context)
                }
            } catch (e: Exception) {
                _id.value = null
                _username.value = "Unknown"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun refreshActiveIdentity() {
        viewModelScope.launch {
            try {
                val activeIdentity = withContext(Dispatchers.IO) {
                    IdentityStorage.getActiveIdentity(context)
                }
                _id.value = activeIdentity?.id
                _username.value = activeIdentity?.username ?: "Unknown"
            } catch (e: Exception) {
                _id.value = null
                _username.value = "Unknown"
            }
        }
    }

    fun logout(onLogoutComplete: () -> Unit) {
        viewModelScope.launch {
            try {
                // 🛑 Al cerrar sesión, desconectamos el socket limpio
                MessageSocketManager.disconnect()

                withContext(Dispatchers.IO) {
                    loginUseCase.logout()
                }

                refreshActiveIdentity()

            } catch (e: Exception) {
                e.printStackTrace()
            }

            onLogoutComplete()
        }
    }
}