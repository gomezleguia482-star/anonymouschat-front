package com.anonymouschat.app.ui.features.search

import com.anonymouschat.app.data.local.db.entity.ChatSessionEntity
import com.anonymouschat.app.data.local.db.entity.MessageSearchResultQueryResult

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data object Empty : SearchUiState
    data class Success(
        val contacts: List<ChatSessionEntity>,
        val messages: List<MessageSearchResultQueryResult>
    ) : SearchUiState
}