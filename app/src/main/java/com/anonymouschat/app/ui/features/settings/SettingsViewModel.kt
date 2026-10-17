package com.anonymouschat.app.ui.features.settings

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.RetrofitClient
import com.anonymouschat.app.data.remote.api.AuthApi
import com.anonymouschat.app.data.remote.dto.request.SecurityWipeRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Se auto-crea su propio AuthApi (mismo patrón que AnonTokenManager)
 * en vez de depender de un AuthRepository/AuthPort específico -- así
 * no hace falta tocar AuthModule/AuthPort para esta única pantalla.
 * AuthInterceptor ya adjunta el JWT automáticamente a cada request.
 */
class SettingsViewModel(private val context: Context) : ViewModel() {

    private val authApi: AuthApi = RetrofitClient.create(context).create(AuthApi::class.java)

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSecurityWipeStatus()
    }

    /**
     * Lee el estado real desde el servidor -- fuente de verdad, no se
     * cachea localmente a propósito (ver discusión previa: el switch
     * nunca debe mostrar un estado desincronizado para una función
     * destructiva como esta).
     */
    fun loadSecurityWipeStatus() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            try {
                val response = withContext(Dispatchers.IO) { authApi.getSecurityWipe() }

                if (response.isSuccessful) {
                    val enabled = response.body()?.enabled ?: false
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        securityWipeEnabled = enabled
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "No se pudo cargar la configuración de seguridad."
                    )
                }
            } catch (e: Exception) {
                Log.e("SettingsViewModel", "Error cargando estado de security wipe", e)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Sin conexión -- no se pudo verificar el estado actual."
                )
            }
        }
    }

    /**
     * Manda el cambio al servidor. La UI es responsable de mostrar el
     * diálogo de confirmación ANTES de llamar a esto cuando enabled
     * pasa a true -- acá solo se ejecuta el cambio ya confirmado.
     */
    fun setSecurityWipe(enabled: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)

            try {
                val response = withContext(Dispatchers.IO) {
                    authApi.setSecurityWipe(SecurityWipeRequest(enabled))
                }

                if (response.isSuccessful) {
                    val confirmedState = response.body()?.enabled ?: enabled
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        securityWipeEnabled = confirmedState
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        errorMessage = "No se pudo guardar el cambio. Intentá de nuevo."
                    )
                }
            } catch (e: Exception) {
                Log.e("SettingsViewModel", "Error guardando security wipe", e)
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = "Sin conexión -- el cambio no se guardó."
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}