package com.anonymouschat.app.ui.features.search

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.data.local.db.AppDatabase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val context: Context
) : ViewModel() {

    private val database = AppDatabase.getInstance(context)
    private val chatSessionDao = database.chatSessionDao()
    private val decryptedMessageDao = database.decryptedMessageDao()

    private val myAccountId: String
        get() = IdentityStorage.getActiveId(context) ?: ""

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchUiState: StateFlow<SearchUiState> = _searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) {
                flowOf(SearchUiState.Idle)
            } else {
                combine(
                    chatSessionDao.searchByAlias(myAccountId, cleanQuery),
                    decryptedMessageDao.searchMessagesByContent(myAccountId, cleanQuery)
                ) { contacts, messages ->
                    if (contacts.isEmpty() && messages.isEmpty()) {
                        SearchUiState.Empty
                    } else {
                        SearchUiState.Success(
                            contacts = contacts,
                            messages = messages
                        )
                    }
                }.onStart { emit(SearchUiState.Loading) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SearchUiState.Idle
        )

    fun onQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }
}