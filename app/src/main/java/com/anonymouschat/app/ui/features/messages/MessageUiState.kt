package com.anonymouschat.app.ui.features.messages

import com.anonymouschat.app.data.local.db.entity.ChatSessionEntity

sealed interface MessagesUiState {
    data object Loading : MessagesUiState
    data class Success(
        val allChats: List<ChatSessionEntity>,
        val blockedChats: List<ChatSessionEntity>
    ) : MessagesUiState
}