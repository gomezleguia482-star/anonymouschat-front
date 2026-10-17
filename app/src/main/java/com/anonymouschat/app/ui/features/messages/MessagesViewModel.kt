package com.anonymouschat.app.ui.features.messages

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.data.local.db.AppDatabase
import com.anonymouschat.app.data.local.db.entity.DecryptedMessageEntity
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MessagesViewModel(
    private val context: Context
) : ViewModel() {

    private val database = AppDatabase.getInstance(context)
    private val chatSessionDao = database.chatSessionDao()
    private val messageDao = database.decryptedMessageDao()

    private val myAccountId: String
        get() = IdentityStorage.getActiveId(context) ?: ""

    val activeChatsState: StateFlow<MessagesUiState> = combine(
        chatSessionDao.observeActiveSessionsWithMessages(myAccountId),
        chatSessionDao.observeBlockedSessions(myAccountId)
    ) { all, blocked ->
        MessagesUiState.Success(
            allChats = all,
            blockedChats = blocked
        ) as MessagesUiState
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MessagesUiState.Loading
    )

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun observeUnreadCount(peerSessionId: String): Flow<Int> {
        return messageDao.observeUnreadCountForSession(myAccountId, peerSessionId)
    }

    fun observeLastMessage(peerSessionId: String): Flow<DecryptedMessageEntity?> {
        return messageDao.observeLastMessageForSession(myAccountId, peerSessionId)
    }

    fun toggleBlock(peerSessionId: String, currentBlockedState: Boolean) {
        viewModelScope.launch {
            try {
                chatSessionDao.updateBlockedState(
                    accountId = myAccountId,
                    peerSessionId = peerSessionId,
                    isBlocked = !currentBlockedState
                )
            } catch (e: Exception) {
                _errorMessage.value = "Error updating block status"
            }
        }
    }

    fun clearChatHistory(peerSessionId: String) {
        viewModelScope.launch {
            try {
                messageDao.deleteAllForSession(myAccountId, peerSessionId)
            } catch (e: Exception) {
                _errorMessage.value = "Error clearing chat history"
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}