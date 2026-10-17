package com.anonymouschat.app.ui.features.contacts

import com.anonymouschat.app.data.local.db.entity.ChatSessionEntity

sealed interface ContactsUiState {
    data object Loading : ContactsUiState

    data class Success(
        val allContacts: List<ChatSessionEntity>,
        val favoriteContacts: List<ChatSessionEntity>,
        val blockedContacts: List<ChatSessionEntity>
    ) : ContactsUiState

    data class Error(val message: String) : ContactsUiState
}