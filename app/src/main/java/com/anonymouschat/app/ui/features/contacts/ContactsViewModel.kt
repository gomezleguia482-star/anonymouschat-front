package com.anonymouschat.app.ui.features.contacts

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.data.local.db.AppDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ContactsViewModel(
    private val context: Context,
) : ViewModel() {

    private val chatSessionDao = AppDatabase.getInstance(context).chatSessionDao()

    private val myAccountId: String
        get() = IdentityStorage.getActiveId(context) ?: ""

    val contactsState: StateFlow<ContactsUiState> = chatSessionDao.getAllAsFlow(myAccountId)
        .map { fullList ->
            ContactsUiState.Success(
                allContacts = fullList,
                favoriteContacts = fullList.filter { it.isFavorite && !it.isBlocked },
                blockedContacts = fullList.filter { it.isBlocked }
            ) as ContactsUiState
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ContactsUiState.Loading
        )

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun toggleFavorite(peerSessionId: String, currentFavoriteState: Boolean) {
        viewModelScope.launch {
            try {
                chatSessionDao.updateFavoriteState(
                    accountId = myAccountId,
                    peerSessionId = peerSessionId,
                    isFavorite = !currentFavoriteState
                )
            } catch (e: Exception) {
                _errorMessage.value = "Error updating favorite status"
            }
        }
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

    fun deleteContact(peerSessionId: String) {
        viewModelScope.launch {
            try {
                chatSessionDao.deleteByPeerSessionId(
                    accountId = myAccountId,
                    peerSessionId = peerSessionId
                )
            } catch (e: Exception) {
                _errorMessage.value = "Error deleting contact"
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}