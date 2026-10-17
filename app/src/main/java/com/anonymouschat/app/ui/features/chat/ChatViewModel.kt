package com.anonymouschat.app.ui.features.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.data.local.db.AppDatabase
import com.anonymouschat.app.data.local.db.entity.DecryptedMessageEntity
import com.anonymouschat.app.data.repository.MessageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(
    private val context: Context,
    private val peerSessionId: String // 👈 Cambiado de contactId a peerSessionId
) : ViewModel() {

    private val messageDao = AppDatabase.getInstance(context).decryptedMessageDao()
    private val messageRepository = MessageRepository.getInstance(context)

    private val myAccountId: String
        get() = IdentityStorage.getActiveId(context) ?: ""

    // 👈 Ahora observamos los mensajes usando el peerSessionId (que mapea con la columna sessionId de la BD)
    val messages: StateFlow<List<DecryptedMessageEntity>> = messageDao.observeForSession(myAccountId, peerSessionId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        android.util.Log.d("E2E_DEBUG", "ChatViewModel FULL peerSessionId=[$peerSessionId]")
        // 👈 Marcamos como leídos usando el identificador de la sesión
        viewModelScope.launch {
            messageDao.markAllReadForSession(myAccountId, peerSessionId)
        }

        viewModelScope.launch {
            messages.collect { list ->
                if (list.isNotEmpty()) {
                    messageDao.markAllReadForSession(myAccountId, peerSessionId)
                }
            }
        }
    }

    fun sendMessage(plaintext: String) {
        if (plaintext.isBlank() || _isSending.value) return
        _isSending.value = true

        viewModelScope.launch {
            // 🚀 Invocamos al repositorio pasando la clave de sesión permanente del hilo
            val result = messageRepository.sendMessage(
                myAccountId = myAccountId,
                peerSessionId = peerSessionId, // 👈 Ajustado al nuevo parámetro del repositorio
                plaintext = plaintext.trim()
            )

            result.onFailure { e ->
                _errorMessage.value = e.message ?: "Failed to send message"
            }

            _isSending.value = false
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}